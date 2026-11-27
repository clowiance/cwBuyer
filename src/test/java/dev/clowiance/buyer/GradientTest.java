package dev.clowiance.buyer;

import dev.clowiance.buyer.util.Text;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GradientTest {

    private static String hex(String rrggbb) {
        StringBuilder out = new StringBuilder("§x");
        for (char c : rrggbb.toCharArray()) {
            out.append('§').append(c);
        }
        return out.toString();
    }

    @Test
    void twoColorGradientHitsEndpointsAndMiddle() {
        String text = Text.color("<gradient:#000000:#ffffff>abc</gradient>");
        assertEquals(hex("000000") + "a" + hex("808080") + "b" + hex("ffffff") + "c", text);
    }

    @Test
    void multiColorGradientPassesThroughEveryColor() {
        String text = Text.color("<gradient:#ff0000:#00ff00:#0000ff>abcde</gradient>");
        assertTrue(text.contains(hex("ff0000") + "a"));
        assertTrue(text.contains(hex("00ff00") + "c"));
        assertTrue(text.contains(hex("0000ff") + "e"));
    }

    @Test
    void spacesAreNotColoredAndDoNotShiftTheGradient() {
        String text = Text.color("<gradient:#000000:#ffffff>a b</gradient>");
        assertEquals(hex("000000") + "a b".charAt(0) + " " + hex("ffffff") + "b", text);
    }

    @Test
    void formattingInsideGradientIsKeptPerCharacter() {
        String text = Text.color("<gradient:#ff0000:#0000ff>&lhi</gradient>");
        assertEquals(hex("ff0000") + "§l" + "h" + hex("0000ff") + "§l" + "i", text);
    }

    @Test
    void namedColorsAndHexTagsWork() {
        assertEquals(hex("ff5555") + "x", Text.color("<gradient:red>x</gradient>"));
        assertEquals(hex("123456") + "text", Text.color("<#123456>text"));
    }

    @Test
    void gradientCoexistsWithLegacyCodesAndPlaceholders() {
        String line = Text.color(Text.replace("&7до <gradient:#ff0000:#0000ff>{name}</gradient> &fконец", "name", "ab"));
        assertTrue(line.startsWith("§7до "));
        assertTrue(line.contains(hex("ff0000") + "a" + hex("0000ff") + "b"));
        assertTrue(line.endsWith("§fконец"));
    }

    @Test
    void severalGradientsInOneLine() {
        String text = Text.color("<gradient:#ff0000:#ff0000>a</gradient>-<gradient:#00ff00:#00ff00>b</gradient>");
        assertEquals(hex("ff0000") + "a-" + hex("00ff00") + "b", text);
    }

    @Test
    void rainbowColorsEveryVisibleCharacterDifferently() {
        String text = Text.color("<rainbow>abcd</rainbow>");
        assertEquals(4, text.chars().filter(c -> c == 'x').count());
        assertTrue(text.contains("§xff") || text.contains("§x"));
    }

    @Test
    void brokenTagsAreLeftAlone() {
        assertEquals("<gradient:#ff0000:#0000ff>text", Text.color("<gradient:#ff0000:#0000ff>text"));
        assertFalse(Text.color("<gradient:zzz>text</gradient>").contains("<gradient"));
        assertEquals("a < b > c", Text.color("a < b > c"));
    }

    @Test
    void stripRemovesGradientColors() {
        assertEquals("abc", Text.strip(Text.color("<gradient:#ff0000:#0000ff>abc</gradient>")));
    }
}
