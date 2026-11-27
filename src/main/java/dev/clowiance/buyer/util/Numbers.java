package dev.clowiance.buyer.util;

import lombok.experimental.UtilityClass;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

@UtilityClass
public class Numbers {

    private final DecimalFormatSymbols SYMBOLS = symbols();

    private DecimalFormatSymbols symbols() {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        return symbols;
    }

    // 10000 -> 10.000, 794.5 -> 794,5
    public String format(double value) {
        double abs = Math.abs(value);
        if (abs >= 1_000_000) {
            return compact(value);
        }
        String pattern = abs >= 1000 || value == Math.rint(value) ? "#,##0" : "#,##0.0";
        return new DecimalFormat(pattern, SYMBOLS).format(value);
    }

    // 101_000_000 -> 101 M
    public String compact(double value) {
        double abs = Math.abs(value);
        if (abs >= 1_000_000_000) {
            return trim(value / 1_000_000_000) + " B";
        }
        if (abs >= 1_000_000) {
            return trim(value / 1_000_000) + " M";
        }
        return format(value);
    }

    // 999 -> 999, 1000 -> 1K, 1750000 -> 1.75M, 16000000 -> 16M
    public String shortFormat(double value) {
        double abs = Math.abs(value);
        if (abs >= 1_000_000_000) {
            return trim2(value / 1_000_000_000) + "B";
        }
        if (abs >= 1_000_000) {
            return trim2(value / 1_000_000) + "M";
        }
        if (abs >= 1_000) {
            return trim2(value / 1_000) + "K";
        }
        return trim2(value);
    }

    private String trim2(double value) {
        return new DecimalFormat("0.##", SYMBOLS).format(value).replace(',', '.');
    }

    public double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private String trim(double value) {
        return new DecimalFormat("#,##0.#", SYMBOLS).format(value);
    }
}
