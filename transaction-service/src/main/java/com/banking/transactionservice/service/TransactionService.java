package com.banking.transactionservice.service;

import com.banking.transactionservice.client.AccountServiceClient;
import com.banking.transactionservice.dto.TransactionResponse;
import com.banking.transactionservice.dto.TransferRequest;
import com.banking.transactionservice.entity.Transaction;
import com.banking.transactionservice.entity.TransactionStatus;
import com.banking.transactionservice.entity.TransactionType;
import com.banking.transactionservice.event.TransactionCompletedEvent;
import com.banking.transactionservice.event.TransactionIntiatedEvent;
import com.banking.transactionservice.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountServiceClient accountServiceClient;


    private final RedisTemplate<String, Object> redisTemplate;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final String TRANSACTION_INITIATED_TOPIC = "transaction.initiated";
    private static final String TRANSACTION_COMPLETED_TOPIC = "transaction.completed";
    private static final String TRANSACTION_REFUNDED_TOPIC = "transaction.refunded";
    private static final String FRAUD_DETECTED_TOPIC = "fraud.detected";

    /**
     * SAGA STEP - 1: Intiated transfer
     * Deducts from sender via feign
     * saves transaction as PROCESSING.
     * Publish event to kafak for fraud check
     * Returns.
     * @param transferRequest
     * @return
     */
    public TransactionResponse transfer(TransferRequest transferRequest){

        log.info("SAGA START - Transfer: {} -> {} amount: {}",
                transferRequest.getSenderAccountNumber(),
                transferRequest.getReceiverAccountNumber(),
                transferRequest.getAmount());

        //SAGA STEP 1: Deduct from sender

        accountServiceClient.deductBalance(
                transferRequest.getSenderAccountNumber(),
                transferRequest.getAmount());

        Transaction transaction = new Transaction();
        transaction.setSenderAccountNumber(transferRequest.getSenderAccountNumber());
        transaction.setReceiverAccountNumber(transferRequest.getReceiverAccountNumber());
        transaction.setAmount(transferRequest.getAmount());
        transaction.setTransactionType(TransactionType.TRANSFER);
        transaction.setTransactionStatus(TransactionStatus.PROCESSING);
        transaction.setDescription(transferRequest.getDescription());
        transaction.setReferenceNumber(UUID.randomUUID().toString());

        Transaction savedTransaction = transactionRepository.save(transaction);

        log.info("Transaction saved ad PROCESSING: {}", savedTransaction.getId());


        // SAGA STEP 2: pub;isj for fraud check
        TransactionIntiatedEvent event = new TransactionIntiatedEvent(
                savedTransaction.getId(),
                savedTransaction.getSenderAccountNumber(),
                savedTransaction.getReceiverAccountNumber(),
                savedTransaction.getAmount(),
                savedTransaction.getDescription()
        );

        kafkaTemplate.send(TRANSACTION_INITIATED_TOPIC, savedTransaction.getId(), event);
        log.info("SAGA STEP 2 - TransactionIntiatedEvent published: {}", savedTransaction.getId());

        return mapToResponse(savedTransaction);

    }

     public TransactionResponse getTransaction(String transactionId){

        return mapToResponse(transactionRepository
                .findById(transactionId)
                .orElseThrow( () -> new RuntimeException(
                        "Transaction not found: " + transactionId
                )));
     }

     public List<TransactionResponse> getTransactionHistory(String accountNumber){
        return transactionRepository
                .findBySenderAccountNumberOrderByCreatedAtDesc(accountNumber)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
     }


    public @Nullable TransactionResponse verifyOTP(
            String transactionId, String otp) {

        log.info("OTP verification for the transaction: {}", transactionId);

        Transaction transaction = transactionRepository
                .findById(transactionId)
                .orElseThrow( () -> new RuntimeException(
                        "Transaction not found with id "+ transactionId));

        String otpKey = "verification:otp" + transactionId;
        String storedOtp = Objects.requireNonNull(redisTemplate.opsForValue().get(otpKey)).toString(); // check it once

        if(storedOtp == null){
            log.warn("OTTP expired for transaction: {}", transactionId);
            compensateTransaction(transaction, "OTP expired - transaction cancelled and amount refunded");
            return mapToResponse(transaction);
        }
        if (storedOtp.equals(otp)) {
            //Block qccount and refund
            log.warn("Wrong otp - blocking account and refunding: {}", transactionId);
            redisTemplate.delete(otpKey);
            blockAccountAndCompensate(transaction,
                    "Wrong OTP entered - transaction cancalled, "+
                    "account blocked for security");

            return mapToResponse(transaction);
        }

        //otp correct - complete transaction
        log.info("Otp verified - completing transaction: {}", transactionId);
        redisTemplate.delete(otpKey);
        compensateTransaction(transaction);
        return mapToResponse(transaction);
    }

    private void compensateTransaction(
            Transaction transaction, String reason) {

        log.warn("SGA COMOENSATION - refunding: {} amount: {}",
                transaction.getSenderAccountNumber(),
                transaction.getAmount());

        // CREDIT MONEY BACK TO SENDER SYNCHRONOUSLY
        accountServiceClient.creditBalance(
                transaction.getSenderAccountNumber(),
                transaction.getAmount());

        transaction.setTransactionStatus(TransactionStatus.FALGGED);
        transaction.setFailureReason(reason +
                " -  SAGA compensation executed, amount redunded at " + LocalDateTime.now());

        transactionRepository.save(transaction);

        //PUBLISH refund event - Notification service will alert user
        Map<String, Object> refundEvent = new HashMap<>();
        refundEvent.put("transactionId", transaction.getId());
        refundEvent.put("senderAccountNumber", transaction.getSenderAccountNumber());
        refundEvent.put("amount", transaction.getAmount());
        refundEvent.put("reason", reason);

        kafkaTemplate.send(TRANSACTION_REFUNDED_TOPIC, refundEvent);

        log.info("Saga compensation comeplete - {} refunded to {}",
                transaction.getAmount(), transaction.getSenderAccountNumber());
    }

    private void blockAccountAndCompensate(
            Transaction transaction, String reason) {

        // publish fraud. detected event account service will block account
        Map<String, Object> fraudEvent = new HashMap<>();
        fraudEvent.put("transactionId", transaction.getId());
        fraudEvent.put("senderAccountNumber", transaction.getSenderAccountNumber());
        fraudEvent.put("reason", reason);

        kafkaTemplate.send(FRAUD_DETECTED_TOPIC, transaction.getSenderAccountNumber(), fraudEvent);
        log.warn("fraud.detected published - account: {} will be blocked, Kindly contact to the bank",
                transaction.getSenderAccountNumber());

        //SAGA COMPENSATION - refund Sender

        compensateTransaction(transaction, reason);

    }

    private void compensateTransaction(
            Transaction transaction){

        transaction.setTransactionStatus((TransactionStatus.COMPLETED));
        transaction.setCompletedAt(LocalDateTime.now());
        transactionRepository.save(transaction);

        TransactionCompletedEvent completedEvent = new TransactionCompletedEvent(
                transaction.getId(),
                transaction.getSenderAccountNumber(),
                transaction.getReceiverAccountNumber(),
                transaction.getAmount(),
                transaction.getDescription()
        );

        kafkaTemplate.send(TRANSACTION_COMPLETED_TOPIC, transaction.getId(),completedEvent);

        log.info("SAGA completed - Transaction {} completed",
                transaction.getId());
    }


    private TransactionResponse mapToResponse(Transaction transaction) {

        TransactionResponse response = new TransactionResponse();
        response.setDescription(transaction.getDescription());
        response.setAmount(transaction.getAmount());
        response.setTransactionType(transaction.getTransactionType());
        response.setTransactionStatus(transaction.getTransactionStatus());
        response.setReferenceNumber(transaction.getReferenceNumber());
        response.setSenderAccountNumber(transaction.getSenderAccountNumber());
        response.setReceiverAccountNumber(transaction.getReceiverAccountNumber());
        response.setId(transaction.getId());
        response.setFailureReason(transaction.getFailureReason());
        response.setCreatedAt(transaction.getCreatedAt());
        response.setCompletedAt(transaction.getCompletedAt());

        return response;
    }


}
