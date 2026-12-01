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
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class BankMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;
    private final Map<UUID, String> selectedBank = new ConcurrentHashMap<>();

    public BankMenu(SunLightPlugin plugin, EconomyModule module) {
        super(MenuType.GENERIC_9X5, AQUA.wrap("Bank"));
        this.plugin = plugin;
        this.module = module;
    }

    public boolean open(Player player, BankAccount bank) {
        selectedBank.put(player.getUniqueId(), bank.getId());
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
        selectedBank.remove(context.getPlayer().getUniqueId());
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(36, 45).toArray());
    }

    @Override
    public void onPrepare(ViewerContext context, InventoryView view, Inventory inventory, List<MenuItem> list) {
        Player player = context.getPlayer();
        String bankId = selectedBank.get(player.getUniqueId());
        BankAccount bank = bankId == null ? null : module.dataManager().getBanks().get(bankId);
        if (bank == null)
            bank = module.primaryBank(player);
        if (bank == null) {
            list.add(MenuItem.builder()
                    .defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(RED.wrap("No bank found")), e -> {
                    }).slots(22).build());
            return;
        }

        List<String> infoLore = new ArrayList<>();
        infoLore.add(GRAY.wrap("Type: ") + WHITE.wrap(bank.getType().name()));
        infoLore.add(GRAY.wrap("Members: ") + WHITE.wrap(String.valueOf(bank.getMembers().size())));
        infoLore.add(GRAY.wrap("Daily withdraw limit: ")
                + WHITE.wrap(bank.getDailyWithdrawLimit() < 0 ? "none" : String.valueOf(bank.getDailyWithdrawLimit())));
        list.add(MenuItem.builder()
                .defaultState(
                        NightItem.fromType(Material.CHEST).setDisplayName(AQUA.wrap(bank.getName())).setLore(infoLore),
                        e -> {
                        })
                .slots(4).build());

        List<Currency> currencies = module.dataManager().getCurrencies().values().stream().filter(Currency::isUsable)
                .sorted(Comparator.comparing(Currency::getId)).toList();
        int slot = 9;
        for (Currency c : currencies) {
            if (slot >= 36)
                break;
            List<String> lore = new ArrayList<>();
            lore.add(GRAY.wrap("Balance: ") + GREEN.wrap(c.format(bank.getBalance(c.getId()))));
            lore.add("");
            lore.add(YELLOW.wrap("Use /eco deposit <amount> [currency]"));
            lore.add(YELLOW.wrap("Use /eco withdraw <amount> [currency]"));
            NightItem item = NightItem.fromType(Material.GOLD_NUGGET).setDisplayName(GOLD.wrap(c.getName()))
                    .setLore(lore);
            list.add(MenuItem.builder().defaultState(item, e -> {
            }).slots(slot++).build());
        }

        NightItem close = NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close"));
        list.add(MenuItem.builder().defaultState(close, e -> e.getViewer().closeMenu()).slots(40).build());
    }

    @Override
    public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {
    }

    @Override
    public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {
    }
}