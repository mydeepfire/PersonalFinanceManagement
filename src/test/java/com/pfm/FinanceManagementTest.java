package com.pfm;

import com.pfm.model.Transaction;
import com.pfm.model.TransactionType;
import com.pfm.model.User;
import com.pfm.service.AuthService;
import com.pfm.service.FinanceService;
import com.pfm.storage.FileWalletStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FinanceManagementTest {

    @TempDir
    Path tempDir;

    private FileWalletStorage storage;
    private AuthService authService;
    private FinanceService financeService;

    @BeforeEach
    void setUp() {
        storage = new FileWalletStorage(tempDir.toString());
        authService = new AuthService(storage);
        financeService = new FinanceService(authService, storage);
    }

    @Test
    void testRegisterAndLoginSuccess() {
        assertTrue(authService.register("ivan", "1234"));
        assertFalse(authService.register("ivan", "1234"));
        assertTrue(authService.login("ivan", "1234"));
        assertEquals("ivan", authService.getCurrentUser().getLogin());
    }

    @Test
    void testLoginInvalidPasswordFails() {
        authService.register("anna", "pass");
        assertFalse(authService.login("anna", "wrong"));
        assertNull(authService.getCurrentUser());
    }

    @Test
    void testAddIncomeAndExpenseCalculatesBalance() {
        authService.register("user1", "111");
        authService.login("user1", "111");
        User user = authService.getCurrentUser();

        financeService.addIncome(user, "Зарплата", 60000);
        financeService.addExpense(user, "Еда", 8300);

        assertEquals(60000.0, user.getWallet().getTotalIncome());
        assertEquals(8300.0, user.getWallet().getTotalExpense());
        assertEquals(51700.0, user.getWallet().getBalance());
    }

    @Test
    void testNegativeAmountThrowsException() {
        assertThrows(IllegalArgumentException.class,
                () -> new Transaction(TransactionType.EXPENSE, "Еда", -100, ""));
    }

    @Test
    void testEmptyCategoryThrowsException() {
        assertThrows(IllegalArgumentException.class,
                () -> new Transaction(TransactionType.INCOME, "  ", 100, ""));
    }

    @Test
    void testSpecificationExampleScenario() {
        authService.register("student", "123");
        authService.login("student", "123");
        User user = authService.getCurrentUser();

        financeService.addExpense(user, "Еда", 300);
        financeService.addExpense(user, "Еда", 500);
        financeService.addExpense(user, "Развлечения", 3000);
        financeService.addExpense(user, "Коммунальные услуги", 3000);
        financeService.addExpense(user, "Такси", 1500);

        financeService.addIncome(user, "Зарплата", 20000);
        financeService.addIncome(user, "Зарплата", 40000);
        financeService.addIncome(user, "Бонус", 3000);

        financeService.setBudget(user, "Еда", 4000);
        financeService.setBudget(user, "Развлечения", 3000);
        financeService.setBudget(user, "Коммунальные услуги", 2500);

        assertEquals(63000.0, user.getWallet().getTotalIncome());
        assertEquals(8300.0, user.getWallet().getTotalExpense());
        assertEquals(3200.0, 4000.0 - user.getWallet().getExpenseForCategory("Еда"));
        assertEquals(0.0, 3000.0 - user.getWallet().getExpenseForCategory("Развлечения"));
        assertEquals(-500.0, 2500.0 - user.getWallet().getExpenseForCategory("Коммунальные услуги"));
    }

    @Test
    void testBudget80PercentAndExceededAlerts() {
        authService.register("user", "123");
        authService.login("user", "123");
        User user = authService.getCurrentUser();

        financeService.addIncome(user, "Зарплата", 50000);
        financeService.setBudget(user, "Еда", 1000);

        List<String> alerts80 = financeService.addExpense(user, "Еда", 850);
        assertTrue(alerts80.stream().anyMatch(a -> a.contains("80%")));

        List<String> alertsExceeded = financeService.addExpense(user, "Еда", 200);
        assertTrue(alertsExceeded.stream().anyMatch(a -> a.contains("Превышен лимит")));
    }

    @Test
    void testExpensesExceedIncomeAlert() {
        authService.register("user", "123");
        authService.login("user", "123");
        User user = authService.getCurrentUser();

        financeService.addIncome(user, "Подарок", 500);
        List<String> alerts = financeService.addExpense(user, "Техника", 1500);
        assertTrue(alerts.stream().anyMatch(a -> a.contains("превысили общие доходы")));
    }

    @Test
    void testSelectedCategoriesCalculationAndMissingNotification() {
        authService.register("user", "123");
        authService.login("user", "123");
        User user = authService.getCurrentUser();

        financeService.addExpense(user, "Еда", 1000);
        financeService.addExpense(user, "Такси", 500);

        var result = financeService.calculateBySelectedCategories(user, List.of("Еда", "Такси", "Спорт"));
        assertEquals(1500.0, result.totalExpense());
        assertEquals(List.of("Спорт"), result.notFoundCategories());
    }

    @Test
    void testRenameCategoryAndRemoveBudget() {
        authService.register("user", "123");
        authService.login("user", "123");
        User user = authService.getCurrentUser();

        financeService.addExpense(user, "Кафе", 700);
        financeService.setBudget(user, "Кафе", 2000);

        assertTrue(financeService.renameCategory(user, "Кафе", "Рестораны"));
        assertEquals(700.0, user.getWallet().getExpenseForCategory("Рестораны"));
        assertTrue(financeService.removeBudget(user, "Рестораны"));
        assertFalse(user.getWallet().getBudgets().containsKey("рестораны"));
    }

    @Test
    void testPersistenceSaveOnLogoutAndLoadOnLogin() {
        authService.register("alex", "pass");
        authService.login("alex", "pass");
        financeService.addIncome(authService.getCurrentUser(), "Фриланс", 12000);
        financeService.setBudget(authService.getCurrentUser(), "Еда", 3000);
        authService.logout();

        assertTrue(authService.login("alex", "pass"));
        assertEquals(12000.0, authService.getCurrentUser().getWallet().getTotalIncome());
        assertEquals(3000.0, authService.getCurrentUser().getWallet().getBudgets().get("еда"));
    }

    @Test
    void testExportAndImportJsonWallet() throws IOException {
        authService.register("user", "123");
        authService.login("user", "123");
        User user = authService.getCurrentUser();
        financeService.addIncome(user, "Бонус", 5000);

        Path jsonFile = tempDir.resolve("export.json");
        financeService.exportWalletJson(user, jsonFile.toString());

        user.getWallet().addTransaction(new Transaction(TransactionType.EXPENSE, "Тест", 1000, ""));
        financeService.importWalletJson(user, jsonFile.toString());

        assertEquals(5000.0, user.getWallet().getBalance());
    }

    @Test
    void testExportCsvFile() throws IOException {
        authService.register("user", "123");
        authService.login("user", "123");
        financeService.addIncome(authService.getCurrentUser(), "Зарплата", 10000);

        Path csvFile = tempDir.resolve("out.csv");
        financeService.exportWalletCsv(authService.getCurrentUser(), csvFile.toString());
        assertTrue(csvFile.toFile().exists());
    }

    @Test
    void testTransferBetweenUsersSuccess() {
        authService.register("alice", "111");
        authService.register("bob", "222");

        authService.login("alice", "111");
        financeService.addIncome(authService.getCurrentUser(), "Зарплата", 10000);
        financeService.transfer(authService.getCurrentUser(), "bob", 2500);
        assertEquals(7500.0, authService.getCurrentUser().getWallet().getBalance());
        authService.logout();

        authService.login("bob", "222");
        assertEquals(2500.0, authService.getCurrentUser().getWallet().getBalance());
    }

    @Test
    void testTransferInsufficientFundsThrows() {
        authService.register("alice", "111");
        authService.register("bob", "222");
        authService.login("alice", "111");

        assertThrows(IllegalArgumentException.class,
                () -> financeService.transfer(authService.getCurrentUser(), "bob", 500));
    }

    @Test
    void testTransferToSelfThrows() {
        authService.register("alice", "111");
        authService.login("alice", "111");
        financeService.addIncome(authService.getCurrentUser(), "Депозит", 1000);

        assertThrows(IllegalArgumentException.class,
                () -> financeService.transfer(authService.getCurrentUser(), "alice", 100));
    }
}
