package com.pfm.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Transaction {
    private final TransactionType type;
    private String category;
    private final double amount;
    private final String timestamp;
    private final String description;

    public Transaction(TransactionType type, String category, double amount, String description) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Сумма операции должна быть больше нуля.");
        }
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Категория не может быть пустой.");
        }
        this.type = type;
        this.category = category.trim();
        this.amount = amount;
        this.timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        this.description = description == null ? "" : description;
    }

    public TransactionType getType() { return type; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category.trim(); }
    public double getAmount() { return amount; }
    public String getTimestamp() { return timestamp; }
    public String getDescription() { return description; }

    @Override
    public String toString() {
        String descPart = description.isEmpty() ? "" : " (" + description + ")";
        return String.format("[%s] %-6s | %-18s | %10.2f%s",
                timestamp, type.getTitle(), category, amount, descPart);
    }
}
