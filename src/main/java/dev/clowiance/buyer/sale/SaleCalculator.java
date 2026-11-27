package dev.clowiance.buyer.sale;

import dev.clowiance.buyer.configuration.Settings;
import dev.clowiance.buyer.configuration.data.SaleSettings;
import dev.clowiance.buyer.invest.InvestManager;
import dev.clowiance.buyer.model.catalog.ItemCatalog;
import dev.clowiance.buyer.model.catalog.SellableItem;
import dev.clowiance.buyer.model.level.LevelCatalog;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.model.profile.PressureEntry;
import dev.clowiance.buyer.model.sale.SaleLine;
import dev.clowiance.buyer.model.sale.SaleQuote;
import dev.clowiance.buyer.util.Live;
import dev.clowiance.buyer.util.Numbers;

import lombok.RequiredArgsConstructor;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// чистый расчет цены без побочных эффектов, один и тот же код для предпросмотра и продажи
@RequiredArgsConstructor
public final class SaleCalculator {

    private final Live<Settings> settings;
    private final Live<ItemCatalog> catalog;
    private final Live<LevelCatalog> levels;
    private final InvestManager invest;

    public SaleQuote quote(BuyerProfile profile, Map<Material, Integer> items, long now) {
        synchronized (profile) {
            return quoteLocked(profile, items, now);
        }
    }

    // вызывать только под synchronized(profile)
    SaleQuote quoteLocked(BuyerProfile profile, Map<Material, Integer> items, long now) {
        SaleSettings sale = settings.get().sale();
        double multiplier = totalMultiplier(profile, now);
        List<SaleLine> lines = new ArrayList<>();
        double coins = 0;
        long points = 0;
        int count = 0;

        for (SellableItem item : catalog.get().all()) {
            Integer amount = items.get(item.material());
            if (amount == null || amount <= 0) {
                continue;
            }
            double pressure = currentPressure(profile, item.material(), now, sale);
            double unit = item.basePrice() * invest.priceBoost(item.material()) * multiplier;
            double sum = PressureMath.integrate(pressure, amount, sale.pressurePerItem(),
                    sale.saturation(), sale.minCoefficient());
            double lineCoins = Numbers.round1(unit * sum);
            long linePoints = pointsFor(item, lineCoins, sale);
            lines.add(new SaleLine(item.material(), item.category().id(), amount, lineCoins, linePoints,
                    sum / amount, pressure + sale.pressurePerItem() * amount));
            coins += lineCoins;
            points += linePoints;
            count += amount;
        }
        return new SaleQuote(lines, Numbers.round1(coins), points, count);
    }

    // очки растут медленнее монеток: points = coins * base^(exponent - 1), то есть примерно base^exponent за штуку
    private long pointsFor(SellableItem item, double coins, SaleSettings sale) {
        return Math.round(coins * Math.pow(item.basePrice(), sale.pointsExponent() - 1.0));
    }

    public double totalMultiplier(BuyerProfile profile, long now) {
        synchronized (profile) {
            return profile.getMultiplier()
                    * (1.0 + profile.activeBoosterPercent(now) / 100.0)
                    * (1.0 + levels.get().bonusPercent(profile.getLevel()) / 100.0);
        }
    }

    public double coefficient(BuyerProfile profile, Material material, long now) {
        SaleSettings sale = settings.get().sale();
        synchronized (profile) {
            return PressureMath.coefficient(currentPressure(profile, material, now, sale),
                    sale.saturation(), sale.minCoefficient());
        }
    }

    // влияние спроса на цену в процентах, 0 при полной цене и отрицательное при насыщении
    public int demandPercent(BuyerProfile profile, Material material, long now) {
        return (int) Math.round((coefficient(profile, material, now) - 1.0) * 100.0);
    }

    // цена одной штуки для отображения в меню
    public double unitPrice(BuyerProfile profile, SellableItem item, long now) {
        return item.basePrice() * invest.priceBoost(item.material())
                * totalMultiplier(profile, now) * coefficient(profile, item.material(), now);
    }

    public long unitPoints(BuyerProfile profile, SellableItem item, long now) {
        return pointsFor(item, unitPrice(profile, item, now), settings.get().sale());
    }

    private double currentPressure(BuyerProfile profile, Material material, long now, SaleSettings sale) {
        PressureEntry entry = profile.getPressure().get(material);
        return entry == null ? 0 : PressureMath.decay(entry.getValue(), entry.getUpdatedAt(), now, sale.halfLifeHours());
    }
}
