package dev.clowiance.buyer.configuration;

import dev.clowiance.buyer.configuration.data.AutoSellSettings;
import dev.clowiance.buyer.configuration.data.CurrencySettings;
import dev.clowiance.buyer.configuration.data.DatabaseSettings;
import dev.clowiance.buyer.database.DatabaseType;
import dev.clowiance.buyer.configuration.data.EconomySettings;
import dev.clowiance.buyer.configuration.data.HelpSettings;
import dev.clowiance.buyer.configuration.data.InvestSettings;
import dev.clowiance.buyer.configuration.data.SaleSettings;
import dev.clowiance.buyer.configuration.data.ShopSettings;
import dev.clowiance.buyer.configuration.data.WipeSettings;

import org.bukkit.configuration.ConfigurationSection;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;

public record Settings(
        DatabaseSettings database,
        WipeSettings wipe,
        EconomySettings economy,
        CurrencySettings currency,
        SaleSettings sale,
        ShopSettings shop,
        InvestSettings invest,
        AutoSellSettings autoSell,
        HelpSettings help
) {

    public static Settings from(ConfigurationSection root) {
        ConfigurationSection db = section(root, "database");
        ConfigurationSection wipe = section(root, "wipe");
        ConfigurationSection sale = section(root, "sale");
        ConfigurationSection pressure = section(sale, "pressure");
        ConfigurationSection multiplier = section(sale, "multiplier");
        ConfigurationSection shop = section(root, "shop");
        ConfigurationSection invest = section(root, "invest");
        ConfigurationSection auto = section(root, "auto-sell");

        return new Settings(
                new DatabaseSettings(
                        DatabaseType.parse(db.getString("type", "postgresql")),
                        section(db, "h2").getString("file", "data/cwbuyer"),
                        db.getString("host", "127.0.0.1"),
                        db.getInt("port", 5432),
                        db.getString("name", "cwbuyer"),
                        db.getString("user", "cwbuyer"),
                        db.getString("password", ""),
                        Math.max(2, db.getInt("pool-size", 8)),
                        db.getBoolean("ssl", false)),
                new WipeSettings(
                        wipe.getString("start", ""),
                        Math.max(0, wipe.getInt("shop-delay-hours", 24)),
                        zone(wipe.getString("timezone", "Europe/Moscow"))),
                new EconomySettings(section(root, "economy").getString("provider", "auto").toLowerCase()),
                new CurrencySettings(
                        section(root, "currency").getString("coin", "¤"),
                        section(root, "currency").getString("point", "✦")),
                new SaleSettings(
                        Math.max(0.1, Math.min(1.0, sale.getDouble("points-exponent", 0.73))),
                        Math.max(0.01, multiplier.getDouble("base", 1.0)),
                        Math.max(1.0, multiplier.getDouble("max", 3.0)),
                        Math.max(1, multiplier.getLong("points-per-step", 5000)),
                        multiplier.getDouble("step", 0.01),
                        multiplier.getDouble("stinger-step", 0.02),
                        multiplier.getString("stinger-permission", "cwbuyer.stinger"),
                        Math.max(1, pressure.getDouble("saturation-items", 4096)),
                        Math.max(0.0001, pressure.getDouble("per-item", 1.0)),
                        Math.max(0.01, pressure.getDouble("half-life-hours", 6)),
                        clamp(pressure.getDouble("min-coefficient", 0.25), 0.01, 1.0)),
                new ShopSettings(
                        Math.max(1, shop.getInt("reprices-per-day", 3)),
                        clamp(shop.getDouble("price-variance", 0.15), 0.0, 0.9),
                        Math.max(1, shop.getInt("price-rounding", 100)),
                        Math.max(0, shop.getDouble("purchase-price-growth", 0.10)),
                        Math.max(0, shop.getLong("refresh-cost", 16_000_000L)),
                        Math.max(1.0, shop.getDouble("refresh-cost-growth", 1.5)),
                        unlockLevels(shop.getIntegerList("rotating-unlock-levels"))),
                new InvestSettings(
                        Math.max(1, invest.getInt("max-level", 100)),
                        Math.max(1, invest.getInt("points-per-level", 250)),
                        Math.max(1, invest.getDouble("start-price", 10_000)),
                        Math.max(0, invest.getDouble("price-growth-per-level", 0.02)),
                        Math.max(0, invest.getDouble("boost-per-level", 0.05)),
                        invest.getBoolean("reveal-resource", true)),
                new AutoSellSettings(
                        Math.max(1, auto.getInt("tick-interval", 10)),
                        Math.max(1, auto.getInt("sell-interval-ticks", 40)),
                        Math.max(1, auto.getInt("tooltip-interval-ticks", 10))),
                new HelpSettings(section(root, "help").getString("wiki", ""))
        );
    }

    // три сменных слота открыты сразу, остальные по уровням из конфига
    private static List<Integer> unlockLevels(List<Integer> configured) {
        return configured.isEmpty() ? List.of(0, 0, 0, 5, 10) : List.copyOf(configured);
    }

    private static ConfigurationSection section(ConfigurationSection parent, String key) {
        ConfigurationSection section = parent.getConfigurationSection(key);
        return section != null ? section : parent.createSection(key);
    }

    private static ZoneId zone(String id) {
        try {
            return ZoneId.of(id);
        } catch (DateTimeException e) {
            return ZoneId.systemDefault();
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
