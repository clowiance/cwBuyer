package dev.clowiance.buyer.model.profile;

import lombok.Getter;
import org.bukkit.Material;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// все изменения под synchronized(profile), чтобы продажа была атомарной
@Getter
public final class BuyerProfile {

    private final UUID uuid;
    private String name;

    // очки для трат в магазине и отдельный счетчик заработанных за вайп, который покупки не уменьшают
    private long points;
    private long pointsEarned;
    private long pointsProgress;
    private double multiplier;
    private double coinsEarned;
    private double balance;
    private int level;

    private int boosterPercent;
    private long boosterUntil;

    private AutoSellMode autoMode = AutoSellMode.OFF;
    private boolean fastSell;
    private IgnoreMode ignoreMode = IgnoreMode.NONE;
    private TooltipMode tooltipMode = TooltipMode.EVERYWHERE;
    private MessageMode messageMode = MessageMode.SOUND;
    private final Set<Material> autoFilter = EnumSet.noneOf(Material.class);

    private final Map<Material, PressureEntry> pressure = new EnumMap<>(Material.class);
    private final Map<String, Long> categoryPoints = new HashMap<>();
    private final Map<String, PurchaseWindow> purchases = new HashMap<>();

    private boolean dirty;

    public BuyerProfile(UUID uuid, String name, double baseMultiplier) {
        this.uuid = uuid;
        this.name = name;
        this.multiplier = baseMultiplier;
    }

    public synchronized void setName(String name) {
        if (!name.equals(this.name)) {
            this.name = name;
            dirty = true;
        }
    }

    // простое изменение баланса без учета заработанных, используется тестами и внутренними начислениями
    public synchronized void addPoints(long amount) {
        points += amount;
        dirty = true;
    }

    // выдача очков админом: они видны в меню и как баланс, и как заработанные за вайп, иначе команда бессмысленна
    public synchronized void grantPoints(long amount) {
        points += amount;
        pointsEarned += amount;
        dirty = true;
    }

    // очки за продажу идут и в баланс, и в заработанные за вайп, и в счетчик категории
    public synchronized void earnPoints(long amount, Map<String, Long> byCategory) {
        points += amount;
        pointsEarned += amount;
        byCategory.forEach((category, value) -> categoryPoints.merge(category, value, Long::sum));
        dirty = true;
    }

    // false если очков не хватает
    public synchronized boolean takePoints(long amount) {
        if (points < amount) {
            return false;
        }
        points -= amount;
        dirty = true;
        return true;
    }

    public synchronized void setPoints(long value) {
        points = Math.max(0, value);
        dirty = true;
    }

    // установка баланса админом: прибавка засчитывается как заработанная, уменьшение заработанные не трогает
    public synchronized void setPointsAsAdmin(long value) {
        long target = Math.max(0, value);
        if (target > points) {
            pointsEarned += target - points;
        }
        points = target;
        dirty = true;
    }

    public synchronized long categoryPoints(String category) {
        return categoryPoints.getOrDefault(category, 0L);
    }

    // прирост множителя за каждые N заработанных очков
    public synchronized void accumulateProgress(long earned, long perStep, double stepValue, double max) {
        pointsProgress += earned;
        long steps = pointsProgress / perStep;
        pointsProgress %= perStep;
        if (steps > 0) {
            multiplier = Math.min(max, multiplier + steps * stepValue);
        }
        dirty = true;
    }

    public synchronized void setMultiplier(double value) {
        multiplier = value;
        dirty = true;
    }

    public synchronized void setLevel(int value) {
        level = Math.max(0, value);
        dirty = true;
    }

    public synchronized void addCoinsEarned(double coins) {
        coinsEarned += coins;
        dirty = true;
    }

    public synchronized void addBalance(double delta) {
        balance += delta;
        dirty = true;
    }

    public synchronized boolean takeBalance(double amount) {
        if (balance < amount) {
            return false;
        }
        balance -= amount;
        dirty = true;
        return true;
    }

    public synchronized void setBooster(int percent, long until) {
        boosterPercent = percent;
        boosterUntil = until;
        dirty = true;
    }

    public synchronized int activeBoosterPercent(long now) {
        return now < boosterUntil ? boosterPercent : 0;
    }

    public synchronized void setAutoMode(AutoSellMode mode) {
        autoMode = mode;
        dirty = true;
    }

    public synchronized void setFastSell(boolean value) {
        fastSell = value;
        dirty = true;
    }

    public synchronized void setIgnoreMode(IgnoreMode mode) {
        ignoreMode = mode;
        dirty = true;
    }

