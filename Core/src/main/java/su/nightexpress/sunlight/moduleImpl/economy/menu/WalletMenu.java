package su.nightexpress.sunlight.moduleImpl.economy.menu;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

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
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class WalletMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;

    public WalletMenu(final SunLightPlugin plugin, final EconomyModule module) {
        super(MenuType.GENERIC_9X5, GOLD.wrap("Wallet"));
        this.plugin = plugin;
        this.module = module;
        this.load(plugin);
    }

    public boolean open(final Player player) {
        return this.show(this.plugin, player);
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
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE,
                IntStream.of(0, 1, 2, 3, 5, 6, 7, 8, 9, 17, 18, 26, 27, 35, 36, 37, 44).toArray());
    }

    @Override
    public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
            final List<MenuItem> list) {
        final Player player = context.getPlayer();
        final PlayerAccount acc = this.module.service().getAccount(player.getUniqueId());
        final List<Currency> currencies = this.module.dataManager().getCurrencies().values().stream()
                .filter(Currency::isUsable).sorted(Comparator.comparing(Currency::id)).toList();
        final boolean hasExchange = currencies.stream().anyMatch(Currency::isExchangeAllowed);

        final List<String> headerLore = new ArrayList<>();
        headerLore.add(GRAY.wrap("Owner: ") + WHITE.wrap(acc.name()));
        headerLore.add(GRAY.wrap("Frozen: ") + WHITE.wrap(String.valueOf(acc.isFrozen())));
        headerLore.add(GRAY.wrap("Pay enabled: ") + WHITE.wrap(String.valueOf(acc.isPayEnabled())));
        headerLore.add(GRAY.wrap("Baltop hidden: ") + WHITE.wrap(String.valueOf(acc.isBaltopHidden())));
        headerLore.add("");
        headerLore.add(YELLOW.wrap("Left-click: History"));
        headerLore.add(YELLOW.wrap("Right-click: Bank"));
        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.PLAYER_HEAD)
                .setDisplayName(GOLD.wrap("Wallet Overview")).setLore(headerLore), e -> {
            if (e.getEvent().isRightClick()) {
                this.module.openBank(player, true);
            } else {
                this.module.openHistory(player,
                        su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService.Filter.forOwner(player.getUniqueId()),
                        1, true);
            }
        }).slots(4).build());

        final int[] currencySlots = new int[] { 10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34 };
        int index = 0;
        for (final Currency c : currencies) {
            if (index >= currencySlots.length) break;
            final BigDecimal bal = acc.getBalance(c);
            final List<String> lore = new ArrayList<>();
            lore.add(GRAY.wrap("Balance: ") + GREEN.wrap(c.format(bal)));
            lore.add("");
            lore.add(YELLOW.wrap("Left-click: Pay"));
            if (hasExchange && c.isExchangeAllowed()) {
                lore.add(YELLOW.wrap("Right-click: Exchange"));
            }
            if (c.isItemWithdrawAllowed()) {
                lore.add(YELLOW.wrap("Shift-click: Withdraw to item"));
            }

            final NightItem item = NightItem.fromType(c.itemMaterial())
                    .setDisplayName(GOLD.wrap(c.displayName()) + DARK_GRAY.wrap(" (" + c.id() + ")"))
                    .setLore(lore);

            list.add(MenuItem.builder().defaultState(item, e -> {
                if (e.getEvent().isShiftClick()) {
                    if (c.isItemWithdrawAllowed()) {
                        this.module.openItemWithdrawMenu(player, c);
                    }
                    return;
                }
                if (e.getEvent().isRightClick()) {
                    if (hasExchange && c.isExchangeAllowed() && player.hasPermission(EconomyPerms.COMMAND_EXCHANGE)) {
                        this.module.openExchange(player, c, true);
                    }
                    return;
                }
                this.module.openPayPlayerMenu(player, c);
            }).slots(currencySlots[index++]).build());
        }

        list.add(MenuItem.builder()
                .defaultState(NightItem
                        .fromType(acc.isPayEnabled() ? Material.LIME_DYE : Material.GRAY_DYE)
                        .setDisplayName(YELLOW.wrap("Pay: " + (acc.isPayEnabled() ? "ON" : "OFF")))
                        .setLore(List.of(GRAY.wrap("Click to toggle receiving payments"))),
                        e -> {
                            acc.setPayEnabled(!acc.isPayEnabled());
                            acc.markDirty();
                            this.module.dataManager().upsertAccount(acc);
                            this.plugin.runTask(() -> this.show(this.plugin, player));
                        })
                .slots(38).build());

        list.add(MenuItem.builder()
                .defaultState(NightItem
                        .fromType(acc.isBaltopHidden() ? Material.GRAY_DYE : Material.LIME_DYE)
                        .setDisplayName(YELLOW.wrap("Baltop: " + (acc.isBaltopHidden() ? "HIDDEN" : "VISIBLE")))
                        .setLore(List.of(GRAY.wrap("Click to toggle baltop visibility"))),
                        e -> {
                            acc.setBaltopHidden(!acc.isBaltopHidden());
                            acc.markDirty();
                            this.module.dataManager().upsertAccount(acc);
                            this.module.service().rebuildBaltop();
                            this.plugin.runTask(() -> this.show(this.plugin, player));
                        })
                .slots(39).build());

        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.CHEST)
                        .setDisplayName(AQUA.wrap("Bank"))
                        .setLore(List.of(
                                GRAY.wrap("Open bank menu"),
                                GRAY.wrap("Selected: ") + WHITE.wrap(acc.selectedBankId() == null ? "auto" : acc.selectedBankId().toString())
                        )), e -> this.module.openBank(player, true))
                .slots(40).build());

        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.BOOK)
                        .setDisplayName(ORANGE.wrap("History"))
                        .setLore(List.of(
                                GRAY.wrap("Open transaction history"),
                                DARK_GRAY.wrap("Shows your recent transactions")
                        )), e -> {
                    if (player.hasPermission(EconomyPerms.COMMAND_HISTORY)) {
                        this.module.openHistory(player,
                                su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService.Filter.forOwner(player.getUniqueId()),
                                1, true);
                    }
                })
                .slots(41).build());

        if (hasExchange) {
            list.add(MenuItem.builder()
                    .defaultState(NightItem.fromType(Material.EMERALD)
                            .setDisplayName(GREEN.wrap("Exchange"))
                            .setLore(List.of(GRAY.wrap("Open exchange menu"))),
                            e -> {
                                if (player.hasPermission(EconomyPerms.COMMAND_EXCHANGE)) {
                                    this.module.openExchange(player, null, true);
                                }
                            })
                    .slots(42).build());
        } else {
            list.add(MenuItem.builder()
                    .defaultState(NightItem.fromType(Material.BLACK_STAINED_GLASS_PANE).setDisplayName(" "), e -> {
                    })
                    .slots(42).build());
        }

        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.BARRIER)
                        .setDisplayName(RED.wrap("Close")), e -> e.getViewer().closeMenu())
                .slots(43).build());
    }

    @Override
    public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }

    @Override
    public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }
}
