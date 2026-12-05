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
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class BankListMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;
    private final Map<UUID, UUID> targetByViewer = new ConcurrentHashMap<>();

    public BankListMenu(SunLightPlugin plugin, EconomyModule module) {
        super(MenuType.GENERIC_9X4, AQUA.wrap("Your Banks"));
        this.plugin = plugin;
        this.module = module;
    }

    public boolean open(Player viewer, UUID targetId) {
        targetByViewer.put(viewer.getUniqueId(), targetId);
        return this.show(this.plugin, viewer);
    }

    @Override public void registerActions() {}
    @Override public void registerConditions() {}
    @Override protected void onLoad(FileConfig config) {}
    @Override protected void onClick(ViewerContext context, InventoryClickEvent event) {}
    @Override protected void onDrag(ViewerContext context, InventoryDragEvent event) {}
    @Override protected void onClose(ViewerContext context, InventoryCloseEvent event) { targetByViewer.remove(context.getPlayer().getUniqueId()); }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(27, 36).toArray());
    }

    @Override
    public void onPrepare(ViewerContext context, InventoryView view, Inventory inventory, List<MenuItem> list) {
        Player player = context.getPlayer();
        UUID targetId = targetByViewer.getOrDefault(player.getUniqueId(), player.getUniqueId());
        List<BankAccount> banks = module.banksOf(targetId);
        banks.sort(Comparator.comparing(BankAccount::getName, String.CASE_INSENSITIVE_ORDER));

        int slot = 0;
        for (BankAccount bank : banks) {
            if (slot >= 27) break;
            List<String> lore = new ArrayList<>();
            lore.add(GRAY.wrap("ID: ") + WHITE.wrap(bank.getId()));
            lore.add(GRAY.wrap("Type: ") + WHITE.wrap(bank.getType().name().toLowerCase(Locale.ROOT)));
            lore.add(GRAY.wrap("Owner: ") + WHITE.wrap(module.service().nameOf(bank.getOwnerId())));
            lore.add(GRAY.wrap("Members: ") + WHITE.wrap(String.valueOf(bank.getMembers().size())));
            lore.add(GRAY.wrap("Frozen: ") + WHITE.wrap(String.valueOf(bank.isFrozen())));
            lore.add("");
            lore.add(YELLOW.wrap("Click to open/select this bank"));
            Material mat = bank.isFrozen() ? Material.ICE : Material.CHEST;
            NightItem item = NightItem.fromType(mat).setDisplayName(AQUA.wrap(bank.getName())).setLore(lore);
            list.add(MenuItem.builder().defaultState(item, e -> {
                module.selectBank(player, bank);
                module.openBank(player, bank);
            }).slots(slot++).build());
        }

        if (banks.isEmpty()) {
            list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(RED.wrap("No banks")).setLore(List.of(GRAY.wrap("Use /bank create <name>"))), e -> {}).slots(13).build());
        }

        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close")), e -> e.getViewer().closeMenu()).slots(31).build());
    }

    @Override public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {}
    @Override public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {}
}
