package com.banking.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public class CurrentAccount extends Account {
    public CurrentAccount(long accountNumber, int customerId, BigDecimal balance, LocalDate createdDate) {
        super(accountNumber, customerId, balance, createdDate);
    }

    @Override
    public AccountType getType() { return AccountType.CURRENT; }
}