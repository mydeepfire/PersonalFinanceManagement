package com.pfm.service;

import com.pfm.model.User;
import com.pfm.storage.WalletStorage;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class AuthService {
    private final Map<String, User> users = new HashMap<>();
    private final WalletStorage storage;
    private User currentUser;

    public AuthService(WalletStorage storage) {
        this.storage = storage;
    }

    public boolean register(String login, String password) {
        String key = login.trim().toLowerCase();
        if (users.containsKey(key)) {
            return false;
        }
        User user = new User(login.trim(), password);
        user.setWallet(storage.loadWallet(user.getLogin()));
        users.put(key, user);
        return true;
    }

    public boolean login(String login, String password) {
        String key = login.trim().toLowerCase();
        User user = users.get(key);
        if (user == null || !user.checkPassword(password)) {
            return false;
        }
        user.setWallet(storage.loadWallet(user.getLogin()));
        currentUser = user;
        return true;
    }

    public void logout() {
        if (currentUser != null) {
            storage.saveWallet(currentUser.getLogin(), currentUser.getWallet());
            currentUser = null;
        }
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public Optional<User> findUserByLogin(String login) {
        if (login == null) return Optional.empty();
        return Optional.ofNullable(users.get(login.trim().toLowerCase()));
    }
}
