package com.banking.database;

import java.sql.Connection;
import java.sql.SQLException;

public class ConnectionCheck {
    public static void main(String[] args) {
        try (Connection conn = DBConnection.getConnection()) {
            System.out.println("Connected to: " + conn.getCatalog());
        } catch (SQLException e) {
            System.out.println("Connection FAILED: " + e.getMessage());
        }
    }
}