package dev.clowiance.buyer.shop;

import dev.clowiance.buyer.configuration.Settings;
import dev.clowiance.buyer.configuration.data.ShopSettings;
import dev.clowiance.buyer.database.Database;
import dev.clowiance.buyer.database.table.MetaTable;
import dev.clowiance.buyer.economy.Economy;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.model.shop.ProductKind;
import dev.clowiance.buyer.model.shop.ProductPool;
import dev.clowiance.buyer.model.shop.ShopProduct;
import dev.clowiance.buyer.profile.ProfileManager;
import dev.clowiance.buyer.util.Live;
import dev.clowiance.buyer.wipe.WipeManager;

import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// витрина: редкие товары фиксированы, сменные и опыт меняются раз в сутки или за монетки
@RequiredArgsConstructor
public final class ShopManager {

    public enum Status {
        OK, CLOSED, UNKNOWN, NOT_AVAILABLE, NOT_ENOUGH_POINTS
    }

    public record PurchaseResult(Status status, ShopProduct product, long price) {
    }

    public enum RefreshStatus {
        OK, CLOSED, NOT_ENOUGH_COINS
    }

    // состав витрины на текущий момент
    public record Showcase(List<ShopProduct> rare, List<ShopProduct> rotating, ShopProduct experience) {
    }

    private static final String KEY_REFRESH_EPOCH = "shop_refresh_epoch";
    private static final String KEY_REFRESH_COUNT = "shop_refresh_count";

    private final Database database;
    private final MetaTable meta;
    private final Live<Settings> settings;
    private final Live<List<ShopProduct>> products;
    private final Live<Economy> economy;
    private final ProfileManager profiles;
    private final WipeManager wipe;
    private final ProductDelivery delivery;
    private final BoosterManager boosters;

    private final Object refreshLock = new Object();
    private long refreshEpoch = Long.MIN_VALUE;
    private int refreshCount;

    public void load() throws SQLException {
        synchronized (refreshLock) {
            refreshEpoch = meta.get(KEY_REFRESH_EPOCH).map(Long::parseLong).orElse(Long.MIN_VALUE);
            refreshCount = meta.get(KEY_REFRESH_COUNT).map(Integer::parseInt).orElse(0);
        }
    }

    public List<ShopProduct> products() {
        return products.get();
    }

    public Optional<ShopProduct> find(String id) {
        return products.get().stream().filter(p -> p.id().equals(id)).findFirst();
    }

    public ShopRotation rotation() {
        ShopSettings shop = settings.get().shop();
        return new ShopRotation(wipe.salt(), settings.get().wipe().zone(),
                shop.repricesPerDay(), shop.priceVariance(), shop.priceRounding());
    }

    // сколько сменных слотов открыто игроку по его уровню
    public int unlockedSlots(BuyerProfile profile) {
        int open = 0;
        for (int level : settings.get().shop().rotatingUnlockLevels()) {
            if (level <= profile.getLevel()) {
                open++;
            }
        }
        return open;
    }

    public int totalRotatingSlots() {
        return settings.get().shop().rotatingUnlockLevels().size();
    }

    // уровень, на котором откроется слот с этим номером, нумерация с нуля
    public int unlockLevel(int slotIndex) {
        return settings.get().shop().rotatingUnlockLevels().get(slotIndex);
    }

    // товары пула, которые крутятся: всё, что не редкое и не опыт
    private List<ShopProduct> rotatingPool() {
        return products.get().stream()
                .filter(p -> p.pool() == ProductPool.DAILY && p.kind() != ProductKind.EXPERIENCE).toList();
    }

    private List<ShopProduct> experiencePool() {
        return products.get().stream().filter(p -> p.kind() == ProductKind.EXPERIENCE).toList();
    }

    public List<ShopProduct> rarePool() {
        return products.get().stream().filter(p -> p.pool() == ProductPool.RARE).toList();
    }

    // все товары, которые могут выпасть на сменные места и в слот опыта, для меню просмотра
    public List<ShopProduct> possibleProducts() {
        List<ShopProduct> result = new ArrayList<>(rotatingPool());
        result.addAll(experiencePool());
        return result;
    }

    public Showcase showcase() {
        ShopRotation rotation = rotation();
        long epoch = rotation.layoutEpoch(Instant.now());
        int refreshes = refreshesToday(epoch);
        List<ShopProduct> rotating = rotation.select(rotatingPool(), epoch, refreshes, totalRotatingSlots(), "rotating");
        List<ShopProduct> xp = rotation.select(experiencePool(), epoch, refreshes, 1, "experience");
        return new Showcase(rarePool(), rotating, xp.isEmpty() ? null : xp.get(0));
    }

