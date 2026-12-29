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

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import java.util.Locale;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class ExchangeMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;
    private final Map<UUID, String> fromByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, String> toByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> returnToWalletByViewer = new ConcurrentHashMap<>();

    public ExchangeMenu(final SunLightPlugin plugin, final EconomyModule module) {
        super(MenuType.GENERIC_9X5, LIGHT_PURPLE.wrap("Exchange"));
        this.plugin = plugin;
        this.module = module;
        this.load(plugin);
    }

    public boolean open(final Player player) {
        return this.open(player, null, false);
    }

    public boolean open(final Player player, final Currency from, final boolean returnToWallet) {
        final UUID id = player.getUniqueId();
        this.fromByViewer.remove(id);
        this.toByViewer.remove(id);
        if (from != null) {
            this.fromByViewer.put(id, from.id());
        }
        if (returnToWallet) {
            this.returnToWalletByViewer.put(id, Boolean.TRUE);
        } else {
            this.returnToWalletByViewer.remove(id);
        }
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
        final UUID id = context.getPlayer().getUniqueId();
        fromByViewer.remove(id);
        toByViewer.remove(id);
        final boolean returnToWallet = Boolean.TRUE.equals(this.returnToWalletByViewer.remove(id));
        if (returnToWallet && event.getReason() == InventoryCloseEvent.Reason.PLAYER) {
            this.plugin.runTask(() -> this.module.openWallet(context.getPlayer()));
        }
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(36, 45).toArray());
    }

    @Override
    public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
            final List<MenuItem> list) {
        final Player player = context.getPlayer();
        final UUID vid = player.getUniqueId();
        final String fromId = fromByViewer.get(vid);
        final String toId = toByViewer.get(vid);
        final Currency from = fromId == null ? null : module.dataManager().getCurrency(fromId);
        final Currency to = toId == null ? null : module.dataManager().getCurrency(toId);

        final List<String> infoLore = new ArrayList<>();
        infoLore.add(GRAY.wrap("From: ") + WHITE.wrap(from == null ? "select" : from.displayName()));
        infoLore.add(GRAY.wrap("To: ") + WHITE.wrap(to == null ? "select" : to.displayName()));
        if (from != null && to != null) {
            final BigDecimal divisor = to.exchangeRate() == null || to.exchangeRate().compareTo(new BigDecimal("0.0000001")) < 0
                    ? new BigDecimal("0.0000001") : to.exchangeRate();
            final BigDecimal rate = from.exchangeRate().divide(divisor, 8, java.math.RoundingMode.HALF_UP);
            infoLore.add(GRAY.wrap("Rate: ") + WHITE
                    .wrap("1 " + from.id() + " = " + String.format(Locale.US, "%.6f", rate) + " " + to.id()));
        }
        infoLore.add("");
        infoLore.add(YELLOW.wrap("Left-click currency: set FROM"));
        infoLore.add(YELLOW.wrap("Right-click currency: set TO"));
        infoLore.add(YELLOW.wrap("Click confirm to enter amount"));
        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.COMPASS)
                .setDisplayName(LIGHT_PURPLE.wrap("Exchange Setup")).setLore(infoLore), e -> {
                }).slots(4).build());

        final List<Currency> currencies = module.dataManager().getCurrencies().values().stream()
                .filter(Currency::isUsable).filter(Currency::isExchangeAllowed)
                .sorted(Comparator.comparing(Currency::id)).toList();
        int slot = 9;
        for (final Currency c : currencies) {
            if (slot >= 36)
                break;
            final boolean isFrom = from != null && from.id().equalsIgnoreCase(c.id());
            final boolean isTo = to != null && to.id().equalsIgnoreCase(c.id());
            final List<String> lore = new ArrayList<>();
            lore.add(GRAY.wrap("Rate: ") + WHITE.wrap(String.valueOf(c.exchangeRate())));
            lore.add(GRAY.wrap("Spread: ") + WHITE.wrap(c.exchangeSpreadPercent() + "%"));
            if (isFrom)
                lore.add(GREEN.wrap("Selected as FROM"));
            if (isTo)
                lore.add(AQUA.wrap("Selected as TO"));
            lore.add("");
            lore.add(YELLOW.wrap("Left-click: set FROM"));
            lore.add(YELLOW.wrap("Right-click: set TO"));
            final Material mat = isFrom ? Material.LIME_DYE : isTo ? Material.LIGHT_BLUE_DYE : Material.EMERALD;
            list.add(MenuItem.builder()
                    .defaultState(NightItem.fromType(mat).setDisplayName(LIGHT_PURPLE.wrap(c.displayName())).setLore(lore),
                            e -> {
                                if (e.getEvent().isRightClick())
                                    toByViewer.put(vid, c.id());
                                else
                                    fromByViewer.put(vid, c.id());
                                this.plugin.runTask(() -> this.show(this.plugin, player));
                            })
                    .slots(slot++).build());
        }

        if (currencies.isEmpty()) {
            list.add(MenuItem.builder()
                    .defaultState(
                            NightItem.fromType(Material.BARRIER).setDisplayName(RED.wrap("No exchangeable currencies")),
                            e -> {
                            })
                    .slots(22).build());
        }

        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.ANVIL).setDisplayName(GREEN.wrap("Confirm Exchange"))
                        .setLore(List.of(GRAY.wrap("Click to enter amount and exchange"))), e -> {
                            final Currency f = fromByViewer.get(vid) == null ? null
                                    : module.dataManager().getCurrency(fromByViewer.get(vid));
                            final Currency t = toByViewer.get(vid) == null ? null
                                    : module.dataManager().getCurrency(toByViewer.get(vid));
                            if (f == null || t == null) {
                                module.sendPrefixed(EconomyLang.ERROR_SELECT_BOTH_CURRENCIES, player);
                                return;
                            }
                            if (f.id().equalsIgnoreCase(t.id())) {
                                module.sendPrefixed(EconomyLang.ERROR_SELECT_DIFFERENT_CURRENCIES, player);
                                return;
                            }
                            module.openExchangeAmountDialog(player, f, t);
                        })
                .slots(40).build());

        list.add(
                MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap(Boolean.TRUE.equals(this.returnToWalletByViewer.get(vid)) ? "Back" : "Close")),
                        e -> {
                            if (Boolean.TRUE.equals(this.returnToWalletByViewer.remove(vid))) {
                                this.plugin.runTask(() -> this.module.openWallet(player));
                                e.getViewer().closeMenu();
                                return;
                            }
                            e.getViewer().closeMenu();
                        }).slots(44).build());
    }

    @Override
    public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }

    @Override
    public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }
}
