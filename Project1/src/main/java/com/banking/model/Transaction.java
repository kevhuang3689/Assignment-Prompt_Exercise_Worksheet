
package com.banking.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Transaction {

    private int transactionId;
    private long accountNumber;
    private TransactionType type;
    private BigDecimal amount;
    private String reference;
    private LocalDateTime transactionDate;

    public Transaction() { }

    // Constructor for creating new transactions
    public Transaction(long accountNumber, TransactionType type,
                       BigDecimal amount, String reference) {
        this.accountNumber = accountNumber;
        this.type = type;
        this.amount = amount;
        this.reference = reference;
    }

    // Constructor for retrieving existing transactions from database
    public Transaction(int transactionId, long accountNumber,
                       TransactionType type, BigDecimal amount,
                       String reference, LocalDateTime transactionDate) {
        this.transactionId = transactionId;
        this.accountNumber = accountNumber;
        this.type = type;
        this.amount = amount;
        this.reference = reference;
        this.transactionDate = transactionDate;
    }

    public int getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(int transactionId) {
        this.transactionId = transactionId;
    }

    public long getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(long accountNumber) {
        this.accountNumber = accountNumber;
    }

    public TransactionType getType() {
        return type;
    }

    public void setType(TransactionType type) {
        this.type = type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getReference() {
        return reference;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public LocalDateTime getTransactionDate() {
        return transactionDate;
    }

    public void setTransactionDate(LocalDateTime transactionDate) {
        this.transactionDate = transactionDate;
    }

    @Override
    public String toString() {
        return "Transaction{id=" + transactionId
                + ", account=" + accountNumber
                + ", type=" + type
                + ", amount=" + amount
                + ", reference=" + reference
                + ", date=" + transactionDate + "}";
    }
}
