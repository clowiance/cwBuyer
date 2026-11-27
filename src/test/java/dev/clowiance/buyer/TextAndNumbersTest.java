package dev.clowiance.buyer;

import dev.clowiance.buyer.configuration.loader.CatalogLoader;
import dev.clowiance.buyer.util.Numbers;
import dev.clowiance.buyer.util.Text;
import dev.clowiance.buyer.util.TimeFormat;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TextAndNumbersTest {

    @Test
    void hexColorsAreExpanded() {
        assertEquals("§x§f§f§8§0§0§0text", Text.color("&#ff8000text"));
    }

    @Test
    void placeholdersAreReplaced() {
        assertEquals("a 5 b x", Text.replace("a {n} b {m}", "n", 5, "m", "x"));
    }

    @Test
    void numbersAreGroupedAndCompacted() {
        assertEquals("10.000", Numbers.format(10_000));
        assertEquals("794,5", Numbers.format(794.5));
        assertEquals("101 M", Numbers.compact(101_000_000));
        assertEquals("1,5 B", Numbers.compact(1_500_000_000));
    }

    @Test
    void durationIsHumanReadable() {
        assertEquals("1ч 5м", TimeFormat.format(Duration.ofMinutes(65)));
        assertEquals("30с", TimeFormat.format(Duration.ofSeconds(30)));
        assertEquals("2д 3ч", TimeFormat.format(Duration.ofHours(51)));
    }

    @Test
    void difficultyFollowsPriceThresholds() {
        List<Double> thresholds = List.of(20.0, 60.0, 450.0, 1500.0);
        assertEquals(1, CatalogLoader.difficultyFor(1, thresholds));
        assertEquals(3, CatalogLoader.difficultyFor(426, thresholds));
        assertEquals(4, CatalogLoader.difficultyFor(830, thresholds));
        assertEquals(5, CatalogLoader.difficultyFor(5151, thresholds));
    }
}
