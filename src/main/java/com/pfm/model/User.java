package com.pfm.model;

public class User {
    private final String login;
    private final String password;
    private Wallet wallet;

    public User(String login, String password) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("Логин не может быть пустым.");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Пароль не может быть пустым.");
        }
        this.login = login.trim();
        this.password = password;
        this.wallet = new Wallet();
    }

    public String getLogin() { return login; }
    public boolean checkPassword(String inputPassword) { return this.password.equals(inputPassword); }
    public Wallet getWallet() { return wallet; }
    public void setWallet(Wallet wallet) { this.wallet = wallet; }
}
