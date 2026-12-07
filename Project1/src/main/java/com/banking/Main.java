package com.banking;

import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Account;
import com.banking.model.AccountType;
import com.banking.model.Customer;
import com.banking.model.Transaction;
import com.banking.model.TransactionType;
import com.banking.operations.BankOperations;
import com.banking.operations.BankingOperations;
import com.banking.utility.InputUtility;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.function.Predicate;

public class Main {

    private static final BankOperations bank = new BankingOperations();

    private static final String EMAIL_REGEX =
            "(?=.{1,100}$)[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}";
    private static final String PHONE_REGEX = "\\+?\\d{7,14}";   // max 15 chars incl. '+'

    public static void main(String[] args) {
        try {
            runMenu();
        } catch (NoSuchElementException e) {
            System.out.println("\nInput closed. Goodbye.");
        }
    }

    private static void runMenu() {
        boolean running = true;
        while (running) {
            printMenu();
            int choice = InputUtility.readInt("Enter choice (1-9): ");
            try {
                switch (choice) {
                    case 1: createCustomer(); break;
                    case 2: createAccount(); break;
                    case 3: viewCustomer(); break;
                    case 4: deposit(); break;
                    case 5: withdraw(); break;
                    case 6: checkBalance(); break;
                    case 7: transfer(); break;
                    case 8: viewHistory(); break;
                    case 9:
                        System.out.println("Goodbye.");
                        running = false;
                        break;
                    default:
                        System.out.println("Invalid choice. Pick a number from 1 to 9.");
                }
            } catch (InvalidAccountException | InsufficientBalanceException | IllegalArgumentException e) {
                System.out.println("Error: " + e.getMessage());
            } catch (SQLException e) {
                System.out.println("Database error: " + e.getMessage());
            }
        }
    }

    private static void printMenu() {
        System.out.println();
        System.out.println("====================================");
        System.out.println("       BANKING MANAGEMENT SYSTEM");
        System.out.println("====================================");
        System.out.println();
        System.out.println("1. Create Customer");
        System.out.println("2. Create Bank Account");
        System.out.println("3. View Customer Details");
        System.out.println("4. Deposit Money");
        System.out.println("5. Withdraw Money");
        System.out.println("6. Check Account Balance");
        System.out.println("7. Transfer Money");
        System.out.println("8. View Transaction History");
        System.out.println("9. Exit");
    }

    // ---------- Handlers ----------

    private static void createCustomer() throws SQLException {
        String name = InputUtility.readMatching("Customer name: ", ".{1,100}",
                "Name must be 1 to 100 characters.");
        String email = InputUtility.readMatching("Email: ", EMAIL_REGEX,
                "Please enter a valid email (max 100 characters).");
        String phone = InputUtility.readMatching("Phone (7-14 digits, optional leading +): ", PHONE_REGEX,
                "Please enter 7 to 14 digits, optionally starting with +.");
        int id = bank.createCustomer(new Customer(name, email.toLowerCase(), phone));
        System.out.println("Customer created. Customer ID: " + id);
    }

    private static void createAccount() throws InvalidAccountException, SQLException {
        int customerId = InputUtility.readInt("Customer ID: ");
        AccountType type = readAccountType();
        long accountNumber = bank.createAccount(customerId, type);
        System.out.println("Account created. Account number: " + accountNumber + " (" + type + ", balance 0.00)");
    }

    private static void viewCustomer() throws InvalidAccountException, SQLException {
        int customerId = InputUtility.readInt("Customer ID: ");
        Customer c = bank.getCustomer(customerId);
        System.out.println("ID:    " + c.getCustomerId());
        System.out.println("Name:  " + c.getName());
        System.out.println("Email: " + c.getEmail());
        System.out.println("Phone: " + c.getPhone());
        List<Account> accounts = bank.getAccountsByCustomer(customerId);
        if (accounts.isEmpty()) {
            System.out.println("Accounts: none");
        } else {
            System.out.println("Accounts:");
            for (Account a : accounts) {
                System.out.println("  " + a.getAccountNumber() + " | " + a.getType()
                        + " | Balance: " + a.getBalance() + " | Opened: " + a.getCreatedDate());
            }
        }
    }

    private static void deposit() throws InvalidAccountException, SQLException {
        long accountNumber = InputUtility.readLong("Account number: ");
        BigDecimal amount = readPositiveAmount("Deposit amount: ");
        bank.deposit(accountNumber, amount);
        System.out.println("Deposited " + amount + ". New balance: " + bank.getBalance(accountNumber));
    }

