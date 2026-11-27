package dev.clowiance.buyer.wipe;

import dev.clowiance.buyer.configuration.Settings;
import dev.clowiance.buyer.database.Database;
import dev.clowiance.buyer.database.table.MetaTable;
import dev.clowiance.buyer.database.table.ProfileTable;
import dev.clowiance.buyer.invest.InvestManager;
import dev.clowiance.buyer.profile.ProfileManager;
import dev.clowiance.buyer.stats.SalesStats;
import dev.clowiance.buyer.util.Live;

import lombok.RequiredArgsConstructor;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;

// точка отсчета вайпа: от нее считается задержка открытия магазина
@RequiredArgsConstructor
public final class WipeManager {

    private static final String KEY_START = "wipe_start";
    private static final String KEY_SALT = "shop_salt";

    private final Database database;
    private final MetaTable meta;
    private final ProfileTable profileTable;
    private final ProfileManager profiles;
    private final SalesStats stats;
    private final InvestManager invest;
    private final Live<Settings> settings;
    private final Logger log;

    private volatile long wipeStart;
    private volatile long salt;

    public void init() throws SQLException {
        var storedStart = meta.get(KEY_START);
        if (storedStart.isPresent()) {
            wipeStart = Long.parseLong(storedStart.get());
        } else {
            wipeStart = configuredStart().orElse(Instant.now()).toEpochMilli();
            meta.set(KEY_START, Long.toString(wipeStart));
            log.info("Точка вайпа установлена: " + Instant.ofEpochMilli(wipeStart));
        }
        var storedSalt = meta.get(KEY_SALT);
        if (storedSalt.isPresent()) {
            salt = Long.parseLong(storedSalt.get());
        } else {
            salt = ThreadLocalRandom.current().nextLong();
            meta.set(KEY_SALT, Long.toString(salt));
        }
    }

    public Instant start() {
        return Instant.ofEpochMilli(wipeStart);
    }

    public long salt() {
        return salt;
    }

    public Instant shopOpensAt() {
        return start().plus(Duration.ofHours(settings.get().wipe().shopDelayHours()));
    }

    public boolean shopOpen() {
        return !Instant.now().isBefore(shopOpensAt());
    }

    public Duration untilShopOpens() {
        Duration left = Duration.between(Instant.now(), shopOpensAt());
        return left.isNegative() ? Duration.ZERO : left;
    }

    // новый вайп: статистика, инвестиции и прогресс игроков обнуляются
    public void wipe() throws SQLException {
        // сначала сбрасываем память, затем дожидаемся старых записей, и только потом чистим бд
        profiles.resetAll();
        stats.clear();
        invest.reset();
        database.barrier();
        profileTable.wipe(settings.get().sale().baseMultiplier());
        wipeStart = System.currentTimeMillis();
        salt = ThreadLocalRandom.current().nextLong();
        meta.set(KEY_START, Long.toString(wipeStart));
        meta.set(KEY_SALT, Long.toString(salt));
        log.info("Выполнен вайп данных скупщика");
    }

    private java.util.Optional<Instant> configuredStart() {
        String raw = settings.get().wipe().start();
        if (raw == null || raw.isBlank()) {
            return java.util.Optional.empty();
        }
        ZoneId zone = settings.get().wipe().zone();
        try {
            return java.util.Optional.of(LocalDateTime.parse(raw.trim()).atZone(zone).toInstant());
        } catch (DateTimeParseException ignored) {
            // пробуем как дату без времени
        }
        try {
            return java.util.Optional.of(LocalDate.parse(raw.trim()).atStartOfDay(zone).toInstant());
        } catch (DateTimeParseException e) {
            log.warning("Не удалось разобрать wipe.start: " + raw);
            return java.util.Optional.empty();
        }
    }
}
