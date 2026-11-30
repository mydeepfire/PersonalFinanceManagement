package com.pfm.storage;

import com.pfm.model.Wallet;
import java.io.IOException;

public interface WalletStorage {
    void saveWallet(String login, Wallet wallet);
    Wallet loadWallet(String login);
    void exportToJson(String filePath, Wallet wallet) throws IOException;
    Wallet importFromJson(String filePath) throws IOException;
    void exportToCsv(String filePath, Wallet wallet) throws IOException;
}