    private int refreshesToday(long layoutEpoch) {
        synchronized (refreshLock) {
            return refreshEpoch == layoutEpoch ? refreshCount : 0;
        }
    }

    public int refreshesToday() {
        return refreshesToday(rotation().layoutEpoch(Instant.now()));
    }

    // каждое следующее обновление за сутки дороже предыдущего
    public long refreshCost() {
        ShopSettings shop = settings.get().shop();
        return Math.round(shop.refreshCost() * Math.pow(shop.refreshGrowth(), refreshesToday()));
    }

    public RefreshStatus refresh(Player player) {
        if (!wipe.shopOpen()) {
            return RefreshStatus.CLOSED;
        }
        long cost = refreshCost();
        synchronized (refreshLock) {
            if (cost > 0 && !economy.get().withdraw(player, cost)) {
                return RefreshStatus.NOT_ENOUGH_COINS;
            }
            long epoch = rotation().layoutEpoch(Instant.now());
            refreshCount = (refreshEpoch == epoch ? refreshCount : 0) + 1;
            refreshEpoch = epoch;
            long savedEpoch = refreshEpoch;
            int savedCount = refreshCount;
            database.submit("обновление магазина", connection -> {
                meta.set(KEY_REFRESH_EPOCH, Long.toString(savedEpoch));
                meta.set(KEY_REFRESH_COUNT, Integer.toString(savedCount));
            });
        }
        return RefreshStatus.OK;
    }

    // ключ окна цен: у сменных товаров период цен, у редких ноль на весь вайп
    public long windowKey(ShopProduct product) {
        if (product.pool() == ProductPool.RARE) {
            return 0;
        }
        ShopRotation rotation = rotation();
        return rotation.priceEpoch(Instant.now());
    }

    // цена без учета покупок игрока
    public long basePrice(ShopProduct product) {
        ShopRotation rotation = rotation();
        return rotation.price(product, rotation.priceEpoch(Instant.now()));
    }

    // каждая покупка в окне цен поднимает цену товара для игрока
    public long price(BuyerProfile profile, ShopProduct product) {
        int bought = profile.purchaseCount(product.id(), windowKey(product));
        double growth = Math.pow(1.0 + settings.get().shop().purchaseGrowth(), bought);
        return Math.max(1, Math.round(basePrice(product) * growth));
    }

    // сколько осталось до сброса цены, у редких товаров сброса нет
    public Optional<Duration> untilPriceReset(ShopProduct product) {
        if (product.pool() == ProductPool.RARE) {
            return Optional.empty();
        }
        return Optional.of(Duration.between(Instant.now(), rotation().nextReprice(Instant.now())));
    }

    public Duration untilShuffle() {
        return Duration.between(Instant.now(), rotation().nextShuffle(Instant.now()));
    }

    // товар доступен игроку, если он сейчас на витрине и его слот открыт по уровню
    public boolean available(BuyerProfile profile, ShopProduct product) {
        Showcase showcase = showcase();
        if (product.pool() == ProductPool.RARE) {
            return showcase.rare().contains(product);
        }
        if (product.kind() == ProductKind.EXPERIENCE) {
            return product.equals(showcase.experience());
        }
        int index = showcase.rotating().indexOf(product);
        return index >= 0 && index < unlockedSlots(profile);
    }

    public PurchaseResult buy(Player player, BuyerProfile profile, String productId) {
        if (!wipe.shopOpen()) {
            return new PurchaseResult(Status.CLOSED, null, 0);
        }
        Optional<ShopProduct> found = find(productId);
        if (found.isEmpty()) {
            return new PurchaseResult(Status.UNKNOWN, null, 0);
        }
        ShopProduct product = found.get();
        if (!available(profile, product)) {
            return new PurchaseResult(Status.NOT_AVAILABLE, product, 0);
        }
        // проверка, списание и учет покупки идут одним блоком под замком профиля
        long price;
        synchronized (profile) {
            price = price(profile, product);
            if (!profile.takePoints(price)) {
                return new PurchaseResult(Status.NOT_ENOUGH_POINTS, product, price);
            }
            profiles.recordPurchase(profile, product.id(), windowKey(product));
        }
        if (product.kind() == ProductKind.BOOSTER) {
            boosters.activate(profile, product.boosterPercent(), product.boosterMinutes());
        }
        delivery.deliver(player, product);
        return new PurchaseResult(Status.OK, product, price);
    }
}
