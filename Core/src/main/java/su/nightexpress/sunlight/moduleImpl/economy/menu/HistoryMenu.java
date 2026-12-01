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
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.nightcore.util.NumberUtil;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class HistoryMenu extends AbstractMenu {

    private static final int PAGE_SIZE = 36;
    private final SunLightPlugin plugin;
    private final EconomyModule module;
    private final Map<UUID, UUID> targetByViewer = new ConcurrentHashMap<>();

    public HistoryMenu(SunLightPlugin plugin, EconomyModule module) {
        super(MenuType.GENERIC_9X6, ORANGE.wrap("Transaction History"));
        this.plugin = plugin;
        this.module = module;
    }

    public boolean open(Player viewer, UUID targetId, int page) {
        targetByViewer.put(viewer.getUniqueId(), targetId);
        boolean ok = this.show(this.plugin, viewer);
        // page selection best-effort: nightcore viewers track internally; users can
        // navigate via buttons
        return ok;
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
        targetByViewer.remove(context.getPlayer().getUniqueId());
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(45, 54).toArray());
        this.addNextPageButton(53);
        this.addPreviousPageButton(45);
    }

    @Override
    public void onPrepare(ViewerContext context, InventoryView view, Inventory inventory, List<MenuItem> list) {
        UUID targetId = targetByViewer.getOrDefault(context.getPlayer().getUniqueId(),
                context.getPlayer().getUniqueId());
        List<TransactionRecord> all = module.service().filterHistory(
                r -> targetId.toString().equals(r.sourceId()) || targetId.toString().equals(r.targetId())
                        || targetId.toString().equals(r.actorId()),
                null, null, null, null, null, null);
        all.sort(Comparator.comparingLong(TransactionRecord::timestamp).reversed());
        MenuViewer viewer = context.getViewer();
        viewer.setTotalPages(Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE));
        int from = (viewer.getCurrentPage() - 1) * PAGE_SIZE;
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        if (from < all.size()) {
            int to = Math.min(all.size(), from + PAGE_SIZE);
            for (int i = from; i < to; i++) {
                TransactionRecord r = all.get(i);
                Currency c = module.dataManager().getCurrency(r.currencyId());
                String gross = c == null ? NumberUtil.format(r.gross()) : c.format(r.gross());
                String net = c == null ? NumberUtil.format(r.net()) : c.format(r.net());
                List<String> lore = new ArrayList<>();
                lore.add(GRAY.wrap("Type: ") + WHITE.wrap(r.type().name()));
                lore.add(GRAY.wrap("When: ") + WHITE.wrap(fmt.format(new Date(r.timestamp()))));
                lore.add(GRAY.wrap("Gross: ") + YELLOW.wrap(gross));
                lore.add(GRAY.wrap("Fee/Tax: ") + RED.wrap(NumberUtil.format(r.fee() + r.tax())));
                lore.add(GRAY.wrap("Net: ") + GREEN.wrap(net));
                lore.add(GRAY.wrap("Status: ") + WHITE.wrap(r.status()));
                if (r.reason() != null && !r.reason().isBlank())
                    lore.add(GRAY.wrap("Reason: ") + DARK_GRAY.wrap(r.reason()));
                NightItem item = NightItem.fromType(Material.PAPER).setDisplayName(ORANGE.wrap("#" + r.id()))
                        .setLore(lore);
                list.add(MenuItem.builder().defaultState(item, e -> {
                }).slots(i - from).build());
            }
        } else {
            list.add(MenuItem.builder()
                    .defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(RED.wrap("No transactions")),
                            e -> {
                            })
                    .slots(22).build());
        }
        NightItem close = NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close"));
        list.add(MenuItem.builder().defaultState(close, e -> e.getViewer().closeMenu()).slots(49).build());
    }

    @Override
    public void onReady(ViewerContext context, InventoryView view, Inventory inventory) {
    }

    @Override
    public void onRender(ViewerContext context, InventoryView view, Inventory inventory) {
    }
}