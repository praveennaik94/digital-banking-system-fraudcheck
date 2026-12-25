package com.banking.accountservice.controller;

import com.banking.accountservice.dto.AccountResponse;
import com.banking.accountservice.dto.CreateAccountRequest;
import com.banking.accountservice.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/accounts")
@Slf4j
public class AccountController {

    private final AccountService accountService;

     @PostMapping
     public ResponseEntity<AccountResponse> createAccount(
             @Valid @RequestBody CreateAccountRequest createAccountRequest){

         return ResponseEntity.status(HttpStatus.CREATED)
                 .body(accountService.createAccount(createAccountRequest));
     }

     @GetMapping("/{accountNumber}")
     public ResponseEntity<AccountResponse> getAccount(
             @PathVariable String accountNumber){

         return ResponseEntity.ok(accountService.getAccount(accountNumber));
     }

    @GetMapping("/{accountNumber}/balance")
    public ResponseEntity<BigDecimal> getBalance(
            @PathVariable String accountNumber){

        return ResponseEntity.ok(accountService.getBalance(accountNumber));
    }

    @PutMapping("/{accountNumber}/block")
    public ResponseEntity<String> blockAccount(
            @PathVariable String accountNumber){

         accountService.blockAccount(accountNumber);
         return ResponseEntity.ok("Account Blocked Successfully");
    }

    /**
     * SAGA Step 1
     * Called by Transaction servicw when transfer is intiated
     */

    @PutMapping("/{accountNumber}/deduct")
    public ResponseEntity<String> deductBalance(
            @PathVariable String accountNumber,
            @RequestParam BigDecimal amount
            ){

        accountService.deductBalance(accountNumber, amount);
        return ResponseEntity.ok("Balance Deducted Successfully");
    }

    /**
     * SAGA Step 4-compensating transaction endpoint
     * called by transaction service in two scenarios
     * 1. fraud detected -> refund sender(undo step1)
     * 2. transaction completed -> credit receiver
     */

    @PutMapping("/{accountNumber}/credit")
    public ResponseEntity<String> creditBalance(
            @PathVariable String accountNumber,
            @RequestParam BigDecimal amount){

        accountService.creditBalance(accountNumber, amount);
        return ResponseEntity.ok("Balance Credit Successfully");
    }


}
