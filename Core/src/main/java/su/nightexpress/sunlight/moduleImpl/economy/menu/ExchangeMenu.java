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
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class ExchangeMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;
    private final Map<UUID, String> fromByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, String> toByViewer = new ConcurrentHashMap<>();

    public ExchangeMenu(SunLightPlugin plugin, EconomyModule module) {
        super(MenuType.GENERIC_9X5, LIGHT_PURPLE.wrap("Exchange"));
        this.plugin = plugin;
        this.module = module;
    }

    public boolean open(Player player) { return this.show(this.plugin, player); }

    @Override public void registerActions() {}
    @Override public void registerConditions() {}
    @Override protected void onLoad(FileConfig config) {}
    @Override protected void onClick(ViewerContext context, InventoryClickEvent event) {}
    @Override protected void onDrag(ViewerContext context, InventoryDragEvent event) {}
    @Override protected void onClose(ViewerContext context, InventoryCloseEvent event) {
        UUID id = context.getPlayer().getUniqueId();
        fromByViewer.remove(id);
        toByViewer.remove(id);
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(36, 45).toArray());
    }

    @Override
    public void onPrepare(ViewerContext context, InventoryView view, Inventory inventory, List<MenuItem> list) {
        Player player = context.getPlayer();
        UUID vid = player.getUniqueId();
        String fromId = fromByViewer.get(vid);
        String toId = toByViewer.get(vid);
        Currency from = fromId == null ? null : module.dataManager().getCurrency(fromId);
        Currency to = toId == null ? null : module.dataManager().getCurrency(toId);

        List<String> infoLore = new ArrayList<>();
        infoLore.add(GRAY.wrap("From: ") + WHITE.wrap(from == null ? "select" : from.getName()));
        infoLore.add(GRAY.wrap("To: ") + WHITE.wrap(to == null ? "select" : to.getName()));
        if (from != null && to != null) {
            double rate = from.getExchangeRate() / Math.max(0.0000001D, to.getExchangeRate());
            infoLore.add(GRAY.wrap("Rate: ") + WHITE.wrap("1 " + from.getId() + " = " + String.format(Locale.US, "%.6f", rate) + " " + to.getId()));
        }
        infoLore.add("");
        infoLore.add(YELLOW.wrap("Left-click currency: set FROM"));
        infoLore.add(YELLOW.wrap("Right-click currency: set TO"));
        infoLore.add(YELLOW.wrap("Click confirm to enter amount"));
        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.COMPASS).setDisplayName(LIGHT_PURPLE.wrap("Exchange Setup")).setLore(infoLore), e -> {}).slots(4).build());

        List<Currency> currencies = module.dataManager().getCurrencies().values().stream()
                .filter(Currency::isUsable).filter(Currency::isExchangeAllowed).sorted(Comparator.comparing(Currency::getId)).toList();
        int slot = 9;
        for (Currency c : currencies) {
            if (slot >= 36) break;
            boolean isFrom = from != null && from.getId().equalsIgnoreCase(c.getId());
            boolean isTo = to != null && to.getId().equalsIgnoreCase(c.getId());
            List<String> lore = new ArrayList<>();
            lore.add(GRAY.wrap("Rate: ") + WHITE.wrap(String.valueOf(c.getExchangeRate())));
            lore.add(GRAY.wrap("Spread: ") + WHITE.wrap(c.getExchangeSpreadPercent() + "%"));
            if (isFrom) lore.add(GREEN.wrap("Selected as FROM"));
            if (isTo) lore.add(AQUA.wrap("Selected as TO"));
            lore.add("");
            lore.add(YELLOW.wrap("Left-click: set FROM"));
            lore.add(YELLOW.wrap("Right-click: set TO"));
            Material mat = isFrom ? Material.LIME_DYE : isTo ? Material.LIGHT_BLUE_DYE : Material.EMERALD;
            list.add(MenuItem.builder().defaultState(NightItem.fromType(mat).setDisplayName(LIGHT_PURPLE.wrap(c.getName())).setLore(lore), e -> {
                if (e.getEvent().isRightClick()) toByViewer.put(vid, c.getId());
                else fromByViewer.put(vid, c.getId());
                this.plugin.runTask(() -> this.show(this.plugin, player));
            }).slots(slot++).build());
        }

        if (currencies.isEmpty()) {
            list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(RED.wrap("No exchangeable currencies")), e -> {}).slots(22).build());
        }

        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.ANVIL).setDisplayName(GREEN.wrap("Confirm Exchange")).setLore(List.of(GRAY.wrap("Click to enter amount and exchange"))), e -> {
            Currency f = fromByViewer.get(vid) == null ? null : module.dataManager().getCurrency(fromByViewer.get(vid));
            Currency t = toByViewer.get(vid) == null ? null : module.dataManager().getCurrency(toByViewer.get(vid));
            if (f == null || t == null) { player.sendMessage("§cSelect both FROM and TO currencies."); return; }
            if (f.getId().equalsIgnoreCase(t.getId())) { player.sendMessage("§cSelect different currencies."); return; }
            module.openExchangeAmountDialog(player, f, t);
        }).slots(40).build());

        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close")), e -> e.getViewer().closeMenu()).slots(44).build());
    }

    @Override public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {}
    @Override public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {}
}
