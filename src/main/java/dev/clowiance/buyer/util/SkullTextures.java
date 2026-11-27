package dev.clowiance.buyer.util;

import lombok.experimental.UtilityClass;
import org.bukkit.Bukkit;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@UtilityClass
public class SkullTextures {

    private final Pattern URL = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+)\"");

    // base64 с minecraft-heads содержит json со ссылкой на скин, при любой ошибке остается обычная голова
    public void apply(SkullMeta meta, String base64) {
        try {
            String json = new String(Base64.getDecoder().decode(base64.trim()), StandardCharsets.UTF_8);
            Matcher matcher = URL.matcher(json);
            if (!matcher.find()) {
                return;
            }
            PlayerProfile profile = Bukkit.createPlayerProfile(UUID.nameUUIDFromBytes(base64.getBytes(StandardCharsets.UTF_8)), "cwbuyer");
            // старые значения содержат http, сервер ждет https
            String url = matcher.group(1).replaceFirst("^http://", "https://");
            profile.getTextures().setSkin(URI.create(url).toURL());
            meta.setOwnerProfile(profile);
        } catch (Exception | LinkageError ignored) {
            // неверная текстура не должна ломать меню
        }
    }
}
