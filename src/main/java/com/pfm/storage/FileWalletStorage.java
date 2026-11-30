package com.pfm.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.pfm.model.Transaction;
import com.pfm.model.Wallet;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class FileWalletStorage implements WalletStorage {
    private final String dataDir;
    private final Gson gson;

    public FileWalletStorage() {
        this("data");
    }

    public FileWalletStorage(String dataDir) {
        this.dataDir = dataDir;
        this.gson = new GsonBuilder().setPrettyPrinting().create();
        File dir = new File(dataDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    @Override
    public void saveWallet(String login, Wallet wallet) {
        Path path = Path.of(dataDir, login.toLowerCase() + "_wallet.json");
        try {
            String json = gson.toJson(wallet);
            Files.writeString(path, json, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.out.println("[ERROR] Не удалось сохранить кошелек: " + e.getMessage());
        }
    }

    @Override
    public Wallet loadWallet(String login) {
        Path path = Path.of(dataDir, login.toLowerCase() + "_wallet.json");
        if (!Files.exists(path)) {
            return new Wallet();
        }
        try {
            String json = Files.readString(path, StandardCharsets.UTF_8);
            Wallet wallet = gson.fromJson(json, Wallet.class);
            return wallet != null ? wallet : new Wallet();
        } catch (Exception e) {
            System.out.println("[WARNING] Ошибка чтения файла кошелька, создан новый.");
            return new Wallet();
        }
    }

    @Override
    public void exportToJson(String filePath, Wallet wallet) throws IOException {
        Files.writeString(Path.of(filePath), gson.toJson(wallet), StandardCharsets.UTF_8);
    }

    @Override
    public Wallet importFromJson(String filePath) throws IOException {
        String json = Files.readString(Path.of(filePath), StandardCharsets.UTF_8);
        Wallet imported = gson.fromJson(json, Wallet.class);
        if (imported == null) {
            throw new IOException("Файл пуст или имеет некорректный JSON-формат.");
        }
        return imported;
    }

    @Override
    public void exportToCsv(String filePath, Wallet wallet) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("Timestamp;Type;Category;Amount;Description");
        for (Transaction t : wallet.getTransactions()) {
            lines.add(String.format("%s;%s;%s;%.2f;%s",
                    t.getTimestamp(), t.getType().name(), t.getCategory(), t.getAmount(), t.getDescription()));
        }
        Files.write(Path.of(filePath), lines, StandardCharsets.UTF_8);
    }
}
