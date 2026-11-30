package com.pfm.ui;

import com.pfm.model.Transaction;
import com.pfm.model.User;
import com.pfm.service.AuthService;
import com.pfm.service.FinanceService;
import com.pfm.storage.FileWalletStorage;
import com.pfm.storage.WalletStorage;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

public class ConsoleApp {
    private final Scanner scanner = new Scanner(System.in);
    private final WalletStorage storage = new FileWalletStorage();
    private final AuthService authService = new AuthService(storage);
    private final FinanceService financeService = new FinanceService(authService, storage);

    public void start() {
        System.out.println("=== PersonalFinancialManagement (введите 'help' для справки) ===");
        while (true) {
            if (authService.getCurrentUser() == null) {
                if (!handleAuthMenu()) break;
            } else {
                handleUserMenu();
            }
        }
    }

    private boolean handleAuthMenu() {
        System.out.println("""
                
                [1] Вход  |  [2] Регистрация  |  [help] Справка  |  [0] Выход
                Команда:""");
        String cmd = scanner.nextLine().trim().toLowerCase();

        try {
            switch (cmd) {
                case "1", "login" -> {
                    String login = readNonEmpty("Логин: ");
                    String pass = readNonEmpty("Пароль: ");
                    if (authService.login(login, pass)) {
                        System.out.println("[OK] Вход выполнен. Добро пожаловать, " + login + "!");
                    } else {
                        System.out.println("[ERROR] Неверный логин или пароль.");
                    }
                }
                case "2", "register" -> {
                    String login = readNonEmpty("Придумайте логин: ");
                    String pass = readNonEmpty("Придумайте пароль: ");
                    if (authService.register(login, pass)) {
                        System.out.println("[OK] Пользователь '" + login + "' зарегистрирован.");
                    } else {
                        System.out.println("[ERROR] Логин уже занят.");
                    }
                }
                case "help" -> printHelp();
                case "0", "exit" -> {
                    System.out.println("Завершение работы.");
                    return false;
                }
                default -> System.out.println("[ERROR] Неизвестная команда. Введите 1, 2, help или 0.");
            }
        } catch (IllegalArgumentException e) {
            System.out.println("[ERROR] " + e.getMessage());
        }
        return true;
    }

    private void handleUserMenu() {
        User user = authService.getCurrentUser();
        System.out.printf("""
                
                --- Кабинет [%s] (Баланс: %.1f) ---
                1. Добавить доход                 6. Подсчет по выбранным категориям
                2. Добавить расход                7. Перевод другому пользователю
                3. Установить/изменить бюджет     8. Переименовать категорию / удалить бюджет
                4. Статистика в терминал          9. Экспорт / Импорт (TXT, JSON, CSV)
                5. История операций              10. Справка (help)
                0. Сохранить и выйти из аккаунта
                Выберите действие:%n""", user.getLogin(), user.getWallet().getBalance());

        String cmd = scanner.nextLine().trim().toLowerCase();
        try {
            switch (cmd) {
                case "1" -> {
                    String cat = readNonEmpty("Категория дохода: ");
                    double amount = readPositiveDouble("Сумма: ");
                    List<String> alerts = financeService.addIncome(user, cat, amount);
                    System.out.println("[OK] Доход добавлен.");
                    alerts.forEach(System.out::println);
                }
                case "2" -> {
                    String cat = readNonEmpty("Категория расхода: ");
                    double amount = readPositiveDouble("Сумма: ");
                    List<String> alerts = financeService.addExpense(user, cat, amount);
                    System.out.println("[OK] Расход добавлен.");
                    alerts.forEach(System.out::println);
                }
                case "3" -> {
                    String cat = readNonEmpty("Категория для бюджета: ");
                    double limit = readNonNegativeDouble("Лимит бюджета: ");
                    List<String> alerts = financeService.setBudget(user, cat, limit);
                    System.out.println("[OK] Бюджет установлен.");
                    alerts.forEach(System.out::println);
                }
                case "4" -> System.out.println("\n" + financeService.buildStatisticsReport(user));
                case "5" -> {
                    List<Transaction> list = user.getWallet().getTransactions();
                    if (list.isEmpty()) System.out.println("Операций пока нет.");
                    else list.forEach(System.out::println);
                }
                case "6" -> {
                    String raw = readNonEmpty("Введите категории через запятую (например: Еда, Такси): ");
                    var res = financeService.calculateBySelectedCategories(user, Arrays.asList(raw.split(",")));
                    res.notFoundCategories().forEach(c -> System.out.println("[WARNING] Категория не найдена: " + c));
                    res.categoryDetails().forEach((k, v) ->
                            System.out.printf("- %-18s | Доходы: %10.1f | Расходы: %10.1f%n", k, v[0], v[1]));
                    System.out.printf("Итого по выборке -> Доходы: %.1f | Расходы: %.1f%n",
                            res.totalIncome(), res.totalExpense());
                }
                case "7" -> {
                    String target = readNonEmpty("Логин получателя: ");
                    double amount = readPositiveDouble("Сумма перевода: ");
                    List<String> alerts = financeService.transfer(user, target, amount);
                    System.out.println("[OK] Перевод выполнен.");
                    alerts.forEach(System.out::println);
                }
                case "8" -> handleEditMenu(user);
                case "9" -> handleExportImportMenu(user);
                case "10", "help" -> printHelp();
                case "0" -> {
                    authService.logout();
                    System.out.println("[INFO] Данные сохранены. Выход из аккаунта выполнен.");
                }
                default -> System.out.println("[ERROR] Неизвестная команда. Введите номер от 0 до 10 или help.");
            }
        } catch (IllegalArgumentException | IOException e) {
            System.out.println("[ERROR] " + e.getMessage());
        }
    }

