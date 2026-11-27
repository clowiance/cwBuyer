package dev.clowiance.buyer.profile;

import dev.clowiance.buyer.configuration.Settings;
import dev.clowiance.buyer.database.Database;
import dev.clowiance.buyer.database.table.ProfileTable;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.util.Live;

import lombok.RequiredArgsConstructor;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

@RequiredArgsConstructor
public final class ProfileManager {

    private final Database database;
    private final ProfileTable table;
    private final Live<Settings> settings;
    private final Logger log;

    private final Map<UUID, BuyerProfile> cache = new ConcurrentHashMap<>();

    // блокирующая загрузка, вызывается только из асинхронных потоков
    public BuyerProfile load(UUID uuid, String name) throws SQLException {
        // профиль уже в памяти при повторном входе до выхода старой сессии, его и используем
        BuyerProfile cached = cache.get(uuid);
        if (cached != null) {
            cached.setName(name);
            return cached;
        }
        // быстрый перезаход: дожидаемся записи прошлой сессии, иначе прочитаем устаревшие данные
        database.barrier();
        BuyerProfile profile = new BuyerProfile(uuid, name, settings.get().sale().baseMultiplier());
        boolean found = table.load(profile);
        profile.setName(name);
        if (!found) {
            profile.markDirty();
        }
        cache.put(uuid, profile);
        return profile;
    }

    public BuyerProfile find(UUID uuid) {
        return cache.get(uuid);
    }

    public Collection<BuyerProfile> all() {
        return cache.values();
    }

    public long today() {
        return Instant.now().atZone(settings.get().wipe().zone()).toLocalDate().toEpochDay();
    }

    public void saveAsync(BuyerProfile profile) {
        if (!profile.isDirty()) {
            return;
        }
        var snapshot = profile.snapshot();
        database.submit("профиль " + profile.getName(), connection -> table.save(snapshot));
    }

    public void saveDirty() {
        cache.values().forEach(this::saveAsync);
    }

    public void unload(UUID uuid) {
        BuyerProfile profile = cache.remove(uuid);
        if (profile != null) {
            // принудительное сохранение при выходе, даже если флаг сброшен
            profile.markDirty();
            saveAsync(profile);
        }
    }

    // синхронное сохранение для остановки плагина
    public void saveAllBlocking() {
        for (BuyerProfile profile : cache.values()) {
            try {
                if (profile.isDirty()) {
                    table.save(profile.snapshot());
                }
            } catch (SQLException e) {
                log.log(Level.SEVERE, "Не удалось сохранить профиль " + profile.getName(), e);
            }
        }
    }

    // счетчик покупок живет в окне цен, запись уходит в очередь базы
    public int recordPurchase(BuyerProfile profile, String productId, long windowKey) {
        int count = profile.recordPurchase(productId, windowKey);
        database.submit("покупка " + productId,
                connection -> table.savePurchase(profile.getUuid(), productId, windowKey, count));
        return count;
    }

    public void resetAll() {
        double base = settings.get().sale().baseMultiplier();
        cache.values().forEach(profile -> profile.resetProgress(base));
    }
}
