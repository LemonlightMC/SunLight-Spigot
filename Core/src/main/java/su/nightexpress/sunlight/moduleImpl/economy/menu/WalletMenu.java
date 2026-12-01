package su.nightexpress.sunlight.moduleImpl.economy.menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.MenuType;
import su.nightexpress.nightcore.config.FileConfig;
import su.nightexpress.nightcore.ui.inventory.item.MenuItem;
import su.nightexpress.nightcore.ui.inventory.menu.AbstractMenu;
import su.nightexpress.nightcore.ui.inventory.viewer.ViewerContext;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class WalletMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;

    public WalletMenu(SunLightPlugin plugin, EconomyModule module) {
        super(MenuType.GENERIC_9X4, GOLD.wrap("Wallet"));
        this.plugin = plugin;
        this.module = module;
    }

    public boolean open(Player player) {
        return this.show(this.plugin, player);
    }

    @Override
    public void registerActions() {
    }

    @Override
    public void registerConditions() {
    }

    @Override
    protected void onLoad(FileConfig config) {
    }

    @Override
    protected void onClick(ViewerContext context, InventoryClickEvent event) {
    }

    @Override
    protected void onDrag(ViewerContext context, InventoryDragEvent event) {
    }

    @Override
    protected void onClose(ViewerContext context, InventoryCloseEvent event) {
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(27, 36).toArray());
    }

    @Override
    public void onPrepare(ViewerContext context, InventoryView view, Inventory inventory, List<MenuItem> list) {
        Player player = context.getPlayer();
        EconomyAccount acc = module.service().getAccount(player.getUniqueId());
        List<Currency> currencies = module.dataManager().getCurrencies().values().stream()
                .filter(Currency::isUsable).sorted(Comparator.comparing(Currency::getId)).toList();

        int slot = 0;
        for (Currency c : currencies) {
            if (slot >= 27)
                break;
            double bal = acc.getBalance(c.getId());
            List<String> lore = new ArrayList<>();
            lore.add(GRAY.wrap("Balance: ") + GREEN.wrap(c.format(bal)));
            lore.add(GRAY.wrap("Rate: ") + WHITE.wrap(String.valueOf(c.getExchangeRate())));
            if (c.getExchangeRate() != 1D)
                lore.add(DARK_GRAY.wrap("Relative exchange value"));
            lore.add("");
            lore.add(YELLOW.wrap("Use /pay, /exchange, /eco itemwithdraw"));
            NightItem item = NightItem.fromType(c.isPrimary() ? Material.GOLD_INGOT : Material.SUNFLOWER)
                    .setDisplayName(GOLD.wrap(c.getName()) + DARK_GRAY.wrap(" (" + c.getId() + ")"))
                    .setLore(lore);
            list.add(MenuItem.builder().defaultState(item, e -> {
            }).slots(slot++).build());
        }

        NightItem close = NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close"));
        list.add(MenuItem.builder().defaultState(close, e -> e.getViewer().closeMenu()).slots(31).build());
    }

    @Override
    public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {
    }

    @Override
    public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {
    }
}