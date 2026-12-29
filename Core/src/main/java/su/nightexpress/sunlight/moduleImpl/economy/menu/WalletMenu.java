package su.nightexpress.sunlight.moduleImpl.economy.menu;

import java.math.BigDecimal;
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
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;

import java.util.*;
import java.util.stream.IntStream;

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
                this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(36, 45).toArray());
        }

        @Override
        public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
                        final List<MenuItem> list) {
                final Player player = context.getPlayer();
                final PlayerAccount acc = module.service().getAccount(player.getUniqueId());
                final List<Currency> currencies = module.dataManager().getCurrencies().values().stream()
                                .filter(Currency::isUsable).sorted(Comparator.comparing(Currency::id)).toList();

                final List<String> headerLore = new ArrayList<>();
                headerLore.add(GRAY.wrap("Owner: ") + WHITE.wrap(acc.name()));
                headerLore.add(GRAY.wrap("Frozen: ") + WHITE.wrap(String.valueOf(acc.isFrozen())));
                headerLore.add(GRAY.wrap("Pay enabled: ") + WHITE.wrap(String.valueOf(acc.isPayEnabled())));
                headerLore.add(GRAY.wrap("Baltop hidden: ") + WHITE.wrap(String.valueOf(acc.isBaltopHidden())));
                headerLore.add("");
                headerLore.add(YELLOW.wrap("Left-click: history"));
                headerLore.add(YELLOW.wrap("Right-click: bank"));
                list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.PLAYER_HEAD)
                                .setDisplayName(GOLD.wrap("Wallet Overview")).setLore(headerLore), e -> {
                                        if (e.getEvent().isRightClick())
                                                module.openBank(player);
                                        else
                                                module.openHistory(player,
                                                                su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService.Filter.forOwner(player.getUniqueId()),
                                                                1);
                                }).slots(4).build());

                int slot = 9;
                for (final Currency c : currencies) {
                        if (slot >= 36)
                                break;
                        final BigDecimal bal = acc.getBalance(c);
                        final List<String> lore = new ArrayList<>();
                        lore.add(GRAY.wrap("Balance: ") + GREEN.wrap(c.format(bal)));
                        lore.add(GRAY.wrap("Rate: ") + WHITE.wrap(String.valueOf(c.exchangeRate())));
                        lore.add(GRAY.wrap("Exchange: ") + WHITE.wrap(c.isExchangeAllowed() ? "yes" : "no"));
                        lore.add("");
                        lore.add(YELLOW.wrap("Left-click: /pay hint"));
                        lore.add(YELLOW.wrap("Right-click: /exchange hint"));
                        lore.add(YELLOW.wrap("Shift-click: withdraw to item"));
                        final NightItem item = NightItem.fromType(c.itemMaterial())
                                        .setDisplayName(GOLD.wrap(c.name()) + DARK_GRAY.wrap(" (" + c.id() + ")"))
                                        .setLore(lore);
                        final int fSlot = slot;
                        list.add(MenuItem.builder().defaultState(item, e -> {
                                if (e.getEvent().isShiftClick()) {
                                        module.sendPrefixed(EconomyLang.WALLET_ITEMWITHDRAW_HINT, player,
                                                        b -> b.with("%currency%", c::id));
                                        return;
                                }
                                if (e.getEvent().isRightClick()) {
                                        module.sendPrefixed(EconomyLang.WALLET_EXCHANGE_HINT, player,
                                                        b -> b.with("%from%", c::id));
                                        return;
                                }
                                module.sendPrefixed(EconomyLang.WALLET_PAY_HINT, player,
                                                b -> b.with("%currency%", c::id));
                        }).slots(fSlot).build());
                        slot++;
                }

                list.add(MenuItem.builder()
                                .defaultState(NightItem
                                                .fromType(acc.isPayEnabled() ? Material.LIME_DYE : Material.GRAY_DYE)
                                                .setDisplayName(YELLOW
                                                                .wrap("Pay: " + (acc.isPayEnabled() ? "ON" : "OFF")))
                                                .setLore(List.of(GRAY.wrap("Click to toggle receiving payments"))),
                                                e -> {
                                                        acc.setPayEnabled(!acc.isPayEnabled());
                                                        acc.markDirty();
                                                        module.dataManager().upsertAccount(acc);
                                                        this.plugin.runTask(() -> this.show(this.plugin, player));
                                                })
                                .slots(37).build());

                list.add(MenuItem.builder()
                                .defaultState(NightItem
                                                .fromType(acc.isBaltopHidden() ? Material.GRAY_DYE : Material.LIME_DYE)
                                                .setDisplayName(YELLOW.wrap("Baltop: "
                                                                + (acc.isBaltopHidden() ? "HIDDEN" : "VISIBLE")))
                                                .setLore(List.of(GRAY.wrap("Click to toggle baltop visibility"))),
                                                e -> {
                                                        acc.setBaltopHidden(!acc.isBaltopHidden());
                                                        acc.markDirty();
                                                        module.dataManager().upsertAccount(acc);
                                                        module.service().rebuildBaltop();
                                                        this.plugin.runTask(() -> this.show(this.plugin, player));
                                                })
                                .slots(38).build());

                list.add(MenuItem.builder()
                                .defaultState(NightItem.fromType(Material.EMERALD)
                                                .setDisplayName(GREEN.wrap("Exchange"))
                                                .setLore(List.of(GRAY.wrap("Open exchange menu"))),
                                                e -> {
                                                    if (player.hasPermission(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms.COMMAND_EXCHANGE)) {
                                                        module.openExchange(player);
                                                    }
                                                })
                                .slots(39).build());
                list.add(
                                MenuItem.builder()
                                                .defaultState(NightItem.fromType(Material.BARRIER)
                                                                .setDisplayName(GRAY.wrap("Close")),
                                                                e -> e.getViewer().closeMenu())
                                                .slots(40).build());
                list.add(
                                MenuItem.builder()
                                                .defaultState(
                                                                NightItem.fromType(Material.CHEST)
                                                                                .setDisplayName(AQUA.wrap("Bank"))
                                                                                .setLore(List.of(GRAY
                                                                                                .wrap("Open bank menu"),
                                                                                                GRAY.wrap("Selected: ")
                                                                                                                + WHITE.wrap(acc.selectedBankId() == null
                                                                                                                                ? "auto"
                                                                                                                                : acc.selectedBankId()
                                                                                                                                                .toString()))),
                                                                e -> module.openBank(player))
                                                .slots(41).build());
                list.add(MenuItem.builder()
                                .defaultState(
                                                NightItem.fromType(Material.BOOK).setDisplayName(ORANGE.wrap("History"))
                                                                .setLore(List.of(
                                                                                GRAY.wrap("Open transaction history"),
                                                                                DARK_GRAY.wrap("Shows your recent transactions"))),
                                                e -> {
                                                    if (player.hasPermission(su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms.COMMAND_HISTORY)) {
                                                        module.openHistory(player,
                                                                su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService.Filter.forOwner(player.getUniqueId()),
                                                                1);
                                                    }
                                                })
                                .slots(43).build());
        }

        @Override
        public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
        }

        @Override
        public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
        }
}
