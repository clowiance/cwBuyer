package dev.clowiance.buyer.util.actionbar;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;

final class PaperActionBar implements ActionBar.Sender {

    // готовые строки содержат hex в формате §x§r§r§g§g§b§b, его нужно разобрать явно
    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder()
            .character('\u00a7')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    @Override
    public void send(Player player, String legacyText) {
        player.sendActionBar(SERIALIZER.deserialize(legacyText));
    }
}