    private static void withdraw()
            throws InvalidAccountException, InsufficientBalanceException, SQLException {
        long accountNumber = InputUtility.readLong("Account number: ");
        BigDecimal amount = readPositiveAmount("Withdrawal amount: ");
        bank.withdraw(accountNumber, amount);
        System.out.println("Withdrew " + amount + ". New balance: " + bank.getBalance(accountNumber));
    }

    private static void checkBalance() throws InvalidAccountException, SQLException {
        long accountNumber = InputUtility.readLong("Account number: ");
        System.out.println("Current balance: " + bank.getBalance(accountNumber));
    }

    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static void transfer()
            throws InvalidAccountException, InsufficientBalanceException, SQLException {
        long from = InputUtility.readLong("From account number: ");
        long to = InputUtility.readLong("To account number: ");
        BigDecimal amount = readPositiveAmount("Transfer amount: ");
        bank.transfer(from, to, amount);
        System.out.println("Transferred " + amount + " from " + from + " to " + to + ".");
        System.out.println("Sender's new balance: " + bank.getBalance(from));
    }

    private static void viewHistory() throws InvalidAccountException, SQLException {
        long accountNumber = InputUtility.readLong("Account number: ");
        List<Transaction> all = bank.getTransactionHistory(accountNumber);
        if (all.isEmpty()) {
            System.out.println("No transactions for this account.");
            return;
        }
        System.out.println("Filter: 0=All  1=Deposits  2=Withdrawals  3=Transfers");
        int f = InputUtility.readInt("Choice (0-3): ");
        Predicate<Transaction> filter;
        switch (f) {
            case 1:  filter = t -> t.getType() == TransactionType.DEPOSIT; break;
            case 2:  filter = t -> t.getType() == TransactionType.WITHDRAWAL; break;
            case 3:  filter = t -> t.getType() == TransactionType.TRANSFER_DEBIT
                                || t.getType() == TransactionType.TRANSFER_CREDIT; break;
            default: filter = t -> true;
        }
        printTransactions(all, filter);
        printSummary(all, bank.getBalance(accountNumber));   // summary always uses the full history
    }

    // Overloaded: no filter = print everything
    private static void printTransactions(List<Transaction> txns) {
        printTransactions(txns, t -> true);
    }

    private static void printTransactions(List<Transaction> txns, Predicate<Transaction> filter) {
        List<Transaction> shown = txns.stream().filter(filter).collect(Collectors.toList());
        if (shown.isEmpty()) {
            System.out.println("No matching transactions.");
            return;
        }
        System.out.printf("%-19s | %-15s | %12s | %s%n", "Date", "Type", "Amount", "Reference");
        shown.forEach(t -> System.out.printf("%-19s | %-15s | %12s | %s%n",
                t.getTransactionDate() == null ? "-" : t.getTransactionDate().format(TS_FORMAT),
                t.getType(), t.getAmount(), t.getReference()));
    }

    private static boolean isCredit(Transaction t) {
        return t.getType() == TransactionType.DEPOSIT || t.getType() == TransactionType.TRANSFER_CREDIT;
    }

    private static void printSummary(List<Transaction> txns, BigDecimal currentBalance) {
        BigDecimal credits = txns.stream().filter(Main::isCredit)
                .map(Transaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal debits = txns.stream().filter(t -> !isCredit(t))
                .map(Transaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<TransactionType, Long> counts = txns.stream()
                .collect(Collectors.groupingBy(Transaction::getType, TreeMap::new, Collectors.counting()));

        System.out.println("--- Summary ---");
        System.out.println("Transactions: " + txns.size() + " " + counts);
        System.out.println("Total credits: " + credits);
        System.out.println("Total debits:  " + debits);
        System.out.println("Net:           " + credits.subtract(debits)
                + (credits.subtract(debits).compareTo(currentBalance) == 0
                    ? "  (matches balance)" : "  (MISMATCH with balance " + currentBalance + ")"));
    }

    // ---------- Input helpers ----------

    private static BigDecimal readPositiveAmount(String prompt) {
        while (true) {
            BigDecimal amount = InputUtility.readBigDecimal(prompt);
            if (amount.signum() > 0) {
                return amount;
            }
            System.out.println("Amount must be greater than zero.");
        }
    }

    private static AccountType readAccountType() {
        while (true) {
            System.out.println("1. Savings");
            System.out.println("2. Current");
            int choice = InputUtility.readInt("Account type (1-2): ");
            if (choice == 1) return AccountType.SAVINGS;
            if (choice == 2) return AccountType.CURRENT;
            System.out.println("Pick 1 or 2.");
        }
    }

    private static void stub(String feature) {
        System.out.println("[" + feature + "] not implemented yet.");
    }
}