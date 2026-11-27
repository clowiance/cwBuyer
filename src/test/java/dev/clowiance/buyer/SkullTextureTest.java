package dev.clowiance.buyer;

import dev.clowiance.buyer.configuration.loader.LevelLoader;
import dev.clowiance.buyer.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkullTextureTest {

    private static String defaultTexture() {
        var file = YamlConfiguration.loadConfiguration(new InputStreamReader(
                SkullTextureTest.class.getClassLoader().getResourceAsStream("levels.yml"), StandardCharsets.UTF_8));
        return LevelLoader.load(file, Logger.getAnonymousLogger()).headTexture();
    }

    @Test
    void defaultLevelHeadIsAGiftTextureOnMojangServers() {
        String texture = defaultTexture();
        assertFalse(texture.isBlank(), "в levels.yml должна быть текстура по умолчанию");
        String json = new String(Base64.getDecoder().decode(texture), StandardCharsets.UTF_8);
        assertTrue(json.contains("textures.minecraft.net/texture/"), json);
        assertTrue(json.matches("(?s).*\"url\"\\s*:\\s*\"https?://textures\\.minecraft\\.net/texture/[0-9a-f]{40,}\".*"), json);
    }

    @Test
    void headWithTextureStillBuildsAsPlayerHead() {
        MockBukkit.mock();
        try {
            ItemStack head = ItemBuilder.of(Material.PLAYER_HEAD).headTexture(defaultTexture()).name("&bУровень").build();
            assertEquals(Material.PLAYER_HEAD, head.getType());
            assertTrue(head.hasItemMeta());
        } finally {
            MockBukkit.unmock();
        }
    }
}
