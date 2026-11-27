package dev.clowiance.buyer;

import dev.clowiance.buyer.command.tab.Suggest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SuggestTest {

    @Test
    void prefixIgnoresCaseAndKeepsOrder() {
        assertEquals(List.of("shop", "settings"), Suggest.prefix(List.of("shop", "items", "settings"), "S"));
    }

    @Test
    void emptyInputReturnsEverythingWithoutDuplicates() {
        assertEquals(List.of("a", "b"), Suggest.prefix(List.of("a", "b", "a"), ""));
    }

    @Test
    void numbersAreFilteredByTypedDigits() {
        assertEquals(List.of("100", "1000"), Suggest.numbers("10", "100", "1000", "50"));
        assertEquals(List.of(), Suggest.numbers("7", "100", "1000"));
    }
}
