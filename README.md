# Digital Banking System with Real-Time Fraud Detection

A microservices-based banking backend built with **Java**, **Spring Boot**, **Apache Kafka**, **Redis**, and **PostgreSQL**.

## What I Implemented

- **Microservices Communication:** Connected `TransactionService` and `AccountService` using **OpenFeign** (`AccountServiceClient`) for inter-service calls.
- **Saga Pattern & Compensation Refunds:** Implemented distributed transaction handling where failed or flagged transfers automatically trigger compensating refund flows.
- **Redis-Backed OTP Verification:** Stored time-bound OTPs in Redis using `verification:otp:<key>` format with null-safe lookup and validation before approving transfers.
- **Event-Driven Fraud Detection:** Used **Apache Kafka** (`KafkaTemplate`) to publish transaction events asynchronously, consume fraud analysis results, block accounts on fraudulent activity, and finalize valid transfers (`processCleanResult`).
- **Security & Persistence:** Built with **Spring Security**, **Spring Data JPA / Hibernate**, and **PostgreSQL**.

## Tech Stack

- **Language & Framework:** Java, Spring Boot, Spring Security, Spring Data JPA, Hibernate
- **Inter-Service Communication:** OpenFeign
- **Messaging & Caching:** Apache Kafka, Redis
- **Database:** PostgreSQL

## Transaction Flow

1. Transfer request is initiated and an OTP is stored in Redis (`verification:otp:<key>`).
2. OTP is verified with null-safe Redis lookup before proceeding.
3. Debit is executed via OpenFeign (`AccountServiceClient`).
4. Transaction event is published to **Kafka** for fraud checking.
5. Based on the Kafka result:
   - **Clean:** Finalizes the transfer (`processCleanResult`).
   - **Fraud:** Publishes account-blocking event and triggers a compensating refund if already debited.

## Author
**Islavath Praveen Naik**
