package dev.clowiance.buyer.economy.impl;

import dev.clowiance.buyer.economy.Economy;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.profile.ProfileManager;

import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;

// запасной вариант без vault, баланс лежит в профиле игрока
@RequiredArgsConstructor
public final class InternalEconomy implements Economy {

    private final ProfileManager profiles;

    @Override
    public String name() {
        return "internal";
    }

    @Override
    public double balance(Player player) {
        BuyerProfile profile = profiles.find(player.getUniqueId());
        return profile == null ? 0 : profile.getBalance();
    }

    @Override
    public boolean has(Player player, double amount) {
        return balance(player) >= amount;
    }

    @Override
    public boolean deposit(Player player, double amount) {
        BuyerProfile profile = profiles.find(player.getUniqueId());
        if (profile == null) {
            return false;
        }
        profile.addBalance(amount);
        return true;
    }

    @Override
    public boolean withdraw(Player player, double amount) {
        BuyerProfile profile = profiles.find(player.getUniqueId());
        return profile != null && profile.takeBalance(amount);
    }
}
