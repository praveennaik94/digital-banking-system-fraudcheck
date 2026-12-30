# Digital Banking System with Real-Time Fraud Detection

A distributed, event-driven microservices banking platform built with **Java**, **Spring Boot**, **Apache Kafka**, **Redis**, and **PostgreSQL**. The system handles secure account management, atomic fund transfers using the Saga pattern with automated compensation/refunds, Redis-backed OTP verification, and asynchronous real-time fraud detection.

## Architecture & Core Services

- **API Gateway / Edge Routing:** Centralized request routing, authentication forwarding, and rate limiting.
- **Auth & Security Service:** JWT-based stateless authentication and role-based access control using **Spring Security**.
- **Account Service:** Manages user bank accounts, balances, and account status (`ACTIVE`, `BLOCKED`).
- **Transaction Service:** Orchestrates fund transfers, publishes transaction events to **Kafka**, communicates with the Account Service via **OpenFeign**, and handles Saga compensation rollbacks.
- **Fraud Detection Service:** Consumes transaction events asynchronously, evaluates risk rules, triggers account-blocking events on suspicious activity, and emits clean/flagged verification results.
- **Notification Service:** Sends OTP codes and transaction alerts triggered by domain events.

## Key Engineering Highlights

- **Saga Pattern & Compensation Flows:** Ensures eventual consistency across distributed services. If a debit succeeds and a downstream step fails or times out, the `TransactionService` automatically triggers a compensating refund.
- **Redis-Backed OTP Verification:** Stores time-bound OTPs (`verification:otp:<key>`) with TTL expiration and null-safe validation before allowing high-value transfers.
- **Event-Driven Fraud Detection:** Uses **Apache Kafka** topics to decouple core transfer execution from fraud analysis, preventing blocking latency on the main payment path.
- **Clean Persistence Layer:** Built with **Spring Data JPA / Hibernate** and **PostgreSQL** with optimized JPQL queries and transactional integrity.

## Tech Stack

- **Backend:** Java, Spring Boot, Spring Security, Spring Data JPA, Hibernate, OpenFeign
- **Messaging & Caching:** Apache Kafka, Redis
- **Database:** PostgreSQL
- **Build & Tooling:** Maven, Docker, Git, Postman

## Transaction Flow

1. Client initiates a transfer request with an authenticated JWT.
2. `TransactionService` generates a Redis-backed OTP with TTL (`verification:otp:<id>`) for verification.
3. Upon successful OTP verification, the debit is processed via `AccountServiceClient` (OpenFeign).
4. Transaction event is published to **Apache Kafka** for asynchronous fraud analysis.
5. **Fraud Detection Service** evaluates the transaction:
   - **Clean:** Publishes `clean` result → `TransactionService` finalizes the transfer (`processCleanResult`).
   - **Fraudulent:** Publishes `fraud` event → account is blocked and a compensating refund is executed if funds were debited.

## Getting Started

### Prerequisites
- Java 17+
- Maven 3.8+
- PostgreSQL 15+
- Redis 7+
- Apache Kafka

### Environment Variables
Create an `.env` file or update `application.yml` in each service:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/banking_db
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
  data:
    redis:
      host: localhost
      port: 6379
  kafka:
    bootstrap-servers: localhost:9092

jwt:
  secret: ${JWT_SECRET}
