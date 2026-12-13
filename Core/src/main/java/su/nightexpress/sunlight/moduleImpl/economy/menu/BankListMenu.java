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
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.utils.Utils;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class BankListMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;
    private final Map<UUID, UUID> targetByViewer = new ConcurrentHashMap<>();

    public BankListMenu(final SunLightPlugin plugin, final EconomyModule module) {
        super(MenuType.GENERIC_9X4, AQUA.wrap("Your Banks"));
        this.plugin = plugin;
        this.module = module;
    }

    public boolean open(final Player viewer, final UUID targetId) {
        targetByViewer.put(viewer.getUniqueId(), targetId);
        return this.show(this.plugin, viewer);
    }

    @Override
    public void registerActions() {
    }

    @Override
    public void registerConditions() {
    }

    @Override
    protected void onLoad(final FileConfig config) {
    }

    @Override
    protected void onClick(final ViewerContext context, final InventoryClickEvent event) {
    }

    @Override
    protected void onDrag(final ViewerContext context, final InventoryDragEvent event) {
    }

    @Override
    protected void onClose(final ViewerContext context, final InventoryCloseEvent event) {
        targetByViewer.remove(context.getPlayer().getUniqueId());
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(27, 36).toArray());
    }

    @Override
    public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
            final List<MenuItem> list) {
        final Player player = context.getPlayer();
        final UUID targetId = targetByViewer.getOrDefault(player.getUniqueId(), player.getUniqueId());
        final List<BankAccount> banks = module.bankService().banksOf(targetId);
        banks.sort(Comparator.comparing(BankAccount::ownerName, String.CASE_INSENSITIVE_ORDER));

        int slot = 0;
        for (final BankAccount bank : banks) {
            if (slot >= 27)
                break;
            final List<String> lore = new ArrayList<>();
            lore.add(GRAY.wrap("ID: ") + WHITE.wrap(bank.id()));
            lore.add(GRAY.wrap("Type: ") + WHITE.wrap(bank.typeName()));
            lore.add(GRAY.wrap("Owner: ") + WHITE.wrap(Utils.nameOf(bank.ownerId())));
            lore.add(GRAY.wrap("Members: ") + WHITE.wrap(String.valueOf(bank.memberCount())));
            lore.add(GRAY.wrap("Frozen: ") + WHITE.wrap(String.valueOf(bank.isFrozen())));
            lore.add("");
            lore.add(YELLOW.wrap("Click to open/select this bank"));
            final Material mat = bank.isFrozen() ? Material.ICE : Material.CHEST;
            final NightItem item = NightItem.fromType(mat).setDisplayName(AQUA.wrap(bank.name())).setLore(lore);
            list.add(MenuItem.builder().defaultState(item, e -> {
                module.bankService().selectBank(player, bank);
                module.openBank(player, bank);
            }).slots(slot++).build());
        }

        if (banks.isEmpty()) {
            list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER)
                    .setDisplayName(RED.wrap("No banks")).setLore(List.of(GRAY.wrap("Use /bank create <name>"))), e -> {
                    }).slots(13).build());
        }

        list.add(
                MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close")),
                        e -> e.getViewer().closeMenu()).slots(31).build());
    }

    @Override
    public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }

    @Override
    public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }
}
