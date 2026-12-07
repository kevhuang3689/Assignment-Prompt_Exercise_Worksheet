package com.banking.operations;

import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Account;
import com.banking.model.AccountType;
import com.banking.model.Customer;
import com.banking.model.Transaction;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

public interface BankOperations {

    /** @return the generated customer ID. Throws IllegalArgumentException if the email already exists. */
    int createCustomer(Customer customer) throws SQLException;

    /** @return the new account number. Balance always starts at zero. */
    long createAccount(int customerId, AccountType type)
            throws InvalidAccountException, SQLException;

    Customer getCustomer(int customerId) throws InvalidAccountException, SQLException;

    Account getAccount(long accountNumber) throws InvalidAccountException, SQLException;

    List<Account> getAccountsByCustomer(int customerId) throws SQLException;

    void deposit(long accountNumber, BigDecimal amount)
            throws InvalidAccountException, SQLException;

    void withdraw(long accountNumber, BigDecimal amount)
            throws InvalidAccountException, InsufficientBalanceException, SQLException;

    BigDecimal getBalance(long accountNumber)
            throws InvalidAccountException, SQLException;

    void transfer(long fromAccount, long toAccount, BigDecimal amount)
            throws InvalidAccountException, InsufficientBalanceException, SQLException;

    List<Transaction> getTransactionHistory(long accountNumber)
            throws InvalidAccountException, SQLException;
}