    public synchronized void setTooltipMode(TooltipMode mode) {
        tooltipMode = mode;
        dirty = true;
    }

    public synchronized void setMessageMode(MessageMode mode) {
        messageMode = mode;
        dirty = true;
    }

    public synchronized boolean toggleFilter(Material material) {
        boolean added = autoFilter.add(material);
        if (!added) {
            autoFilter.remove(material);
        }
        dirty = true;
        return added;
    }

    public synchronized void addToFilter(Iterable<Material> materials) {
        for (Material material : materials) {
            autoFilter.add(material);
        }
        dirty = true;
    }

    public synchronized void removeFromFilter(Iterable<Material> materials) {
        for (Material material : materials) {
            autoFilter.remove(material);
        }
        dirty = true;
    }

    public synchronized void clearFilter() {
        autoFilter.clear();
        dirty = true;
    }

    public synchronized boolean filtered(Material material) {
        return autoFilter.contains(material);
    }

    // сколько раз товар куплен в окне цен с этим ключом
    public synchronized int purchaseCount(String productId, long windowKey) {
        PurchaseWindow window = purchases.get(productId);
        return window == null || window.getKey() != windowKey ? 0 : window.getCount();
    }

    // возвращает новое значение счетчика
    public synchronized int recordPurchase(String productId, long windowKey) {
        PurchaseWindow window = purchases.get(productId);
        if (window == null || window.getKey() != windowKey) {
            window = new PurchaseWindow(windowKey, 0);
            purchases.put(productId, window);
        }
        window.setCount(window.getCount() + 1);
        return window.getCount();
    }

    public synchronized boolean isDirty() {
        return dirty;
    }

    public synchronized void markDirty() {
        dirty = true;
    }

    // состояние из базы после загрузки
    public synchronized void restore(ProfileSnapshot s) {
        this.points = s.points();
        this.pointsEarned = s.pointsEarned();
        this.pointsProgress = s.pointsProgress();
        this.multiplier = s.multiplier();
        this.coinsEarned = s.coinsEarned();
        this.balance = s.balance();
        this.level = s.level();
        this.boosterPercent = s.boosterPercent();
        this.boosterUntil = s.boosterUntil();
        this.autoMode = s.autoMode();
        this.fastSell = s.fastSell();
        this.ignoreMode = s.ignoreMode();
        this.tooltipMode = s.tooltipMode();
        this.messageMode = s.messageMode();
        this.autoFilter.clear();
        this.autoFilter.addAll(s.filter());
        this.pressure.clear();
        this.pressure.putAll(s.pressure());
        this.categoryPoints.clear();
        this.categoryPoints.putAll(s.categoryPoints());
        this.dirty = false;
    }

    public synchronized void loadPurchases(Map<String, PurchaseWindow> loaded) {
        purchases.clear();
        purchases.putAll(loaded);
    }

    // сброс прогресса при вайпе, настройки игрока остаются
    public synchronized void resetProgress(double baseMultiplier) {
        points = 0;
        pointsEarned = 0;
        pointsProgress = 0;
        multiplier = baseMultiplier;
        coinsEarned = 0;
        level = 0;
        boosterPercent = 0;
        boosterUntil = 0;
        pressure.clear();
        categoryPoints.clear();
        purchases.clear();
        dirty = true;
    }

    // снимок для записи в бд без удержания блокировки на время io
    public synchronized ProfileSnapshot snapshot() {
        dirty = false;
        Map<Material, PressureEntry> pressureCopy = new EnumMap<>(Material.class);
        pressure.forEach((m, e) -> pressureCopy.put(m, new PressureEntry(e.getValue(), e.getUpdatedAt())));
        return new ProfileSnapshot(uuid, name, points, pointsEarned, pointsProgress, multiplier, coinsEarned, balance,
                level, boosterPercent, boosterUntil,
                // режим «до выхода» после перезахода всегда выключен
                autoMode == AutoSellMode.SESSION ? AutoSellMode.OFF : autoMode,
                fastSell, ignoreMode, tooltipMode, messageMode, EnumSet.copyOf(autoFilter),
                pressureCopy, new HashMap<>(categoryPoints));
    }

    public record ProfileSnapshot(UUID uuid, String name, long points, long pointsEarned, long pointsProgress,
                                  double multiplier, double coinsEarned, double balance, int level,
                                  int boosterPercent, long boosterUntil, AutoSellMode autoMode, boolean fastSell,
                                  IgnoreMode ignoreMode, TooltipMode tooltipMode, MessageMode messageMode,
                                  Set<Material> filter, Map<Material, PressureEntry> pressure,
                                  Map<String, Long> categoryPoints) {
    }
}
