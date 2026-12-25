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
import su.nightexpress.nightcore.ui.inventory.viewer.MenuViewer;
import su.nightexpress.nightcore.ui.inventory.viewer.ViewerContext;
import su.nightexpress.nightcore.util.NumberUtil;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService.HistoryPage;
import su.nightexpress.sunlight.utils.Utils;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class HistoryMenu extends AbstractMenu {

    private static final int PAGE_SIZE = 45;

    private static String formatAmount(final java.math.BigDecimal amount) {
        if (amount == null) return "0";
        final java.math.BigDecimal stripped = amount.stripTrailingZeros();
        final java.math.BigDecimal v = stripped.scale() < 0 ? stripped.setScale(0) : stripped;
        return v.toPlainString();
    }

    private final SunLightPlugin plugin;
    private final EconomyModule module;
    private final Map<UUID, UUID> targetByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, String> currencyByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> bankByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> payerByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> receiverByViewer = new ConcurrentHashMap<>();

    public HistoryMenu(final SunLightPlugin plugin, final EconomyModule module) {
        super(MenuType.GENERIC_9X6, ORANGE.wrap("Transaction History"));
        this.plugin = plugin;
        this.module = module;
    }

    public boolean open(final Player viewer, final UUID targetId, final int page) {
        return open(viewer, targetId, page, null, null, null, false);
    }

    public boolean open(final Player viewer, final UUID targetId, final int page, final String currency,
            final UUID payer, final UUID receiver, final boolean isBank) {
        final UUID vid = viewer.getUniqueId();
        targetByViewer.put(vid, targetId == null ? vid : targetId);
        setFilter(currencyByViewer, vid, currency);
        setFilter(bankByViewer, vid, isBank);
        setUuidFilter(payerByViewer, vid, payer);
        setUuidFilter(receiverByViewer, vid, receiver);

        final boolean ok = this.show(this.plugin, viewer);
        if (ok) {
            final MenuViewer mv = this.getViewer(viewer);
            if (mv != null) {
                mv.setCurrentPage(Math.max(1, page));
            }
        }
        return ok;
    }

    private <T> void setFilter(final Map<UUID, T> map, final UUID id, final T value) {
        if (value == null) {
            map.remove(id);
        } else {
            map.put(id, value);
        }
    }

    private void setUuidFilter(final Map<UUID, UUID> map, final UUID id, final UUID value) {
        if (value == null) {
            map.remove(id);
        } else {
            map.put(id, value);
        }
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
        targetByViewer.remove(id);
        currencyByViewer.remove(id);
        bankByViewer.remove(id);
        payerByViewer.remove(id);
        receiverByViewer.remove(id);
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(45, 54).toArray());
        this.addNextPageButton(53);
        this.addPreviousPageButton(45);
    }

    @Override
    public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
            final List<MenuItem> list) {
        final Player player = context.getPlayer();
        final UUID vid = player.getUniqueId();
        final UUID targetId = targetByViewer.getOrDefault(vid, vid);
        final String currency = currencyByViewer.get(vid);
        final boolean isBank = bankByViewer.get(vid);
        final UUID payer = payerByViewer.get(vid);
        final UUID receiver = receiverByViewer.get(vid);

        final MenuViewer viewer = context.getViewer();
        final int requestedPage = Math.max(1, viewer.getCurrentPage());
        HistoryPage page = module.historyService().getPage(targetId, requestedPage, PAGE_SIZE, currency, payer,
                receiver, isBank);
        viewer.setTotalPages(page.pages());
        if (page.page() != requestedPage) {
            viewer.setCurrentPage(page.page());
        }

        final SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        int slot = 0;
        for (final TransactionRecord r : page.records()) {
            if (slot >= PAGE_SIZE) {
                break;
            }
            final Currency c = module.dataManager().getCurrency(r.currencyId());
            final String gross = c == null ? formatAmount(r.gross()) : c.format(r.gross());
            final String net = c == null ? formatAmount(r.net()) : c.format(r.net());
            final String feeTax = c == null ? formatAmount(r.fee().add(r.tax())) : c.format(r.fee().add(r.tax()));
            final List<String> lore = new ArrayList<>();
            lore.add(GRAY.wrap("Type: ") + WHITE.wrap(r.type().name()));
            lore.add(GRAY.wrap("When: ") + WHITE
                    .wrap(r.timestamp() == null ? "unknown" : fmt.format(new Date(r.timestamp().toEpochMilli()))));
            lore.add(GRAY.wrap("Currency: ") + WHITE.wrap(String.valueOf(r.currencyId())));
            lore.add(GRAY.wrap("Gross: ") + YELLOW.wrap(gross));
            lore.add(GRAY.wrap("Fee/Tax: ") + RED.wrap(feeTax));
            lore.add(GRAY.wrap("Net: ") + GREEN.wrap(net));
            lore.add(GRAY.wrap("Success: ") + WHITE.wrap(String.valueOf(r.success())));
            lore.add(GRAY.wrap("Source: ") + WHITE.wrap(String.valueOf(r.sourceName())));
            lore.add(GRAY.wrap("Target: ") + WHITE.wrap(String.valueOf(r.targetName())));
            if (r.reason() != null && !r.reason().isBlank()) {
                lore.add(GRAY.wrap("Reason: ") + DARK_GRAY.wrap(r.reason()));
            }
            final Material mat = r.success() ? Material.PAPER : Material.MAP;
            final NightItem item = NightItem.fromType(mat).setDisplayName(ORANGE.wrap("#" + r.id())).setLore(lore);
            final int fSlot = slot++;
            list.add(MenuItem.builder().defaultState(item, e -> {
            }).slots(fSlot).build());
        }

        if (page.isEmpty()) {
            list.add(MenuItem.builder().defaultState(
                    NightItem.fromType(Material.BARRIER).setDisplayName(RED.wrap("No transactions"))
                            .setLore(List.of(GRAY.wrap("No records match current filters."),
                                    GRAY.wrap("Try clearing filters or changing page."))),
                    e -> {
                    }).slots(22).build());
        }

        final List<String> infoLore = new ArrayList<>();
        infoLore.add(GRAY.wrap("Player: ") + WHITE.wrap(Utils.nameOf(targetId)));
        infoLore.add(GRAY.wrap("Page: ") + WHITE.wrap(page.page() + "/" + page.pages()));
        infoLore.add(GRAY.wrap("Total: ") + WHITE.wrap(String.valueOf(page.total())));
        infoLore.add(GRAY.wrap("Currency: ") + WHITE.wrap(currency == null ? "any" : currency));
        infoLore.add(GRAY.wrap("Payer: ") + WHITE.wrap(payer == null ? "any" : Utils.nameOf(payer)));
        infoLore.add(GRAY.wrap("Receiver: ") + WHITE.wrap(receiver == null ? "any" : Utils.nameOf(receiver)));
        infoLore.add("");
        infoLore.add(DARK_GRAY.wrap("/eco history --page N --currency X --bank --payer X --receiver X"));
        list.add(MenuItem.builder()
                .defaultState(
                        NightItem.fromType(Material.BOOK).setDisplayName(GOLD.wrap("Filters & Info")).setLore(infoLore),
                        e -> {
                        })
                .slots(49).build());

        final List<String> currencyIds = module.dataManager().getCurrencies().values().stream()
                .filter(Currency::isUsable)
                .map(Currency::id)
                .sorted()
                .toList();
        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.GOLD_NUGGET).setDisplayName(YELLOW.wrap("Currency Filter"))
                        .setLore(List.of(GRAY.wrap("Current: ") + WHITE.wrap(currency == null ? "any" : currency), "",
                                YELLOW.wrap("Click to cycle"))),
                        e -> {
                            final String cur = currencyByViewer.get(vid);
                            if (currencyIds.isEmpty()) {
                                return;
                            }
                            if (cur == null) {
                                currencyByViewer.put(vid, currencyIds.get(0));
                            } else {
                                final int idx = currencyIds.indexOf(cur);
                                if (idx < 0 || idx + 1 >= currencyIds.size()) {
                                    currencyByViewer.remove(vid);
                                } else {
                                    currencyByViewer.put(vid, currencyIds.get(idx + 1));
                                }
                            }
                            viewer.setCurrentPage(1);
                            this.plugin.runTask(() -> this.show(this.plugin, player));
                        })
                .slots(47).build());

        if (currency != null || payer != null || receiver != null) {
            list.add(MenuItem.builder()
                    .defaultState(NightItem.fromType(Material.WATER_BUCKET).setDisplayName(AQUA.wrap("Clear Filters"))
                            .setLore(List.of(GRAY.wrap("Click to clear all filters."))), e -> {
                                currencyByViewer.remove(vid);
                                bankByViewer.remove(vid);
                                payerByViewer.remove(vid);
                                receiverByViewer.remove(vid);
                                viewer.setCurrentPage(1);
                                this.plugin.runTask(() -> this.show(this.plugin, player));
                            })
                    .slots(48).build());
        }

        list.add(
                MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close")),
                        e -> e.getViewer().closeMenu()).slots(50).build());
    }

    @Override
    public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }

    @Override
    public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }
}
