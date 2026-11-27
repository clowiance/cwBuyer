package dev.clowiance.buyer;

import dev.clowiance.buyer.autosell.AutoSellManager;
import dev.clowiance.buyer.autosell.AutoSellTicker;
import dev.clowiance.buyer.autosell.PriceTooltip;
import dev.clowiance.buyer.configuration.Messages;
import dev.clowiance.buyer.configuration.PluginFiles;
import dev.clowiance.buyer.configuration.Settings;
import dev.clowiance.buyer.configuration.loader.CatalogLoader;
import dev.clowiance.buyer.configuration.loader.LevelLoader;
import dev.clowiance.buyer.configuration.loader.ProductLoader;
import dev.clowiance.buyer.database.Database;
import dev.clowiance.buyer.database.Migrator;
import dev.clowiance.buyer.database.table.InvestTable;
import dev.clowiance.buyer.database.table.MetaTable;
import dev.clowiance.buyer.database.table.ProfileTable;
import dev.clowiance.buyer.database.table.StatsTable;
import dev.clowiance.buyer.economy.Economy;
import dev.clowiance.buyer.economy.EconomyFactory;
import dev.clowiance.buyer.invest.InvestManager;
import dev.clowiance.buyer.menu.MenuManager;
import dev.clowiance.buyer.level.LevelManager;
import dev.clowiance.buyer.model.catalog.ItemCatalog;
import dev.clowiance.buyer.model.level.LevelCatalog;
import dev.clowiance.buyer.model.shop.ShopProduct;
import dev.clowiance.buyer.profile.ProfileManager;
import dev.clowiance.buyer.sale.SaleCalculator;
import dev.clowiance.buyer.sale.SaleManager;
import dev.clowiance.buyer.sale.SaleReporter;
import dev.clowiance.buyer.shop.BoosterManager;
import dev.clowiance.buyer.shop.ProductDelivery;
import dev.clowiance.buyer.shop.ShopManager;
import dev.clowiance.buyer.stats.SalesStats;
import dev.clowiance.buyer.task.Runner;
import dev.clowiance.buyer.task.RunnerProvider;
import dev.clowiance.buyer.util.Keys;
import dev.clowiance.buyer.util.Live;
import dev.clowiance.buyer.wipe.WipeManager;

import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

// композиционный корень: все сервисы создаются здесь и передаются явно, без статических синглтонов
@Getter
public final class BuyerContext {

    private static final long MAINTENANCE_PERIOD_TICKS = 20L * 60;

    private final Main plugin;
    private final Logger log;
    private final Runner runner;
    private final Keys keys;

    private final Live<Settings> settings;
    private final Messages messages;
    private final Live<ItemCatalog> catalog;
    private final Live<List<ShopProduct>> products;
    private final Live<LevelCatalog> levels;
    private final Live<Economy> economy = new Live<>(null);

    private final Database database;
    private final ProfileManager profiles;
    private final SalesStats stats;
    private final InvestManager invest;
    private final SaleCalculator calculator;
    private final SaleManager sales;
    private final SaleReporter reporter;
    private final WipeManager wipe;
    private final ProductDelivery delivery;
    private final ShopManager shop;
    private final LevelManager levelManager;
    private final AutoSellManager autoSell;
    private final PriceTooltip tooltip;
    private final AutoSellTicker ticker;
    private final MenuManager menus;

    public BuyerContext(Main plugin) throws SQLException, IOException {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.runner = RunnerProvider.create(plugin);
        this.keys = new Keys(plugin);

        this.settings = new Live<>(Settings.from(plugin.getConfig()));
        this.messages = new Messages(plugin);
        this.catalog = new Live<>(CatalogLoader.load(PluginFiles.load(plugin, "items.yml"), log));
        this.products = new Live<>(ProductLoader.load(PluginFiles.load(plugin, "shop.yml"), log));
        this.levels = new Live<>(LevelLoader.load(PluginFiles.load(plugin, "levels.yml"), log));

        this.database = new Database(settings.get().database(), plugin.getDataFolder(), log);
        try {
            new Migrator(database, log).migrate();
        } catch (SQLException | IOException | RuntimeException e) {
            database.close();
            throw e;
        }

        ProfileTable profileTable = new ProfileTable(database);
        StatsTable statsTable = new StatsTable(database);
        MetaTable metaTable = new MetaTable(database);

        this.profiles = new ProfileManager(database, profileTable, settings, log);
        this.economy.set(EconomyFactory.create(settings.get().economy().provider(), profiles, log));
        this.stats = new SalesStats(database, statsTable);
        this.invest = new InvestManager(database, new InvestTable(database), settings, catalog, economy);
        this.calculator = new SaleCalculator(settings, catalog, levels, invest);
        this.sales = new SaleManager(settings, economy, calculator, stats, profiles);
        this.reporter = new SaleReporter(messages, settings, profiles);
        this.wipe = new WipeManager(database, metaTable, profileTable, profiles, stats, invest, settings, log);
        this.delivery = new ProductDelivery(runner, keys, log);
        this.shop = new ShopManager(database, metaTable, settings, products, economy, profiles, wipe, delivery,
                new BoosterManager());
        this.levelManager = new LevelManager(levels, economy);
        this.autoSell = new AutoSellManager(catalog, sales, reporter);
        this.tooltip = new PriceTooltip(catalog, settings, calculator, messages);
        this.ticker = new AutoSellTicker(runner, settings, profiles, autoSell, tooltip, reporter);
        this.menus = new MenuManager(runner, log);
    }

    public void start() throws SQLException {
        wipe.init();
        stats.load(System.currentTimeMillis());
        invest.load();
        shop.load();

        // автосохранение профилей и статистики
        runner.runAsyncTimer(() -> {
            profiles.saveDirty();
            stats.flushAsync(System.currentTimeMillis());
        }, MAINTENANCE_PERIOD_TICKS, MAINTENANCE_PERIOD_TICKS);

        // игроки, уже находящиеся на сервере при перезагрузке плагина
        for (Player player : Bukkit.getOnlinePlayers()) {
            runner.runAsync(() -> attach(player));
        }
        log.info("Экономика: " + economy.get().name() + ", товаров в каталоге: " + catalog.get().size()
                + ", в магазине: " + products.get().size());
    }

    // загрузка профиля в фоне и запуск таймера игрока в его потоке
    private void attach(Player player) {
        try {
            profiles.load(player.getUniqueId(), player.getName());
            runner.runEntity(player, () -> ticker.start(player));
        } catch (SQLException e) {
            log.log(Level.SEVERE, "Не удалось загрузить профиль " + player.getName(), e);
        }
    }

    public void reload() {
        plugin.reloadConfig();
        settings.set(Settings.from(plugin.getConfig()));
        messages.reload();
        catalog.set(CatalogLoader.load(PluginFiles.load(plugin, "items.yml"), log));
        products.set(ProductLoader.load(PluginFiles.load(plugin, "shop.yml"), log));
        levels.set(LevelLoader.load(PluginFiles.load(plugin, "levels.yml"), log));
        economy.set(EconomyFactory.create(settings.get().economy().provider(), profiles, log));
    }

    public void shutdown() {
        ticker.stopAll();
        // закрытие меню возвращает игрокам предметы из окна продажи
        menus.closeAll();
        runner.cancelAll();
        profiles.saveAllBlocking();
        stats.flushBlocking(System.currentTimeMillis());
        database.close();
    }
}
