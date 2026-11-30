package com.pfm.model;

import java.util.*;
import java.util.stream.Collectors;

public class Wallet {
    private final List<Transaction> transactions = new ArrayList<>();
    private final Map<String, Double> budgets = new LinkedHashMap<>();
    private final Map<String, String> originalCategoryNames = new HashMap<>();

    public void addTransaction(Transaction transaction) {
        transactions.add(transaction);
        registerCategoryName(transaction.getCategory());
    }

    public void setBudget(String category, double limit) {
        if (limit < 0) {
            throw new IllegalArgumentException("Бюджет не может быть отрицательным.");
        }
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Название категории не может быть пустым.");
        }
        String key = category.trim().toLowerCase();
        budgets.put(key, limit);
        registerCategoryName(category.trim());
    }

    public boolean removeBudget(String category) {
        String key = category.trim().toLowerCase();
        return budgets.remove(key) != null;
    }

    public boolean renameCategory(String oldName, String newName) {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Новое название категории не может быть пустым.");
        }
        String oldKey = oldName.trim().toLowerCase();
        String newKey = newName.trim().toLowerCase();
        if (!hasCategory(oldKey)) {
            return false;
        }

        for (Transaction t : transactions) {
            if (t.getCategory().equalsIgnoreCase(oldKey)) {
                t.setCategory(newName.trim());
            }
        }

        if (budgets.containsKey(oldKey)) {
            double oldLimit = budgets.remove(oldKey);
            budgets.put(newKey, budgets.getOrDefault(newKey, 0.0) + oldLimit);
        }

        originalCategoryNames.remove(oldKey);
        registerCategoryName(newName.trim());
        return true;
    }

    private void registerCategoryName(String category) {
        originalCategoryNames.putIfAbsent(category.toLowerCase(), category);
    }

    public String getDisplayCategoryName(String lowerCaseKey) {
        return originalCategoryNames.getOrDefault(lowerCaseKey, lowerCaseKey);
    }

    public double getTotalIncome() {
        return transactions.stream()
                .filter(t -> t.getType() == TransactionType.INCOME)
                .mapToDouble(Transaction::getAmount)
                .sum();
    }

    public double getTotalExpense() {
        return transactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .mapToDouble(Transaction::getAmount)
                .sum();
    }

    public double getBalance() {
        return getTotalIncome() - getTotalExpense();
    }

    public Map<String, Double> getIncomeByCategories() {
        return transactions.stream()
                .filter(t -> t.getType() == TransactionType.INCOME)
                .collect(Collectors.groupingBy(
                        t -> t.getCategory().toLowerCase(),
                        LinkedHashMap::new,
                        Collectors.summingDouble(Transaction::getAmount)
                ));
    }

    public Map<String, Double> getExpenseByCategories() {
        return transactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .collect(Collectors.groupingBy(
                        t -> t.getCategory().toLowerCase(),
                        LinkedHashMap::new,
                        Collectors.summingDouble(Transaction::getAmount)
                ));
    }

    public double getExpenseForCategory(String category) {
        String key = category.trim().toLowerCase();
        return transactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE && t.getCategory().equalsIgnoreCase(key))
                .mapToDouble(Transaction::getAmount)
                .sum();
    }

    public boolean hasCategory(String category) {
        String key = category.trim().toLowerCase();
        return budgets.containsKey(key) ||
                transactions.stream().anyMatch(t -> t.getCategory().equalsIgnoreCase(key));
    }

    public Map<String, Double> getBudgets() {
        return Collections.unmodifiableMap(budgets);
    }

    public List<Transaction> getTransactions() {
        return Collections.unmodifiableList(transactions);
    }
}
