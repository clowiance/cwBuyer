package dev.clowiance.buyer.sale;

import dev.clowiance.buyer.configuration.Settings;
import dev.clowiance.buyer.configuration.data.SaleSettings;
import dev.clowiance.buyer.economy.Economy;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.model.profile.PressureEntry;
import dev.clowiance.buyer.model.sale.SaleLine;
import dev.clowiance.buyer.model.sale.SaleQuote;
import dev.clowiance.buyer.model.sale.SaleResult;
import dev.clowiance.buyer.profile.ProfileManager;
import dev.clowiance.buyer.stats.SalesStats;
import dev.clowiance.buyer.util.Live;

import lombok.RequiredArgsConstructor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RequiredArgsConstructor
public final class SaleManager {

    private final Live<Settings> settings;
    private final Live<Economy> economy;
    private final SaleCalculator calculator;
    private final SalesStats stats;
    private final ProfileManager profiles;

    // предметы к моменту вызова уже изъяты у игрока, при неудаче вызывающий возвращает их обратно
    public Optional<SaleResult> sell(Player player, BuyerProfile profile, Map<Material, Integer> items) {
        long now = System.currentTimeMillis();
        SaleSettings sale = settings.get().sale();
        synchronized (profile) {
            SaleQuote quote = calculator.quoteLocked(profile, items, now);
            if (quote.isEmpty()) {
                return Optional.empty();
            }
            // деньги выдаем первыми, чтобы сбой экономики не менял состояние профиля
            if (quote.coins() > 0 && !economy.get().deposit(player, quote.coins())) {
                return Optional.empty();
            }
            double before = profile.getMultiplier();
            for (SaleLine line : quote.lines()) {
                profile.getPressure().put(line.material(), new PressureEntry(line.pressureAfter(), now));
                stats.record(line.material(), line.amount(), line.coins(), now);
            }
            Map<String, Long> byCategory = new HashMap<>();
            for (SaleLine line : quote.lines()) {
                byCategory.merge(line.category(), line.points(), Long::sum);
            }
            profile.earnPoints(quote.points(), byCategory);
            profile.addCoinsEarned(quote.coins());
            double step = player.hasPermission(sale.stingerPermission()) ? sale.stingerStep() : sale.step();
            profile.accumulateProgress(quote.points(), sale.pointsPerStep(), step, sale.maxMultiplier());
            return Optional.of(new SaleResult(quote, before, profile.getMultiplier()));
        }
    }
}
