package dev.clowiance.buyer.shop;

import dev.clowiance.buyer.model.shop.ProductPool;
import dev.clowiance.buyer.model.shop.ShopProduct;


import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

// вся ротация считается детерминированно из соли и времени, состояния в бд не нужно
public final class ShopRotation {

    private static final long MIX = 0x9E3779B97F4A7C15L;
    private static final int SECONDS_IN_DAY = 86_400;

    private final long salt;
    private final ZoneId zone;
    private final int repricesPerDay;
    private final double variance;
    private final int rounding;

    public ShopRotation(long salt, ZoneId zone, int repricesPerDay, double variance, int rounding) {
        this.salt = salt;
        this.zone = zone;
        this.repricesPerDay = repricesPerDay;
        this.variance = variance;
        this.rounding = rounding;
    }

    // номер периода цен, меняется repricesPerDay раз в сутки
    public long priceEpoch(Instant now) {
        ZonedDateTime time = now.atZone(zone);
        long day = time.toLocalDate().toEpochDay();
        int slot = (int) ((long) time.toLocalTime().toSecondOfDay() * repricesPerDay / SECONDS_IN_DAY);
        return day * repricesPerDay + slot;
    }

    public Instant nextReprice(Instant now) {
        ZonedDateTime time = now.atZone(zone);
        LocalDate date = time.toLocalDate();
        int slot = (int) ((long) time.toLocalTime().toSecondOfDay() * repricesPerDay / SECONDS_IN_DAY);
        int nextSecond = (int) Math.ceil((slot + 1) * (double) SECONDS_IN_DAY / repricesPerDay);
        return nextSecond >= SECONDS_IN_DAY
                ? date.plusDays(1).atStartOfDay(zone).toInstant()
                : date.atStartOfDay(zone).plusSeconds(nextSecond).toInstant();
    }

    public long price(ShopProduct product, long priceEpoch) {
        if (product.pool() == ProductPool.RARE || variance <= 0) {
            return product.basePrice();
        }
        double roll = new Random(salt ^ (priceEpoch * MIX) ^ product.id().hashCode()).nextDouble();
        double price = product.basePrice() * (1.0 + variance * (2.0 * roll - 1.0));
        long rounded = Math.round(price / rounding) * rounding;
        return Math.max(rounding, rounded);
    }

    // момент дневной перестановки случайный, но постоянный для конкретных суток
    public Instant shuffleMoment(LocalDate date) {
        int second = new Random(salt ^ (date.toEpochDay() * MIX)).nextInt(SECONDS_IN_DAY);
        return date.atStartOfDay(zone).plusSeconds(second).toInstant();
    }

    public long layoutEpoch(Instant now) {
        LocalDate today = now.atZone(zone).toLocalDate();
        return now.isBefore(shuffleMoment(today)) ? today.toEpochDay() - 1 : today.toEpochDay();
    }

    public Instant nextShuffle(Instant now) {
        LocalDate today = now.atZone(zone).toLocalDate();
        Instant moment = shuffleMoment(today);
        return now.isBefore(moment) ? moment : shuffleMoment(today.plusDays(1));
    }

    // случайная выборка count товаров, детерминированная для суток и номера платного обновления
    // тег разводит выборки сменных товаров и опыта, чтобы они не зависели друг от друга
    public List<ShopProduct> select(List<ShopProduct> pool, long layoutEpoch, int refreshCount, int count, String tag) {
        List<ShopProduct> sorted = new ArrayList<>(pool);
        sorted.sort(Comparator.comparing(ShopProduct::id));
        long seed = salt ^ (layoutEpoch * MIX) ^ (refreshCount * 0x2545F4914F6CDD1DL) ^ tag.hashCode();
        Collections.shuffle(sorted, new Random(seed));
        return List.copyOf(sorted.subList(0, Math.min(count, sorted.size())));
    }
}
