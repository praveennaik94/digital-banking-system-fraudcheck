package com.banking.transactionservice.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Transaction
 *
 * PENDING -> PROCESSING -> COMPLETED(clean transaction)
 *                       -> PENDING_VERIFICATION(suspicious detected)
 *                              -> COMPLETED(verified)
 *                              -> FALGGED (SAGA REFUND)
 *                       -> FAILED
 *                       -> FLAGGED
 */

public enum TransactionStatus {

    PENDING,
    PROCESSING,
    PENDING_VERIFICATION,
    COMPLETED,
    FAILED,
    FALGGED
}
