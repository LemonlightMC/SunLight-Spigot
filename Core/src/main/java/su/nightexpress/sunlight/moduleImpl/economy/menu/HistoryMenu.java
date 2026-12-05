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
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class HistoryMenu extends AbstractMenu {

    private static final int PAGE_SIZE = 45;

    private final SunLightPlugin plugin;
    private final EconomyModule module;
    private final Map<UUID, UUID> targetByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, String> currencyByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, String> bankByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, String> payerByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, String> receiverByViewer = new ConcurrentHashMap<>();

    public HistoryMenu(SunLightPlugin plugin, EconomyModule module) {
        super(MenuType.GENERIC_9X6, ORANGE.wrap("Transaction History"));
        this.plugin = plugin;
        this.module = module;
    }

    public boolean open(Player viewer, UUID targetId, int page) {
        return open(viewer, targetId, page, null, null, null, null);
    }

    public boolean open(Player viewer, UUID targetId, int page, String currency, String bank, String payer, String receiver) {
        UUID vid = viewer.getUniqueId();
        targetByViewer.put(vid, targetId);
        setFilter(currencyByViewer, vid, currency);
        setFilter(bankByViewer, vid, bank);
        setFilter(payerByViewer, vid, payer);
        setFilter(receiverByViewer, vid, receiver);
        boolean ok = this.show(this.plugin, viewer);
        if (ok) {
            MenuViewer mv = this.getViewer(viewer);
            if (mv != null) mv.setCurrentPage(Math.max(1, page));
        }
        return ok;
    }

    private void setFilter(Map<UUID, String> map, UUID id, String value) {
        if (value == null || value.isBlank()) map.remove(id);
        else map.put(id, value);
    }

    @Override public void registerActions() {}
    @Override public void registerConditions() {}
    @Override protected void onLoad(FileConfig config) {}
    @Override protected void onClick(ViewerContext context, InventoryClickEvent event) {}
    @Override protected void onDrag(ViewerContext context, InventoryDragEvent event) {}

    @Override
    protected void onClose(ViewerContext context, InventoryCloseEvent event) {
        UUID id = context.getPlayer().getUniqueId();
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
    public void onPrepare(ViewerContext context, InventoryView view, Inventory inventory, List<MenuItem> list) {
        Player player = context.getPlayer();
        UUID vid = player.getUniqueId();
        UUID targetId = targetByViewer.getOrDefault(vid, vid);
        String currency = currencyByViewer.get(vid);
        String bank = bankByViewer.get(vid);
        String payer = payerByViewer.get(vid);
        String receiver = receiverByViewer.get(vid);

        MenuViewer viewer = context.getViewer();
        int page = Math.max(1, viewer.getCurrentPage());
        EconomyService.HistoryPage hp = module.service().historyPage(targetId, page, PAGE_SIZE, currency, bank, payer, receiver);
        int pages = Math.max(1, hp.pages());
        viewer.setTotalPages(pages);
        if (viewer.getCurrentPage() > pages) {
            viewer.setCurrentPage(pages);
            hp = module.service().historyPage(targetId, pages, PAGE_SIZE, currency, bank, payer, receiver);
        }

        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        int slot = 0;
        for (TransactionRecord r : hp.records()) {
            if (slot >= PAGE_SIZE) break;
            Currency c = module.dataManager().getCurrency(r.currencyId());
            String gross = c == null ? NumberUtil.format(r.gross()) : c.format(r.gross());
            String net = c == null ? NumberUtil.format(r.net()) : c.format(r.net());
            String feeTax = NumberUtil.format(r.fee() + r.tax());
            List<String> lore = new ArrayList<>();
            lore.add(GRAY.wrap("Type: ") + WHITE.wrap(r.type().name()));
            lore.add(GRAY.wrap("When: ") + WHITE.wrap(fmt.format(new Date(r.timestamp()))));
            lore.add(GRAY.wrap("Currency: ") + WHITE.wrap(r.currencyId()));
            lore.add(GRAY.wrap("Gross: ") + YELLOW.wrap(gross));
            lore.add(GRAY.wrap("Fee/Tax: ") + RED.wrap(feeTax));
            lore.add(GRAY.wrap("Net: ") + GREEN.wrap(net));
            lore.add(GRAY.wrap("Status: ") + WHITE.wrap(r.status()));
            lore.add(GRAY.wrap("Actor: ") + WHITE.wrap(String.valueOf(r.actorName())));
            lore.add(GRAY.wrap("Source: ") + WHITE.wrap(String.valueOf(r.sourceId())));
            lore.add(GRAY.wrap("Target: ") + WHITE.wrap(String.valueOf(r.targetId())));
            if (r.reason() != null && !r.reason().isBlank()) lore.add(GRAY.wrap("Reason: ") + DARK_GRAY.wrap(r.reason()));
            Material mat = "OK".equalsIgnoreCase(r.status()) ? Material.PAPER : Material.MAP;
            NightItem item = NightItem.fromType(mat).setDisplayName(ORANGE.wrap("#" + r.id())).setLore(lore);
            int fSlot = slot++;
            list.add(MenuItem.builder().defaultState(item, e -> {}).slots(fSlot).build());
        }

        if (hp.records().isEmpty()) {
            list.add(MenuItem.builder().defaultState(
                    NightItem.fromType(Material.BARRIER).setDisplayName(RED.wrap("No transactions"))
                            .setLore(List.of(GRAY.wrap("No records match current filters."), GRAY.wrap("Try clearing filters or changing page."))),
                    e -> {}).slots(22).build());
        }

        // Filter info
        List<String> infoLore = new ArrayList<>();
        infoLore.add(GRAY.wrap("Player: ") + WHITE.wrap(module.service().nameOf(targetId)));
        infoLore.add(GRAY.wrap("Page: ") + WHITE.wrap(hp.page() + "/" + hp.pages()));
        infoLore.add(GRAY.wrap("Total: ") + WHITE.wrap(String.valueOf(hp.total())));
        infoLore.add(GRAY.wrap("Currency: ") + WHITE.wrap(currency == null ? "any" : currency));
        infoLore.add(GRAY.wrap("Bank: ") + WHITE.wrap(bank == null ? "any" : bank));
        infoLore.add(GRAY.wrap("Payer: ") + WHITE.wrap(payer == null ? "any" : payer));
        infoLore.add(GRAY.wrap("Receiver: ") + WHITE.wrap(receiver == null ? "any" : receiver));
        infoLore.add("");
        infoLore.add(DARK_GRAY.wrap("/eco history --page N --currency X --bank X --payer X --receiver X"));
        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BOOK).setDisplayName(GOLD.wrap("Filters & Info")).setLore(infoLore), e -> {}).slots(49).build());

        // Currency cycle filter
        List<String> currencyIds = module.dataManager().getCurrencies().values().stream().filter(Currency::isUsable).map(Currency::getId).sorted().toList();
        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.GOLD_NUGGET).setDisplayName(YELLOW.wrap("Currency Filter"))
                .setLore(List.of(GRAY.wrap("Current: ") + WHITE.wrap(currency == null ? "any" : currency), "", YELLOW.wrap("Click to cycle"))), e -> {
            String cur = currencyByViewer.get(vid);
            if (currencyIds.isEmpty()) return;
            if (cur == null) currencyByViewer.put(vid, currencyIds.get(0));
            else {
                int idx = currencyIds.indexOf(cur);
                if (idx < 0 || idx + 1 >= currencyIds.size()) currencyByViewer.remove(vid);
                else currencyByViewer.put(vid, currencyIds.get(idx + 1));
            }
            viewer.setCurrentPage(1);
            this.plugin.runTask(() -> this.show(this.plugin, player));
        }).slots(47).build());

        // Clear filters
        if (currency != null || bank != null || payer != null || receiver != null) {
            list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.WATER_BUCKET).setDisplayName(AQUA.wrap("Clear Filters")).setLore(List.of(GRAY.wrap("Click to clear all filters."))), e -> {
                currencyByViewer.remove(vid);
                bankByViewer.remove(vid);
                payerByViewer.remove(vid);
                receiverByViewer.remove(vid);
                viewer.setCurrentPage(1);
                this.plugin.runTask(() -> this.show(this.plugin, player));
            }).slots(48).build());
        }

        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close")), e -> e.getViewer().closeMenu()).slots(50).build());
    }

    @Override public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {}
    @Override public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {}
}
