package dev.clowiance.buyer.economy.impl;

import dev.clowiance.buyer.economy.Economy;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;

// vault подключается через рефлексию, чтобы не тянуть его api на этапе сборки
public final class VaultEconomy implements Economy {

    private final Object provider;
    private final String providerName;
    private final Method getBalance;
    private final Method has;
    private final Method deposit;
    private final Method withdraw;
    private final Method success;

    private VaultEconomy(Object provider, String providerName, Class<?> economyClass, Class<?> responseClass)
            throws NoSuchMethodException {
        this.provider = provider;
        this.providerName = providerName;
        this.getBalance = economyClass.getMethod("getBalance", OfflinePlayer.class);
        this.has = economyClass.getMethod("has", OfflinePlayer.class, double.class);
        this.deposit = economyClass.getMethod("depositPlayer", OfflinePlayer.class, double.class);
        this.withdraw = economyClass.getMethod("withdrawPlayer", OfflinePlayer.class, double.class);
        this.success = responseClass.getMethod("transactionSuccess");
    }

    public static Optional<VaultEconomy> tryCreate() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            return Optional.empty();
        }
        try {
            Class<?> economyClass = Class.forName("net.milkbowl.vault.economy.Economy");
            Class<?> responseClass = Class.forName("net.milkbowl.vault.economy.EconomyResponse");
            RegisteredServiceProvider<?> registration = Bukkit.getServicesManager().getRegistration(economyClass);
            if (registration == null) {
                return Optional.empty();
            }
            Object provider = registration.getProvider();
            return Optional.of(new VaultEconomy(provider, registration.getPlugin().getName(), economyClass, responseClass));
        } catch (ReflectiveOperationException e) {
            return Optional.empty();
        }
    }

    @Override
    public String name() {
        return "vault:" + providerName;
    }

    @Override
    public double balance(Player player) {
        Object result = invoke(getBalance, player);
        return result instanceof Double value ? value : 0;
    }

    @Override
    public boolean has(Player player, double amount) {
        return invoke(has, player, amount) instanceof Boolean value && value;
    }

    @Override
    public boolean deposit(Player player, double amount) {
        return transaction(deposit, player, amount);
    }

    @Override
    public boolean withdraw(Player player, double amount) {
        return transaction(withdraw, player, amount);
    }

    private boolean transaction(Method method, Player player, double amount) {
        Object response = invoke(method, player, amount);
        if (response == null) {
            return false;
        }
        try {
            return (boolean) success.invoke(response);
        } catch (IllegalAccessException | InvocationTargetException e) {
            return false;
        }
    }

    private Object invoke(Method method, Object... args) {
        try {
            return method.invoke(provider, args);
        } catch (IllegalAccessException | InvocationTargetException e) {
            return null;
        }
    }
}
