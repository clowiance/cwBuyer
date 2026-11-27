package dev.clowiance.buyer.economy;

import org.bukkit.entity.Player;

public interface Economy {

    String name();

    double balance(Player player);

    boolean has(Player player, double amount);

    boolean deposit(Player player, double amount);

    boolean withdraw(Player player, double amount);
}
