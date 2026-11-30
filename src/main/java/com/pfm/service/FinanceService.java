package com.pfm.service;

import com.pfm.model.Transaction;
import com.pfm.model.TransactionType;
import com.pfm.model.User;
import com.pfm.model.Wallet;
import com.pfm.storage.WalletStorage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class FinanceService {
    private final AuthService authService;
    private final WalletStorage storage;

    public FinanceService(AuthService authService, WalletStorage storage) {
        this.authService = authService;
        this.storage = storage;
    }

    public List<String> addIncome(User user, String category, double amount) {
        Wallet wallet = user.getWallet();
        wallet.addTransaction(new Transaction(TransactionType.INCOME, category, amount, ""));
        return checkAlerts(wallet, category);
    }

    public List<String> addExpense(User user, String category, double amount) {
        Wallet wallet = user.getWallet();
        wallet.addTransaction(new Transaction(TransactionType.EXPENSE, category, amount, ""));
        return checkAlerts(wallet, category);
    }

    public List<String> setBudget(User user, String category, double limit) {
        Wallet wallet = user.getWallet();
        wallet.setBudget(category, limit);
        return checkAlerts(wallet, category);
    }

    public boolean removeBudget(User user, String category) {
        return user.getWallet().removeBudget(category);
    }

    public boolean renameCategory(User user, String oldName, String newName) {
        return user.getWallet().renameCategory(oldName, newName);
    }

    public List<String> checkAlerts(Wallet wallet, String category) {
        List<String> alerts = new ArrayList<>();
        String key = category.trim().toLowerCase();
        Map<String, Double> budgets = wallet.getBudgets();

        if (budgets.containsKey(key)) {
            double limit = budgets.get(key);
            double spent = wallet.getExpenseForCategory(key);
            double remaining = limit - spent;
            String displayName = wallet.getDisplayCategoryName(key);

            if (remaining < 0) {
                alerts.add(String.format("[WARNING] Превышен лимит бюджета по категории '%s'! Перерасход: %.1f",
                        displayName, Math.abs(remaining)));
            } else if (remaining == 0 && limit > 0) {
                alerts.add(String.format("[INFO] Бюджет по категории '%s' исчерпан на 100%% (остаток 0.0).", displayName));
            } else if (limit > 0 && spent >= limit * 0.8) {
                alerts.add(String.format("[WARNING] Использовано более 80%% бюджета по категории '%s' (остаток: %.1f).",
                        displayName, remaining));
            }
        }

        double balance = wallet.getBalance();
        if (balance < 0) {
            alerts.add(String.format("[WARNING] Общие расходы (%.1f) превысили общие доходы (%.1f)!",
                    wallet.getTotalExpense(), wallet.getTotalIncome()));
        } else if (balance == 0 && wallet.getTotalIncome() > 0) {
            alerts.add("[INFO] Баланс кошелька равен 0.0.");
        }

        return alerts;
    }

    public String buildStatisticsReport(User user) {
        Wallet wallet = user.getWallet();
        StringBuilder sb = new StringBuilder();

        sb.append(String.format(Locale.US, "Общий доход: %,.1f%n", wallet.getTotalIncome()));
        Map<String, Double> incomes = wallet.getIncomeByCategories();
        if (!incomes.isEmpty()) {
            sb.append("Доходы по категориям:\n");
            incomes.forEach((k, v) -> sb.append(String.format(Locale.US, "%s: %,.1f%n",
                    wallet.getDisplayCategoryName(k), v)));
        }

        sb.append(String.format(Locale.US, "Общие расходы: %,.1f%n", wallet.getTotalExpense()));
        Map<String, Double> expenses = wallet.getExpenseByCategories();
        if (!expenses.isEmpty()) {
            sb.append("Расходы по категориям:\n");
            expenses.forEach((k, v) -> sb.append(String.format(Locale.US, "%s: %,.1f%n",
                    wallet.getDisplayCategoryName(k), v)));
        }

        Map<String, Double> budgets = wallet.getBudgets();
        if (!budgets.isEmpty()) {
            sb.append("Бюджет по категориям:\n");
            for (Map.Entry<String, Double> entry : budgets.entrySet()) {
                String k = entry.getKey();
                double limit = entry.getValue();
                double remaining = limit - wallet.getExpenseForCategory(k);
                sb.append(String.format(Locale.US, "%s: %.1f, Оставшийся бюджет: %.1f%n",
                        wallet.getDisplayCategoryName(k), limit, remaining));
            }
        }
        return sb.toString();
    }

    public CategorySelectionResult calculateBySelectedCategories(User user, List<String> categories) {
        Wallet wallet = user.getWallet();
        Map<String, Double> incomes = wallet.getIncomeByCategories();
        Map<String, Double> expenses = wallet.getExpenseByCategories();

        double totalInc = 0;
        double totalExp = 0;
        List<String> notFound = new ArrayList<>();
        Map<String, double[]> details = new LinkedHashMap<>();

        for (String raw : categories) {
            String key = raw.trim().toLowerCase();
            if (key.isEmpty()) continue;
            if (!wallet.hasCategory(key)) {
                notFound.add(raw.trim());
                continue;
            }
            double inc = incomes.getOrDefault(key, 0.0);
            double exp = expenses.getOrDefault(key, 0.0);
            totalInc += inc;
            totalExp += exp;
            details.put(wallet.getDisplayCategoryName(key), new double[]{inc, exp});
        }
        return new CategorySelectionResult(totalInc, totalExp, details, notFound);
    }

    public List<String> transfer(User sender, String recipientLogin, double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Сумма перевода должна быть больше нуля.");
        }
        if (sender.getLogin().equalsIgnoreCase(recipientLogin.trim())) {
            throw new IllegalArgumentException("Нельзя перевести средства самому себе.");
        }
        User recipient = authService.findUserByLogin(recipientLogin)
                .orElseThrow(() -> new IllegalArgumentException("Получатель '" + recipientLogin + "' не найден."));

        if (sender.getWallet().getBalance() < amount) {
            throw new IllegalArgumentException(String.format("Недостаточно средств. Баланс: %.1f",
                    sender.getWallet().getBalance()));
        }

        String category = "Переводы";
        sender.getWallet().addTransaction(new Transaction(
                TransactionType.EXPENSE, category, amount, "Перевод -> " + recipient.getLogin()));
        recipient.getWallet().addTransaction(new Transaction(
                TransactionType.INCOME, category, amount, "Перевод <- " + sender.getLogin()));
        storage.saveWallet(recipient.getLogin(), recipient.getWallet());

        return checkAlerts(sender.getWallet(), category);
    }

    public void saveReportToTextFile(User user, String filePath) throws IOException {
        Files.writeString(Path.of(filePath), buildStatisticsReport(user), StandardCharsets.UTF_8);
    }

    public void exportWalletJson(User user, String filePath) throws IOException {
        storage.exportToJson(filePath, user.getWallet());
    }

    public void importWalletJson(User user, String filePath) throws IOException {
        Wallet imported = storage.importFromJson(filePath);
        user.setWallet(imported);
    }

    public void exportWalletCsv(User user, String filePath) throws IOException {
        storage.exportToCsv(filePath, user.getWallet());
    }

    public record CategorySelectionResult(
            double totalIncome,
            double totalExpense,
            Map<String, double[]> categoryDetails,
            List<String> notFoundCategories
    ) {}
}
