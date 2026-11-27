package dev.clowiance.buyer.util.actionbar;

import org.bukkit.entity.Player;

// на paper и folia используется adventure, на чистом spigot запасной путь через bungee chat
// реализации разнесены по классам, чтобы отсутствующие библиотеки не ломали загрузку
public final class ActionBar {

    private static final Sender SENDER = pick();

    private ActionBar() {
    }

    interface Sender {
        void send(Player player, String legacyText);
    }

    public static void send(Player player, String legacyText) {
        SENDER.send(player, legacyText);
    }

    private static Sender pick() {
        try {
            Class.forName("net.kyori.adventure.text.Component");
            Player.class.getMethod("sendActionBar", Class.forName("net.kyori.adventure.text.Component"));
            return new PaperActionBar();
        } catch (ReflectiveOperationException | LinkageError e) {
            return new SpigotActionBar();
        }
    }
}