    private void handleEditMenu(User user) {
        System.out.println("1. Переименовать категорию  |  2. Удалить бюджет категории");
        String sub = scanner.nextLine().trim();
        if ("1".equals(sub)) {
            String oldName = readNonEmpty("Текущее название категории: ");
            String newName = readNonEmpty("Новое название категории: ");
            if (financeService.renameCategory(user, oldName, newName)) {
                System.out.println("[OK] Категория переименована.");
            } else {
                System.out.println("[ERROR] Категория не найдена.");
            }
        } else if ("2".equals(sub)) {
            String cat = readNonEmpty("Категория для удаления бюджета: ");
            if (financeService.removeBudget(user, cat)) {
                System.out.println("[OK] Бюджет удален.");
            } else {
                System.out.println("[ERROR] Бюджет для данной категории не задан.");
            }
        } else {
            System.out.println("[ERROR] Неверный выбор.");
        }
    }

    private void handleExportImportMenu(User user) throws IOException {
        System.out.println("1. Отчет в TXT  |  2. Экспорт кошелька в JSON  |  3. Импорт кошелька из JSON  |  4. Экспорт в CSV");
        String sub = scanner.nextLine().trim();
        switch (sub) {
            case "1" -> {
                String path = readNonEmpty("Имя файла (например, report.txt): ");
                financeService.saveReportToTextFile(user, path);
                System.out.println("[OK] Отчет сохранен в " + path);
            }
            case "2" -> {
                String path = readNonEmpty("Имя файла (например, backup.json): ");
                financeService.exportWalletJson(user, path);
                System.out.println("[OK] Кошелек экспортирован в " + path);
            }
            case "3" -> {
                String path = readNonEmpty("Имя JSON-файла для загрузки: ");
                financeService.importWalletJson(user, path);
                System.out.println("[OK] Данные кошелька импортированы из " + path);
            }
            case "4" -> {
                String path = readNonEmpty("Имя CSV-файла (например, transactions.csv): ");
                financeService.exportWalletCsv(user, path);
                System.out.println("[OK] Операции выгружены в " + path);
            }
            default -> System.out.println("[ERROR] Неверный выбор.");
        }
    }

    private void printHelp() {
        System.out.println("""
                
                === СПРАВКА ПО КОМАНДАМ ===
                - Вход / Регистрация: создайте профиль, данные сохраняются в data/<login>_wallet.json.
                - Доходы и расходы: вводятся с указанием категории (например: Еда, Зарплата) и суммы > 0.
                - Бюджеты: задают лимит расходов на категорию. При достижении 80% и 100% выводятся предупреждения.
                - Подсчет по категориям: введите несколько категорий через запятую (Еда, Такси).
                - Переводы: перевод средств другому зарегистрированному пользователю по логину.
                - Экспорт/Импорт: сохранение статистики в TXT, резервное копирование в JSON и выгрузка в CSV.
                ===========================""");
    }
    private String readNonEmpty(String prompt) {
        while (true) {
            System.out.print(prompt);
            String s = scanner.nextLine().trim();
            if (!s.isEmpty()) return s;
            System.out.println("[ERROR] Значение не может быть пустым.");
        }
    }
    private double readPositiveDouble(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                double val = Double.parseDouble(scanner.nextLine().trim().replace(",", "."));
                if (val > 0) return val;
                System.out.println("[ERROR] Введите число больше нуля.");
            } catch (NumberFormatException e) {
                System.out.println("[ERROR] Некорректный формат числа.");
            }
        }
    }
    private double readNonNegativeDouble(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                double val = Double.parseDouble(scanner.nextLine().trim().replace(",", "."));
                if (val >= 0) return val;
                System.out.println("[ERROR] Число не может быть отрицательным.");
            } catch (NumberFormatException e) {
                System.out.println("[ERROR] Некорректный формат числа.");
            }
        }
    }
}