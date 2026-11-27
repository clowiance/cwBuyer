package dev.clowiance.buyer;

import dev.clowiance.buyer.model.profile.BuyerProfile;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// включается переменной CWBUYER_IT=true
// по умолчанию нужен postgres с базой cwbuyer на localhost:5432, с CWBUYER_IT_DB=h2 работает на встроенной h2
@EnabledIfEnvironmentVariable(named = "CWBUYER_IT", matches = "true")
class PluginIntegrationTest {

    private static final String URL = "jdbc:postgresql://127.0.0.1:5432/cwbuyer";

    private static final boolean H2 = "h2".equalsIgnoreCase(System.getenv("CWBUYER_IT_DB"));

    private ServerMock server;
    private Main plugin;

    @BeforeEach
    void setUp() throws Exception {
        if (!H2) {
            try (Connection c = DriverManager.getConnection(URL, "cwbuyer", "");
                 Statement st = c.createStatement()) {
                st.execute("DROP SCHEMA public CASCADE");
                st.execute("CREATE SCHEMA public");
            }
        }
        server = MockBukkit.mock();
        if (H2) {
            // конфиг с типом h2 кладется до загрузки плагина, файл базы лежит во временной папке
            // mockbukkit называет папку данных по имени и версии из plugin.yml
            var descriptor = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(
                    getClass().getClassLoader().getResourceAsStream("plugin.yml"), java.nio.charset.StandardCharsets.UTF_8));
            java.io.File folder = new java.io.File(server.getPluginsFolder(),
                    descriptor.getString("name") + "-" + descriptor.getString("version"));
            // файл базы мог остаться от прошлого теста
            try (var paths = java.nio.file.Files.walk(folder.toPath())) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
            } catch (java.nio.file.NoSuchFileException ignored) {
                // папки еще нет
            }
            folder.mkdirs();
            java.nio.file.Files.writeString(new java.io.File(folder, "config.yml").toPath(),
                    "database:\n  type: h2\n  h2:\n    file: data/cwbuyer\n");
        }
        plugin = MockBukkit.load(Main.class);
        if (H2) {
            assertEquals(dev.clowiance.buyer.database.DatabaseType.H2, plugin.getContext().getDatabase().getType());
        }
    }

    private void setMeta(String key, String value) throws Exception {
        plugin.getContext().getDatabase().execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("UPDATE buyer_meta SET value = ? WHERE key = ?")) {
                ps.setString(1, value);
                ps.setString(2, key);
                ps.executeUpdate();
            }
        });
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private PlayerMock join(String name) throws Exception {
        PlayerMock player = server.addPlayer(name);
        // в mockbukkit нет предварительного входа, профиль грузим так же, как это делает слушатель
        plugin.getContext().getProfiles().load(player.getUniqueId(), name);
        return player;
    }

    private void tick() {
        server.getScheduler().performOneTick();
    }

    @Test
    void pluginEnablesAndRegistersCommands() {
        assertTrue(plugin.isEnabled());
        assertNotNull(plugin.getCommand("buyer"));
        assertNotNull(plugin.getCommand("invest"));
        assertNotNull(plugin.getCommand("cwbuyer"));
    }

    @Test
    void sellFlowPaysCoinsAndPointsAndTakesItems() throws Exception {
        PlayerMock player = join("Seller");
        BuyerProfile profile = plugin.getContext().getProfiles().find(player.getUniqueId());
        assertNotNull(profile);

        server.dispatchCommand(player, "b");
        tick();
        Inventory menu = player.getOpenInventory().getTopInventory();
        assertEquals(54, menu.getSize());

        menu.setItem(0, new ItemStack(Material.EMERALD, 1));
        menu.setItem(1, new ItemStack(Material.DIAMOND, 64));
        menu.setItem(2, new ItemStack(Material.DIRT, 5));
        player.simulateInventoryClick(player.getOpenInventory(), 53);
        tick();

        assertTrue(profile.getBalance() > 0, "монетки должны быть начислены");
        assertTrue(profile.getPoints() > 0, "очки должны быть начислены");
        assertEquals(null, menu.getItem(0));
        assertEquals(null, menu.getItem(1));
        // земля не скупается и остается в окне
        assertEquals(Material.DIRT, menu.getItem(2).getType());

        player.closeInventory();
        tick();
        assertTrue(player.getInventory().contains(Material.DIRT, 5), "непроданное вернулось игроку");

        double stats = plugin.getContext().getStats().soldCoinsTotal(Material.EMERALD);
        assertTrue(stats > 0);
    }

    @Test
    void repeatedSellingLowersTheCoefficient() throws Exception {
        PlayerMock player = join("Repeat");
        BuyerProfile profile = plugin.getContext().getProfiles().find(player.getUniqueId());
        var calculator = plugin.getContext().getCalculator();
        long now = System.currentTimeMillis();
        double before = calculator.coefficient(profile, Material.WHEAT, now);

        var sold = plugin.getContext().getSales()
                .sell(player, profile, java.util.Map.of(Material.WHEAT, 2000));
        assertTrue(sold.isPresent());
        double after = calculator.coefficient(profile, Material.WHEAT, now);
        assertTrue(after < before, "коэффициент должен падать после продажи");
    }

    @Test
    void profileSurvivesRoundTripThroughPostgres() throws Exception {
        PlayerMock player = join("Persist");
        var ctx = plugin.getContext();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        profile.addPoints(777);
        profile.toggleFilter(Material.WHEAT);
        profile.setFastSell(true);
        ctx.getSales().sell(player, profile, java.util.Map.of(Material.IRON_INGOT, 100));
        ctx.getProfiles().saveAllBlocking();

        BuyerProfile loaded = new BuyerProfile(player.getUniqueId(), "Persist", 1.0);
        ctx.getProfiles().load(player.getUniqueId(), "Persist");
        loaded = ctx.getProfiles().find(player.getUniqueId());
        assertTrue(loaded.getPoints() >= 777);
        assertTrue(loaded.filtered(Material.WHEAT));
        assertTrue(loaded.isFastSell());
        assertTrue(loaded.getPressure().containsKey(Material.IRON_INGOT));
    }

    @Test
    void shopIsClosedRightAfterWipeAndOpensLater() throws Exception {
        PlayerMock player = join("Shopper");
        var ctx = plugin.getContext();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        profile.addPoints(1_000_000_000L);
        var rare = ctx.getShop().showcase().rare().get(0);

        assertTrue(!ctx.getWipe().shopOpen());
        var closed = ctx.getShop().buy(player, profile, rare.id());
        assertEquals(dev.clowiance.buyer.shop.ShopManager.Status.CLOSED, closed.status());

        // сдвигаем вайп на трое суток назад
        setMeta("wipe_start", Long.toString(Instant.now().minusSeconds(3 * 86_400).toEpochMilli()));
        ctx.getWipe().init();
        assertTrue(ctx.getWipe().shopOpen());

        long first = ctx.getShop().price(profile, rare);
        var bought = ctx.getShop().buy(player, profile, rare.id());
        assertEquals(dev.clowiance.buyer.shop.ShopManager.Status.OK, bought.status());
        assertEquals(first, bought.price());
        // каждая покупка поднимает цену на 10 процентов
        long second = ctx.getShop().price(profile, rare);
        assertEquals(Math.round(first * 1.10), second);
    }

    @Test
    void rotatingSlotsOpenByLevelAndOnlyShowcaseItemsAreBuyable() throws Exception {
        PlayerMock player = join("Slots");
        var ctx = plugin.getContext();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        profile.addPoints(1_000_000_000L);
        setMeta("wipe_start", Long.toString(Instant.now().minusSeconds(3 * 86_400).toEpochMilli()));
        ctx.getWipe().init();

        var showcase = ctx.getShop().showcase();
        assertEquals(5, showcase.rotating().size());
        assertTrue(showcase.experience() != null);
        assertEquals(3, ctx.getShop().unlockedSlots(profile));
        // четвертое предложение закрыто до пятого уровня
        var fourth = showcase.rotating().get(3);
        assertEquals(dev.clowiance.buyer.shop.ShopManager.Status.NOT_AVAILABLE,
                ctx.getShop().buy(player, profile, fourth.id()).status());
        profile.setLevel(5);
        assertEquals(4, ctx.getShop().unlockedSlots(profile));
        assertEquals(dev.clowiance.buyer.shop.ShopManager.Status.OK,
                ctx.getShop().buy(player, profile, fourth.id()).status());
        // товар, которого нет на витрине, купить нельзя
        var outside = ctx.getShop().possibleProducts().stream()
                .filter(p -> !showcase.rotating().contains(p) && !p.equals(showcase.experience())).findFirst().get();
        assertEquals(dev.clowiance.buyer.shop.ShopManager.Status.NOT_AVAILABLE,
                ctx.getShop().buy(player, profile, outside.id()).status());
    }

    @Test
    void paidRefreshChangesShowcaseAndGetsMoreExpensive() throws Exception {
        PlayerMock player = join("Refresher");
        var ctx = plugin.getContext();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        profile.addBalance(1_000_000_000_000d);
        setMeta("wipe_start", Long.toString(Instant.now().minusSeconds(3 * 86_400).toEpochMilli()));
        ctx.getWipe().init();

        long firstCost = ctx.getShop().refreshCost();
        var before = ctx.getShop().showcase().rotating();
        assertEquals(dev.clowiance.buyer.shop.ShopManager.RefreshStatus.OK, ctx.getShop().refresh(player));
        assertEquals(Math.round(firstCost * 1.5), ctx.getShop().refreshCost());
        assertEquals(1, ctx.getShop().refreshesToday());
        // выборка может совпасть случайно, поэтому пробуем несколько обновлений
        boolean changed = false;
        for (int i = 0; i < 6 && !changed; i++) {
            ctx.getShop().refresh(player);
            changed = !before.equals(ctx.getShop().showcase().rotating());
        }
        assertTrue(changed, "платное обновление должно менять витрину");
    }

    @Test
    void levelsRequireOrderPointsAndCoinsAndRaiseTheBonus() throws Exception {
        PlayerMock player = join("Leveler");
        var ctx = plugin.getContext();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        var levels = ctx.getLevelManager();

        // перескочить уровень нельзя
        assertEquals(dev.clowiance.buyer.level.LevelManager.Status.NOT_NEXT, levels.buy(player, profile, 2).status());
        // не хватает заработанных очков
        assertEquals(dev.clowiance.buyer.level.LevelManager.Status.NOT_ENOUGH_POINTS, levels.buy(player, profile, 1).status());
        // простое начисление баланса без учета заработанных, команда админа считается отдельно
        profile.addPoints(1_000_000);
        assertEquals(dev.clowiance.buyer.level.LevelManager.Status.NOT_ENOUGH_POINTS, levels.buy(player, profile, 1).status());

        // заработанные продажей очки открывают уровень, первый уровень бесплатный по монеткам
        profile.addBalance(1_000_000_000d);
        ctx.getSales().sell(player, profile, java.util.Map.of(Material.NETHERITE_INGOT, 3000));
        assertTrue(profile.getPointsEarned() >= 1000);
        double before = ctx.getCalculator().totalMultiplier(profile, System.currentTimeMillis());
        assertEquals(dev.clowiance.buyer.level.LevelManager.Status.OK, levels.buy(player, profile, 1).status());
        assertEquals(1, profile.getLevel());
        double after = ctx.getCalculator().totalMultiplier(profile, System.currentTimeMillis());
        assertEquals(before * 1.30, after, 1e-9);
        assertEquals(30, levels.catalog().bonusPercent(1));
        assertEquals(30, levels.catalog().increment(1));
        assertEquals(15, levels.catalog().increment(5));
    }

    @Test
    void pointsFollowTheScreenshotFormulaAndCategoriesAreTracked() throws Exception {
        PlayerMock player = join("Pointer");
        var ctx = plugin.getContext();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        var quote = ctx.getCalculator().quote(profile, java.util.Map.of(Material.EMERALD, 1), System.currentTimeMillis());
        // изумруд за 830 монет дает около 125 очков
        assertTrue(quote.points() >= 115 && quote.points() <= 135, "очков: " + quote.points());
        var quartz = ctx.getCalculator().quote(profile, java.util.Map.of(Material.QUARTZ, 1), System.currentTimeMillis());
        assertEquals(5, quartz.points());

        ctx.getSales().sell(player, profile, java.util.Map.of(Material.EMERALD, 1));
        assertTrue(profile.categoryPoints("mine") > 0);
        assertEquals(0, profile.categoryPoints("mobs"));
        assertEquals(profile.getPointsEarned(), profile.getPoints());
    }

    @Test
    void investmentLevelsUpAndBoostsOneItem() throws Exception {
        PlayerMock player = join("Investor");
        var ctx = plugin.getContext();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        profile.addBalance(1_000_000_000d);
        var invest = ctx.getInvest();

        var result = invest.buy(player, 250);
        assertTrue(result.isPresent());
        assertEquals(250, result.get().bought());
        assertEquals(1, invest.level());
        assertEquals(1, result.get().boosted().size());
        assertTrue(invest.priceBoost(result.get().boosted().get(0)) > 1.0);
    }

    @Test
    void autoSellSellsOnlyFilteredPlainItems() throws Exception {
        PlayerMock player = join("Auto");
        var ctx = plugin.getContext();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        profile.toggleFilter(Material.WHEAT);
        profile.setAutoMode(dev.clowiance.buyer.model.profile.AutoSellMode.ON);
        player.getInventory().setItem(20, new ItemStack(Material.WHEAT, 64));
        player.getInventory().setItem(21, new ItemStack(Material.CARROT, 64));

        int sold = ctx.getAutoSell().sellInventory(player, profile);
        assertEquals(64, sold);
        assertEquals(null, player.getInventory().getItem(20));
        assertEquals(Material.CARROT, player.getInventory().getItem(21).getType());
    }

    @Test
    void tooltipDoesNotFailAndQuickRejoinKeepsData() throws Exception {
        PlayerMock player = join("Rejoin");
        var ctx = plugin.getContext();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        profile.setTooltipMode(dev.clowiance.buyer.model.profile.TooltipMode.EVERYWHERE);
        player.getInventory().setItemInMainHand(new ItemStack(Material.DIAMOND, 3));
        ctx.getTooltip().show(player, profile);

        profile.addPoints(4242);
        ctx.getProfiles().unload(player.getUniqueId());
        // мгновенный повторный вход должен увидеть запись прошлой сессии
        BuyerProfile again = ctx.getProfiles().load(player.getUniqueId(), "Rejoin");
        assertEquals(4242, again.getPoints());
    }

    @Test
    void wipeResetsProgressButKeepsSettings() throws Exception {
        PlayerMock player = join("Wiper");
        var ctx = plugin.getContext();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        profile.addPoints(500);
        profile.setFastSell(true);
        ctx.getSales().sell(player, profile, java.util.Map.of(Material.DIAMOND, 10));
        ctx.getProfiles().saveAllBlocking();

        ctx.getWipe().wipe();
        assertEquals(0, profile.getPoints());
        assertTrue(profile.isFastSell());
        assertEquals(0.0, ctx.getStats().soldCoinsTotal(Material.DIAMOND));
        assertTrue(!ctx.getWipe().shopOpen());
    }

    @Test
    void everyMenuOpensAndEveryButtonWorksWithoutMissingMessages() throws Exception {
        java.util.List<String> warnings = new java.util.ArrayList<>();
        plugin.getLogger().addHandler(new java.util.logging.Handler() {
            @Override
            public void publish(java.util.logging.LogRecord record) {
                if (record.getLevel().intValue() >= java.util.logging.Level.WARNING.intValue()) {
                    warnings.add(record.getMessage());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });

        PlayerMock player = join("Clicker");
        var ctx = plugin.getContext();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        profile.addPoints(10_000_000);
        profile.addBalance(1_000_000_000d);
        // открываем магазин: вайп три дня назад
        setMeta("wipe_start", Long.toString(Instant.now().minusSeconds(3 * 86_400).toEpochMilli()));
        ctx.getWipe().init();

        for (String command : new String[]{"b", "b items", "b shop", "b levels", "b auto", "b settings", "invest"}) {
            server.dispatchCommand(player, command);
            tick();
            Inventory top = player.getOpenInventory().getTopInventory();
            assertTrue(top.getSize() >= 27, "меню не открылось для /" + command);
            // нажимаем каждый слот, кроме окна продажи со свободной зоной
            for (int slot = 0; slot < top.getSize(); slot++) {
                if (player.getOpenInventory().getTopInventory() != top) {
                    break;
                }
                player.simulateInventoryClick(player.getOpenInventory(), slot);
                tick();
                // кнопки навигации могли открыть другое меню, возвращаемся
                if (player.getOpenInventory().getTopInventory() != top) {
                    server.dispatchCommand(player, command);
                    tick();
                    top = player.getOpenInventory().getTopInventory();
                }
            }
        }
        player.closeInventory();
        assertTrue(warnings.stream().noneMatch(w -> w.contains("нет ключа")), "пропущены ключи: " + warnings);
    }

    @Test
    void tabCompletionIsContextualAndPermissionAware() throws Exception {
        PlayerMock admin = join("AdminTab");
        PlayerMock other = join("Alice");
        admin.addAttachment(plugin, "cwbuyer.admin", true);
        BuyerProfile target = plugin.getContext().getProfiles().find(other.getUniqueId());
        target.setPoints(4321);
        var cwbuyer = plugin.getCommand("cwbuyer");
        var buyer = plugin.getCommand("buyer");

        // корень: внутренняя экономика, поэтому coins доступен
        assertTrue(cwbuyer.tabComplete(admin, "cwbuyer", new String[]{""}).contains("coins"));
        assertEquals(java.util.List.of("points"), cwbuyer.tabComplete(admin, "cwbuyer", new String[]{"p"}));
        assertEquals(java.util.List.of("confirm"), cwbuyer.tabComplete(admin, "cwbuyer", new String[]{"wipe", ""}));
        assertEquals(java.util.List.of("give", "take", "set"), cwbuyer.tabComplete(admin, "cwbuyer", new String[]{"points", ""}));
        assertEquals(java.util.List.of("take"), cwbuyer.tabComplete(admin, "cwbuyer", new String[]{"points", "t"}));
        assertTrue(cwbuyer.tabComplete(admin, "cwbuyer", new String[]{"points", "give", "Al"}).contains("Alice"));
        // для списания первым предлагается текущий баланс очков игрока
        assertEquals("4321", cwbuyer.tabComplete(admin, "cwbuyer", new String[]{"points", "take", "Alice", ""}).get(0));
        // для выдачи баланс не нужен
        assertEquals("100", cwbuyer.tabComplete(admin, "cwbuyer", new String[]{"points", "give", "Alice", ""}).get(0));
        assertEquals(java.util.List.of("15"), cwbuyer.tabComplete(admin, "cwbuyer", new String[]{"booster", "Alice", "15"}));
        assertTrue(cwbuyer.tabComplete(admin, "cwbuyer", new String[]{"booster", "Alice", "10", ""}).contains("60"));
        assertTrue(cwbuyer.tabComplete(admin, "cwbuyer", new String[]{"multiplier", "Alice", ""}).contains("1.00"));
        // лишние аргументы подсказок не дают
        assertTrue(cwbuyer.tabComplete(admin, "cwbuyer", new String[]{"points", "give", "Alice", "5", ""}).isEmpty());

        // без права подсказок нет вообще
        assertTrue(cwbuyer.tabComplete(other, "cwbuyer", new String[]{""}).isEmpty());

        assertEquals(java.util.List.of("shop", "items", "levels", "auto", "settings"), buyer.tabComplete(other, "b", new String[]{""}));
        assertEquals(java.util.List.of("settings"), buyer.tabComplete(other, "b", new String[]{"se"}));
        assertTrue(plugin.getCommand("invest").tabComplete(other, "invest", new String[]{""}).isEmpty());
    }

    @Test
    void leftClickCyclesDownAndRightClickCyclesUp() throws Exception {
        PlayerMock player = join("Cycler");
        var ctx = plugin.getContext();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        server.dispatchCommand(player, "b settings");
        tick();

        var left = org.bukkit.event.inventory.ClickType.LEFT;
        var right = org.bukkit.event.inventory.ClickType.RIGHT;
        // игнор слотов: все -> хотбар -> руки, пкм идет назад
        assertEquals(dev.clowiance.buyer.model.profile.IgnoreMode.NONE, profile.getIgnoreMode());
        player.simulateInventoryClick(player.getOpenInventory(), left, 13);
        tick();
        assertEquals(dev.clowiance.buyer.model.profile.IgnoreMode.HOTBAR, profile.getIgnoreMode());
        player.simulateInventoryClick(player.getOpenInventory(), left, 13);
        tick();
        assertEquals(dev.clowiance.buyer.model.profile.IgnoreMode.HAND, profile.getIgnoreMode());
        player.simulateInventoryClick(player.getOpenInventory(), right, 13);
        tick();
        assertEquals(dev.clowiance.buyer.model.profile.IgnoreMode.HOTBAR, profile.getIgnoreMode());
        player.simulateInventoryClick(player.getOpenInventory(), right, 13);
        player.simulateInventoryClick(player.getOpenInventory(), right, 13);
        tick();
        // с первого значения пкм заворачивает на последнее
        assertEquals(dev.clowiance.buyer.model.profile.IgnoreMode.HAND, profile.getIgnoreMode());

        // режим сообщения: со звуком -> без звука, пкм с первого значения уходит на выключено
        player.simulateInventoryClick(player.getOpenInventory(), left, 22);
        tick();
        assertEquals(dev.clowiance.buyer.model.profile.MessageMode.SILENT, profile.getMessageMode());
        player.simulateInventoryClick(player.getOpenInventory(), right, 22);
        player.simulateInventoryClick(player.getOpenInventory(), right, 22);
        tick();
        assertEquals(dev.clowiance.buyer.model.profile.MessageMode.OFF, profile.getMessageMode());

        // режим автопродажи в фильтре: включено -> до выхода -> выключено
        server.dispatchCommand(player, "b auto");
        tick();
        profile.setAutoMode(dev.clowiance.buyer.model.profile.AutoSellMode.ON);
        player.simulateInventoryClick(player.getOpenInventory(), left, 49);
        tick();
        assertEquals(dev.clowiance.buyer.model.profile.AutoSellMode.SESSION, profile.getAutoMode());
        player.simulateInventoryClick(player.getOpenInventory(), right, 49);
        player.simulateInventoryClick(player.getOpenInventory(), right, 49);
        tick();
        assertEquals(dev.clowiance.buyer.model.profile.AutoSellMode.OFF, profile.getAutoMode());
    }

    @Test
    void adminPointsAreVisibleAsEarnedToo() throws Exception {
        PlayerMock admin = join("AdminPts");
        PlayerMock target = join("Target");
        admin.addAttachment(plugin, "cwbuyer.admin", true);
        BuyerProfile profile = plugin.getContext().getProfiles().find(target.getUniqueId());

        server.dispatchCommand(admin, "cwbuyer points give Target 1500");
        assertEquals(1500, profile.getPoints());
        assertEquals(1500, profile.getPointsEarned());

        // списание баланс уменьшает, заработанные не трогает
        server.dispatchCommand(admin, "cwbuyer points take Target 500");
        assertEquals(1000, profile.getPoints());
        assertEquals(1500, profile.getPointsEarned());

        // установка вверх засчитывает прибавку, вниз только меняет баланс
        server.dispatchCommand(admin, "cwbuyer points set Target 5000");
        assertEquals(5000, profile.getPoints());
        assertEquals(5500, profile.getPointsEarned());
        server.dispatchCommand(admin, "cwbuyer points set Target 100");
        assertEquals(100, profile.getPoints());
        assertEquals(5500, profile.getPointsEarned());

        // выданные очки сразу открывают уровень
        profile.addBalance(1_000_000d);
        assertEquals(dev.clowiance.buyer.level.LevelManager.Status.OK,
                plugin.getContext().getLevelManager().buy(target, profile, 1).status());
    }
}
