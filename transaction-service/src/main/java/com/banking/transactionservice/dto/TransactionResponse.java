package com.banking.transactionservice.dto;

import com.banking.transactionservice.entity.TransactionStatus;
import com.banking.transactionservice.entity.TransactionType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TransactionResponse {

    String id;

    String senderAccountNumber;

    String receiverAccountNumber;

    BigDecimal amount;

    TransactionType transactionType;

    TransactionStatus transactionStatus;

    String description;

    String failureReason;

    String referenceNumber;

    LocalDateTime createdAt;

    LocalDateTime completedAt;

}
