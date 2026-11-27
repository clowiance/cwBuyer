package dev.clowiance.buyer.menu.impl;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.configuration.Messages;
import dev.clowiance.buyer.menu.MenuItems;
import dev.clowiance.buyer.menu.PagedMenu;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.model.shop.ProductKind;
import dev.clowiance.buyer.model.shop.ShopProduct;
import dev.clowiance.buyer.util.ItemBuilder;
import dev.clowiance.buyer.util.Items;
import dev.clowiance.buyer.util.Numbers;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

// просмотр всех товаров, которые могут выпасть на сменные места и в слот опыта
public final class ShopPreviewMenu extends PagedMenu<ShopProduct> {

    private static final List<Integer> CONTENT = ItemsMenu.contentSlots(3);
    private static final int SLOT_INFO = 4;
    private static final int SLOT_PREV = 48;
    private static final int SLOT_BACK = 49;
    private static final int SLOT_NEXT = 50;

    private final BuyerProfile profile;

    public ShopPreviewMenu(BuyerContext ctx, Player player, BuyerProfile profile) {
        super(ctx, player, 6);
        this.profile = profile;
    }

    @Override
    protected String title() {
        return ctx.getMessages().text("menu.shop.preview.title");
    }

    @Override
    protected void render() {
        Messages msg = ctx.getMessages();
        // углы верхнего ряда и нижний ряд тёмные, по бокам оранжевые клетки
        set(0, MenuItems.filler());
        set(8, MenuItems.filler());
        for (int row = 1; row <= 4; row++) {
            set(row * 9, MenuItems.side());
            set(row * 9 + 8, MenuItems.side());
        }
        for (int slot = 45; slot < 54; slot++) {
            set(slot, MenuItems.filler());
        }
        set(SLOT_INFO, ItemBuilder.of(Material.COMPASS).name(msg.text("menu.shop.preview.info.name"))
                .lore(msg.list("menu.shop.preview.info.lore")).build());
        set(SLOT_BACK, backIcon(), event -> openNext(new ShopMenu(ctx, player, profile)));
        renderPage(SLOT_PREV, SLOT_NEXT);
    }

    @Override
    protected List<ShopProduct> entries() {
        return ctx.getShop().possibleProducts();
    }

    @Override
    protected List<Integer> contentSlots() {
        return CONTENT;
    }

    @Override
    protected ItemStack icon(ShopProduct product) {
        Messages msg = ctx.getMessages();
        ItemStack stack = product.kind() == ProductKind.ITEM ? ctx.getDelivery().createItem(product) : null;
        if (stack == null) {
            stack = ItemBuilder.of(product.icon()).lore(product.lore()).build();
        }
        Items.rename(stack, product.name());
        List<String> lines = new ArrayList<>(msg.list("menu.shop.preview.price",
                "price", Numbers.format(product.basePrice()),
                "point", ctx.getSettings().get().currency().point()));
        return Items.appendLore(stack, lines);
    }

    @Override
    protected void onEntryClick(ShopProduct entry, InventoryClickEvent event) {
        // справочное меню, клик ничего не делает
    }
}
