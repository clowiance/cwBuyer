package dev.clowiance.buyer;

import dev.clowiance.buyer.model.shop.ProductKind;
import dev.clowiance.buyer.model.shop.ProductPool;
import dev.clowiance.buyer.model.shop.ShopProduct;
import dev.clowiance.buyer.shop.ShopRotation;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopRotationTest {

    private static final ZoneId ZONE = ZoneId.of("UTC");

    private final ShopRotation rotation = new ShopRotation(42L, ZONE, 3, 0.15, 100);

    private static ShopProduct product(String id, ProductPool pool, long price) {
        return new ShopProduct(id, pool, ProductKind.COMMAND, Material.STONE, id, List.of(), price,
                0, 0, 0, null, List.of());
    }

    @Test
    void pricesResetThreeTimesPerDay() {
        Instant midnight = LocalDate.of(2026, 11, 27).atStartOfDay(ZONE).toInstant();
        long first = rotation.priceEpoch(midnight);
        assertEquals(first, rotation.priceEpoch(midnight.plus(Duration.ofHours(7))));
        assertEquals(first + 1, rotation.priceEpoch(midnight.plus(Duration.ofHours(9))));
        assertEquals(first + 2, rotation.priceEpoch(midnight.plus(Duration.ofHours(17))));
        assertEquals(first + 3, rotation.priceEpoch(midnight.plus(Duration.ofHours(25))));
    }

    @Test
    void nextRepriceFallsOnPeriodBoundary() {
        Instant midnight = LocalDate.of(2026, 11, 27).atStartOfDay(ZONE).toInstant();
        assertEquals(midnight.plus(Duration.ofHours(8)), rotation.nextReprice(midnight.plus(Duration.ofHours(1))));
        assertEquals(midnight.plus(Duration.ofHours(24)), rotation.nextReprice(midnight.plus(Duration.ofHours(20))));
    }

    @Test
    void dailyPriceStaysWithinVarianceAndIsDeterministic() {
        ShopProduct daily = product("pick", ProductPool.DAILY, 40_000);
        for (long epoch = 0; epoch < 200; epoch++) {
            long price = rotation.price(daily, epoch);
            assertTrue(price >= 34_000 - 100 && price <= 46_000 + 100, "цена вне разброса: " + price);
            assertEquals(price, rotation.price(daily, epoch));
        }
    }

    @Test
    void rarePriceIsFixed() {
        ShopProduct rare = product("boots", ProductPool.RARE, 250_000);
        for (long epoch = 0; epoch < 50; epoch++) {
            assertEquals(250_000, rotation.price(rare, epoch));
        }
    }

    @Test
    void selectionIsDeterministicDistinctAndChangesWithDayAndRefresh() {
        List<ShopProduct> pool = new java.util.ArrayList<>();
        for (int i = 0; i < 16; i++) {
            pool.add(product("p" + i, ProductPool.DAILY, 1000));
        }
        List<ShopProduct> first = rotation.select(pool, 100, 0, 5, "rotating");
        assertEquals(5, new HashSet<>(first).size());
        assertEquals(first, rotation.select(pool, 100, 0, 5, "rotating"));
        // другая выборка по тегу не должна совпадать с первой
        assertNotEquals(first, rotation.select(pool, 100, 0, 5, "experience"));

        boolean nextDay = false;
        boolean refreshed = false;
        for (long epoch = 101; epoch < 130; epoch++) {
            nextDay |= !first.equals(rotation.select(pool, epoch, 0, 5, "rotating"));
            refreshed |= !first.equals(rotation.select(pool, 100, (int) (epoch - 100), 5, "rotating"));
        }
        assertTrue(nextDay, "выборка должна меняться со сменой суток");
        assertTrue(refreshed, "платное обновление должно менять выборку");
    }

    @Test
    void selectionNeverExceedsPoolSize() {
        List<ShopProduct> pool = List.of(product("a", ProductPool.DAILY, 1000));
        assertEquals(1, rotation.select(pool, 1, 0, 5, "rotating").size());
    }

    @Test
    void shuffleHappensOncePerDayAtStableMoment() {
        LocalDate day = LocalDate.of(2026, 11, 27);
        Instant moment = rotation.shuffleMoment(day);
        assertEquals(moment, rotation.shuffleMoment(day));
        long before = rotation.layoutEpoch(moment.minusSeconds(1));
        long after = rotation.layoutEpoch(moment);
        assertEquals(before + 1, after);
        assertNotEquals(rotation.shuffleMoment(day), rotation.shuffleMoment(day.plusDays(1)));
    }
}
