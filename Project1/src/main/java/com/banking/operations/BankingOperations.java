package com.banking.operations;

import com.banking.database.DBConnection;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Account;
import com.banking.model.AccountType;
import com.banking.model.CurrentAccount;
import com.banking.model.Customer;
import com.banking.model.SavingsAccount;
import com.banking.model.Transaction;
import com.banking.model.TransactionType;
import com.banking.utility.AccountNumberGenerator;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.sql.Timestamp;

public class BankingOperations implements BankOperations {

    private static final int MYSQL_DUPLICATE_ENTRY = 1062;
    private static final int MAX_ACCOUNT_NUMBER_ATTEMPTS = 5;

    // ---------- Customers ----------

    @Override
    public int createCustomer(Customer customer) throws SQLException {
        String sql = "INSERT INTO customers (customer_name, email, phone) VALUES (?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, customer.getName());
            ps.setString(2, customer.getEmail());
            ps.setString(3, customer.getPhone());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    customer.setCustomerId(id);
                    return id;
                }
            }
            throw new SQLException("Customer was inserted but no ID was returned.");
        } catch (SQLException e) {
            if (e.getErrorCode() == MYSQL_DUPLICATE_ENTRY) {
                throw new IllegalArgumentException(
                        "A customer with email '" + customer.getEmail() + "' already exists.");
            }
            throw e;
        }
    }

    @Override
    public Customer getCustomer(int customerId) throws InvalidAccountException, SQLException {
        String sql = "SELECT customer_id, customer_name, email, phone FROM customers WHERE customer_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new InvalidAccountException("Customer ID " + customerId + " does not exist.");
                }
                Customer c = new Customer(rs.getString("customer_name"),
                        rs.getString("email"), rs.getString("phone"));
                c.setCustomerId(rs.getInt("customer_id"));
                return c;
            }
        }
    }

    // ---------- Accounts ----------

    @Override
    public long createAccount(int customerId, AccountType type)
            throws InvalidAccountException, SQLException {
        String insert = "INSERT INTO accounts (account_number, customer_id, account_type, balance, created_date) "
                + "VALUES (?, ?, ?, 0, ?)";
        try (Connection conn = DBConnection.getConnection()) {
            if (!customerExists(conn, customerId)) {
                throw new InvalidAccountException("Customer ID " + customerId + " does not exist.");
            }
            for (int attempt = 1; attempt <= MAX_ACCOUNT_NUMBER_ATTEMPTS; attempt++) {
                long accountNumber = AccountNumberGenerator.generateAccountNumber();
                try (PreparedStatement ps = conn.prepareStatement(insert)) {
                    ps.setLong(1, accountNumber);
                    ps.setInt(2, customerId);
                    ps.setString(3, type.name());
                    ps.setDate(4, Date.valueOf(LocalDate.now()));
                    ps.executeUpdate();
                    return accountNumber;
                } catch (SQLException e) {
                    if (e.getErrorCode() != MYSQL_DUPLICATE_ENTRY) {
                        throw e;           // collision on account_number: loop and try a new number
                    }
                }
            }
            throw new SQLException("Could not generate a unique account number after "
                    + MAX_ACCOUNT_NUMBER_ATTEMPTS + " attempts.");
        }
    }

    @Override
    public Account getAccount(long accountNumber) throws InvalidAccountException, SQLException {
        String sql = "SELECT account_number, customer_id, account_type, balance, created_date "
                + "FROM accounts WHERE account_number = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new InvalidAccountException("Account " + accountNumber + " does not exist.");
                }
                return mapAccount(rs);
            }
        }
    }

    @Override
    public List<Account> getAccountsByCustomer(int customerId) throws SQLException {
        String sql = "SELECT account_number, customer_id, account_type, balance, created_date "
                + "FROM accounts WHERE customer_id = ? ORDER BY created_date, account_number";
        List<Account> accounts = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    accounts.add(mapAccount(rs));
                }
            }
        }
        return accounts;
    }

    // ---------- Deposit / Withdraw / Balance ----------

    @Override
    public void deposit(long accountNumber, BigDecimal amount)
            throws InvalidAccountException, SQLException {
        requireValidAmount(amount);
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String update = "UPDATE accounts SET balance = balance + ? WHERE account_number = ?";
                try (PreparedStatement ps = conn.prepareStatement(update)) {
                    ps.setBigDecimal(1, amount);
                    ps.setLong(2, accountNumber);
                    if (ps.executeUpdate() == 0) {
                        throw new InvalidAccountException("Account " + accountNumber + " does not exist.");
                    }
                }
                insertTransaction(conn, accountNumber, TransactionType.DEPOSIT, amount,
                        AccountNumberGenerator.generateTransactionReference());
                conn.commit();
            } catch (InvalidAccountException | SQLException | RuntimeException e) {
                rollbackQuietly(conn, e);
                throw e;
            }
        }
    }

    @Override
    public void withdraw(long accountNumber, BigDecimal amount)
            throws InvalidAccountException, InsufficientBalanceException, SQLException {
        requireValidAmount(amount);
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                BigDecimal balance;
                String select = "SELECT balance FROM accounts WHERE account_number = ? FOR UPDATE";
                try (PreparedStatement ps = conn.prepareStatement(select)) {
                    ps.setLong(1, accountNumber);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new InvalidAccountException("Account " + accountNumber + " does not exist.");
                        }
                        balance = rs.getBigDecimal("balance");
                    }
                }
                if (balance.compareTo(amount) < 0) {
                    throw new InsufficientBalanceException(
                            "Insufficient balance. Available: " + balance + ", requested: " + amount);
                }
                String update = "UPDATE accounts SET balance = balance - ? WHERE account_number = ?";
                try (PreparedStatement ps = conn.prepareStatement(update)) {
                    ps.setBigDecimal(1, amount);
                    ps.setLong(2, accountNumber);
                    ps.executeUpdate();
                }
                insertTransaction(conn, accountNumber, TransactionType.WITHDRAWAL, amount,
                        AccountNumberGenerator.generateTransactionReference());
                conn.commit();
            } catch (InvalidAccountException | InsufficientBalanceException | SQLException | RuntimeException e) {
                rollbackQuietly(conn, e);
                throw e;
            }
        }
    }

    @Override
    public BigDecimal getBalance(long accountNumber) throws InvalidAccountException, SQLException {
        String sql = "SELECT balance FROM accounts WHERE account_number = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new InvalidAccountException("Account " + accountNumber + " does not exist.");
                }
                return rs.getBigDecimal("balance");
            }
        }
    }

    // ---------- Not implemented yet (next stage) ----------

    @Override
    public void transfer(long fromAccount, long toAccount, BigDecimal amount)
            throws InvalidAccountException, InsufficientBalanceException, SQLException {
        requireValidAmount(amount);
        if (fromAccount == toAccount) {
            throw new IllegalArgumentException("Sender and receiver must be different accounts.");
        }
        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                // Lock in ascending order so two opposite transfers can't deadlock.
                long first = Math.min(fromAccount, toAccount);
                long second = Math.max(fromAccount, toAccount);
                BigDecimal firstBalance = lockAndGetBalance(conn, first);
                BigDecimal secondBalance = lockAndGetBalance(conn, second);
                BigDecimal senderBalance = (fromAccount == first) ? firstBalance : secondBalance;

                if (senderBalance.compareTo(amount) < 0) {
                    throw new InsufficientBalanceException(
                            "Insufficient balance. Available: " + senderBalance + ", requested: " + amount);
                }

                updateBalance(conn, fromAccount, amount.negate());
                updateBalance(conn, toAccount, amount);

                String reference = AccountNumberGenerator.generateTransactionReference();
                insertTransaction(conn, fromAccount, TransactionType.TRANSFER_DEBIT, amount, reference);
                insertTransaction(conn, toAccount, TransactionType.TRANSFER_CREDIT, amount, reference);
                conn.commit();
            } catch (InvalidAccountException | InsufficientBalanceException | SQLException | RuntimeException e) {
                rollbackQuietly(conn, e);
                throw e;
            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                    // connection is closed right after; nothing useful to do
                }
            }
        }
    }

    @Override
    public List<Transaction> getTransactionHistory(long accountNumber)
            throws InvalidAccountException, SQLException {
        String sql = "SELECT transaction_id, account_number, transaction_type, amount, "
                + "transaction_reference, transaction_date FROM transactions "
                + "WHERE account_number = ? ORDER BY transaction_date DESC, transaction_id DESC";
        List<Transaction> history = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection()) {
            if (!accountExists(conn, accountNumber)) {
                throw new InvalidAccountException("Account " + accountNumber + " does not exist.");
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, accountNumber);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Timestamp ts = rs.getTimestamp("transaction_date");
                        LocalDateTime when = ts == null ? null : ts.toLocalDateTime();
                        history.add(new Transaction(
                                rs.getInt("transaction_id"),
                                rs.getLong("account_number"),
                                TransactionType.valueOf(rs.getString("transaction_type")),
                                rs.getBigDecimal("amount"),
                                rs.getString("transaction_reference"),
                                when));
                    }
                }
            }
        }
        return history;
    }

    // ---------- Helpers ----------
    private static BigDecimal lockAndGetBalance(Connection conn, long accountNumber)
        throws InvalidAccountException, SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT balance FROM accounts WHERE account_number = ? FOR UPDATE")) {
            ps.setLong(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new InvalidAccountException("Account " + accountNumber + " does not exist.");
                }
                return rs.getBigDecimal("balance");
            }
        }
    }

    private static void updateBalance(Connection conn, long accountNumber, BigDecimal delta) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE accounts SET balance = balance + ? WHERE account_number = ?")) {
            ps.setBigDecimal(1, delta);
            ps.setLong(2, accountNumber);
            ps.executeUpdate();
        }
    }

    private static boolean accountExists(Connection conn, long accountNumber) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM accounts WHERE account_number = ?")) {
            ps.setLong(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static void requireValidAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Amount cannot have more than 2 decimal places.");
        }
    }

    private static boolean customerExists(Connection conn, int customerId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM customers WHERE customer_id = ?")) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static void insertTransaction(Connection conn, long accountNumber, TransactionType type,
                                          BigDecimal amount, String reference) throws SQLException {
        String sql = "INSERT INTO transactions (account_number, transaction_type, amount, transaction_reference) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountNumber);
            ps.setString(2, type.name());
            ps.setBigDecimal(3, amount);
            ps.setString(4, reference);
            ps.executeUpdate();
        }
    }

    private static Account mapAccount(ResultSet rs) throws SQLException {
        long number = rs.getLong("account_number");
        int customerId = rs.getInt("customer_id");
        BigDecimal balance = rs.getBigDecimal("balance");
        LocalDate created = rs.getDate("created_date").toLocalDate();
        AccountType type = AccountType.valueOf(rs.getString("account_type"));
        return type == AccountType.SAVINGS
                ? new SavingsAccount(number, customerId, balance, created)
                : new CurrentAccount(number, customerId, balance, created);
    }

    private static void rollbackQuietly(Connection conn, Exception cause) {
        try {
            conn.rollback();
        } catch (SQLException rollbackError) {
            cause.addSuppressed(rollbackError);
        }
    }
}