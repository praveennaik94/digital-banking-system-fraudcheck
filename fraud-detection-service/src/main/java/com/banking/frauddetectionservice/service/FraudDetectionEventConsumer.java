package com.banking.frauddetectionservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class FraudDetectionEventConsumer {

    private final FraudDetectionService fraudDetectionService;


    /**
     * Listens to transaction.intiated topic
     * every transaction goes through fraud check before completing.
     * @param payload
     */

    @KafkaListener(topics = "transaction.intiated", groupId = "fraud-detection-group")
    public void consumeTransactionIntiated(
            @Payload Map<String, Object> payload){

        log.info("Received transaction for fraud check: {}",
                payload.get("transactionId"));

        try{

            fraudDetectionService.checkTransaction(payload);

        }
    }
}
