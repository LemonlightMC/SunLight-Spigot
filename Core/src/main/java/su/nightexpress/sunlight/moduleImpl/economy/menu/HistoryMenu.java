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
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;
import su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService;
import su.nightexpress.sunlight.utils.Utils;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class HistoryMenu extends AbstractMenu {

    private static final int PAGE_SIZE = 45;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final SunLightPlugin plugin;
    private final EconomyModule module;

    private final Map<UUID, Integer> pageByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> ownerByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, String> currencyByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, TransactionType> typeByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> fromByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> toByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> bankOnlyByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, Long> fromTsByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, Long> toTsByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> returnToWalletByViewer = new ConcurrentHashMap<>();

    public HistoryMenu(final SunLightPlugin plugin, final EconomyModule module) {
        super(MenuType.GENERIC_9X6, GOLD.wrap("Transaction History"));
        this.plugin = plugin;
        this.module = module;
        this.load(plugin);
    }

    public boolean open(final Player viewer, final HistoryService.Filter filter, final int page) {
        return this.open(viewer, filter, page, false);
    }

    public boolean open(final Player viewer, final HistoryService.Filter filter, final int page, final boolean returnToWallet) {
        final UUID viewerId = viewer.getUniqueId();
        final UUID owner = filter == null || filter.owner() == null ? viewerId : filter.owner();
        this.ownerByViewer.put(viewerId, owner);
        setOrRemove(this.pageByViewer, viewerId, filter == null ? null : filter.page());
        setOrRemove(this.currencyByViewer, viewerId, filter == null ? null : filter.currencyId());
        setOrRemove(this.typeByViewer, viewerId, filter == null ? null : filter.type());
        setOrRemove(this.fromByViewer, viewerId, filter == null ? null : filter.fromId());
        setOrRemove(this.toByViewer, viewerId, filter == null ? null : filter.toId());
        setOrRemove(this.bankOnlyByViewer, viewerId, filter != null && filter.bankOnly() ? Boolean.TRUE : null);
        setOrRemove(this.fromTsByViewer, viewerId, filter == null ? null : filter.fromTs());
        setOrRemove(this.toTsByViewer, viewerId, filter == null ? null : filter.toTs());
        if (returnToWallet) this.returnToWalletByViewer.put(viewerId, Boolean.TRUE); else this.returnToWalletByViewer.remove(viewerId);

        final boolean ok = this.show(this.plugin, viewer);
        if (ok) {
            final MenuViewer menuViewer = this.getViewer(viewer);
            if (menuViewer != null) {
                menuViewer.setCurrentPage(Math.max(1, page));
            }
        }
        return ok;
    }

    private static <T> void setOrRemove(final Map<UUID, T> map, final UUID id, final T value) {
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
        this.ownerByViewer.remove(id);
        this.currencyByViewer.remove(id);
        this.typeByViewer.remove(id);
        this.fromByViewer.remove(id);
        this.toByViewer.remove(id);
        this.bankOnlyByViewer.remove(id);
        this.fromTsByViewer.remove(id);
        this.toTsByViewer.remove(id);
        final boolean returnToWallet = Boolean.TRUE.equals(this.returnToWalletByViewer.remove(id));
        if (returnToWallet && event.getReason() == InventoryCloseEvent.Reason.PLAYER) {
            this.plugin.runTask(() -> this.module.openWallet(context.getPlayer()));
        }
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(45, 54).toArray());
        this.addPreviousPageButton(45);
        this.addNextPageButton(52);
    }

    @Override
    public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
            final List<MenuItem> list) {
        final Player player = context.getPlayer();
        final UUID viewerId = player.getUniqueId();
        final UUID ownerId = this.ownerByViewer.getOrDefault(viewerId, viewerId);

        final int pageId = this.pageByViewer.get(viewerId);
        final String currencyFilter = this.currencyByViewer.get(viewerId);
        final TransactionType typeFilter = this.typeByViewer.get(viewerId);
        final UUID fromFilter = this.fromByViewer.get(viewerId);
        final UUID toFilter = this.toByViewer.get(viewerId);
        final boolean bankOnly = Boolean.TRUE.equals(this.bankOnlyByViewer.get(viewerId));
        final Long fromTs = this.fromTsByViewer.get(viewerId);
        final Long toTs = this.toTsByViewer.get(viewerId);

        final HistoryService.Filter filter = new HistoryService.Filter(pageId,
                ownerId, currencyFilter, fromFilter, toFilter, typeFilter, bankOnly, fromTs, toTs);

        final MenuViewer viewer = context.getViewer();
        final int requestedPage = Math.max(1, viewer.getCurrentPage());
        final HistoryService.Page page = this.module.historyService().query(filter, requestedPage, PAGE_SIZE);
        viewer.setTotalPages(page.pageCount());
        if (page.page() != requestedPage) {
            viewer.setCurrentPage(page.page());
        }

        int slot = 0;
        for (final TransactionRecord record : page.records()) {
            if (slot >= PAGE_SIZE) {
                break;
            }
            list.add(this.buildRecordItem(record, ownerId, slot++));
        }

        if (page.isEmpty()) {
            list.add(MenuItem.builder().defaultState(
                    NightItem.fromType(Material.BARRIER)
                            .setDisplayName(RED.wrap("No transactions found"))
                            .setLore(List.of(
                                    GRAY.wrap("Nothing matches the current filters."),
                                    DARK_GRAY.wrap("Try clearing filters or changing the page."))),
                    e -> {
                    }).slots(22).build());
        }

        list.add(this.buildInfoItem(ownerId, page, currencyFilter, typeFilter, fromFilter, toFilter, bankOnly, fromTs,
                toTs));
        list.add(this.buildCurrencyFilterItem(viewer, viewerId, currencyFilter));
        list.add(this.buildTypeFilterItem(viewer, viewerId, typeFilter));
        list.add(this.buildBankFilterItem(viewer, viewerId, bankOnly));
        list.add(this.buildDateFilterItem(viewer, viewerId, fromTs, toTs));

        if (currencyFilter != null || typeFilter != null || fromFilter != null || toFilter != null || bankOnly
                || fromTs != null || toTs != null) {
            list.add(MenuItem.builder()
                    .defaultState(NightItem.fromType(Material.WATER_BUCKET)
                            .setDisplayName(YELLOW.wrap("Clear Filters"))
                            .setLore(List.of(GRAY.wrap("Click to reset all filters."))), e -> {
                                this.currencyByViewer.remove(viewerId);
                                this.typeByViewer.remove(viewerId);
                                this.fromByViewer.remove(viewerId);
                                this.toByViewer.remove(viewerId);
                                this.bankOnlyByViewer.remove(viewerId);
                                this.fromTsByViewer.remove(viewerId);
                                this.toTsByViewer.remove(viewerId);
                                viewer.setCurrentPage(1);
                                this.plugin.runTask(() -> this.show(this.plugin, player));
                            })
                    .slots(50).build());
        }

        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.BARRIER)
                        .setDisplayName(RED.wrap(Boolean.TRUE.equals(this.returnToWalletByViewer.get(viewerId)) ? "Back" : "Close")),
                        e -> {
                            if (Boolean.TRUE.equals(this.returnToWalletByViewer.remove(viewerId))) {
                                this.plugin.runTask(() -> this.module.openWallet(player));
                                e.getViewer().closeMenu();
                                return;
                            }
                            e.getViewer().closeMenu();
                        })
                .slots(53).build());
    }

    private MenuItem buildRecordItem(final TransactionRecord record, final UUID ownerId, final int slot) {
        final Currency currency = this.module.dataManager().getCurrency(record.currencyId());
        final String currencyName = currency == null ? safe(record.currencyId()) : (currency.displayName().isBlank() ? currency.name() : currency.displayName());
        final String gross = currency == null ? formatAmount(record.gross()) : currency.format(record.gross());
        final String net = currency == null ? formatAmount(record.net()) : currency.format(record.net());
        final String fee = currency == null ? formatAmount(record.fee()) : currency.format(record.fee());
        final String tax = currency == null ? formatAmount(record.tax()) : currency.format(record.tax());
        final String amount = gross;

        final boolean outgoing = ownerId != null && ownerId.equals(record.fromId());
        final boolean incoming = ownerId != null && ownerId.equals(record.toId());
        final Material material = materialFor(record.type(), incoming, outgoing);

        final String direction;
        if (incoming && outgoing) {
            direction = YELLOW.wrap("Self");
        } else if (incoming) {
            direction = GREEN.wrap("Incoming");
        } else if (outgoing) {
            direction = RED.wrap("Outgoing");
        } else {
            direction = GRAY.wrap("Related");
        }

        final List<String> lore = new ArrayList<>();
        lore.add(GRAY.wrap("Direction: ") + direction);
        lore.add(GRAY.wrap("Type: ") + WHITE.wrap(displayType(record.type())));
        lore.add(GRAY.wrap("Time: ")
                + WHITE.wrap(record.timestamp() == null ? "unknown" : TIME_FORMAT.format(record.timestamp())));

        final String fromName = displayPartyName(record.fromName());
        final String toName = displayPartyName(record.toName());
        if (fromName != null) {
            lore.add(GRAY.wrap("From: ") + AQUA.wrap(fromName));
        }
        if (fromName != null && toName != null) {
            lore.add("");
        }
        if (toName != null) {
            lore.add(GRAY.wrap("To: ") + AQUA.wrap(toName));
        }

        lore.add("");
        lore.add(GRAY.wrap("Gross: ") + YELLOW.wrap(gross) + DARK_GRAY.wrap(" " + currencyName));
        lore.add(GRAY.wrap("Fee: ") + RED.wrap(fee) + DARK_GRAY.wrap(" | Tax: ") + RED.wrap(tax));
        lore.add(GRAY.wrap("Net: ") + GREEN.wrap(net) + DARK_GRAY.wrap(" " + currencyName));
        if (record.note() != null && !record.note().isBlank()) {
            lore.add("");
            lore.add(GRAY.wrap("Note: ") + DARK_GRAY.wrap(record.note()));
        }

        final String title = (incoming ? GREEN : outgoing ? ORANGE : YELLOW)
                .wrap(buildRecordTitle(record, currency, amount, net, incoming, outgoing));
        final NightItem item = NightItem.fromType(material)
                .setDisplayName(title)
                .setLore(lore);

        return MenuItem.builder().defaultState(item, e -> {
        }).slots(slot).build();
    }

    private MenuItem buildInfoItem(final UUID ownerId, final HistoryService.Page page,
            final String currency, final TransactionType type, final UUID fromId, final UUID toId,
            final boolean bankOnly,
            final Long fromTs, final Long toTs) {
        final List<String> lore = new ArrayList<>();
        lore.add(GRAY.wrap("Owner: ") + WHITE.wrap(Utils.nameOf(ownerId)));
        lore.add(GRAY.wrap("Page: ") + WHITE.wrap(page.page() + "/" + page.pageCount()));
        lore.add(GRAY.wrap("Total: ") + WHITE.wrap(String.valueOf(page.recordCount())));
        lore.add("");
        lore.add(GRAY.wrap("Currency: ") + WHITE.wrap(currency == null ? "Any" : currency));
        lore.add(GRAY.wrap("Type: ") + WHITE.wrap(type == null ? "Any" : type.name()));
        lore.add(GRAY.wrap("From: ") + WHITE.wrap(fromId == null ? "Any" : Utils.nameOf(fromId)));
        lore.add(GRAY.wrap("To: ") + WHITE.wrap(toId == null ? "Any" : Utils.nameOf(toId)));
        lore.add(GRAY.wrap("Bank only: ") + WHITE.wrap(bankOnly ? "Yes" : "No"));
        lore.add(GRAY.wrap("Date range: ") + WHITE.wrap(formatDateRange(fromTs, toTs)));
        lore.add("");
        lore.add(DARK_GRAY.wrap("Command: /transactions [player] [page:<n>]"));
        lore.add(DARK_GRAY.wrap("currency:<id> type:<type> bank:true since:<yyyy-MM-dd> until:<yyyy-MM-dd>"));

        return MenuItem.builder().defaultState(
                NightItem.fromType(Material.BOOK).setDisplayName(GOLD.wrap("History Overview")).setLore(lore),
                e -> {
                }).slots(51).build();
    }

    private MenuItem buildDateFilterItem(final MenuViewer viewer, final UUID viewerId, final Long fromTs,
            final Long toTs) {
        final String current = formatDateRange(fromTs, toTs);
        return MenuItem.builder().defaultState(
                NightItem.fromType(Material.CLOCK)
                        .setDisplayName(YELLOW.wrap("Date Range"))
                        .setLore(List.of(
                                GRAY.wrap("Current: ") + WHITE.wrap(current),
                                "",
                                YELLOW.wrap("Left-click: cycle preset (All/Today/7d/30d/90d)"),
                                YELLOW.wrap("Right-click: clear"),
                                DARK_GRAY.wrap("For custom range use /transactions since:... until:..."))),
                e -> {
                    if (e.getEvent().isRightClick()) {
                        this.fromTsByViewer.remove(viewerId);
                        this.toTsByViewer.remove(viewerId);
                    } else {
                        this.cycleDatePreset(viewerId, fromTs, toTs);
                    }
                    viewer.setCurrentPage(1);
                    this.plugin.runTask(() -> this.show(this.plugin, e.getViewer().getPlayer()));
                }).slots(48).build();
    }

    private void cycleDatePreset(final UUID viewerId, final Long fromTs, final Long toTs) {
        final long now = System.currentTimeMillis();
        final long day = 24L * 60L * 60L * 1000L;
        // Presets by duration (fromTs relative to now); null/null = all
        final Long currentDuration = (fromTs == null || toTs == null) ? null : (toTs - fromTs);
        // Determine next preset
        final int next;
        if (fromTs == null && toTs == null)
            next = 1; // -> today
        else if (isSameDayRange(fromTs, toTs, now))
            next = 2; // today -> 7d
        else if (isApproxDuration(fromTs, toTs, now, 7L * day))
            next = 3; // 7d -> 30d
        else if (isApproxDuration(fromTs, toTs, now, 30L * day))
            next = 4; // 30d -> 90d
        else
            next = 0; // -> all

        switch (next) {
            case 1 -> {
                final java.time.ZoneId zone = java.time.ZoneId.systemDefault();
                final long start = java.time.LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli();
                final long end = java.time.LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                        - 1L;
                this.fromTsByViewer.put(viewerId, start);
                this.toTsByViewer.put(viewerId, end);
            }
            case 2 -> {
                this.fromTsByViewer.put(viewerId, now - 7L * day);
                this.toTsByViewer.put(viewerId, now);
            }
            case 3 -> {
                this.fromTsByViewer.put(viewerId, now - 30L * day);
                this.toTsByViewer.put(viewerId, now);
            }
            case 4 -> {
                this.fromTsByViewer.put(viewerId, now - 90L * day);
                this.toTsByViewer.put(viewerId, now);
            }
            default -> {
                this.fromTsByViewer.remove(viewerId);
                this.toTsByViewer.remove(viewerId);
            }
        }
    }

    private static boolean isSameDayRange(final Long fromTs, final Long toTs, final long now) {
        if (fromTs == null || toTs == null)
            return false;
        final java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        final long start = java.time.LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli();
        final long end = java.time.LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L;
        return Math.abs(fromTs - start) < 1000L && Math.abs(toTs - end) < 1000L;
    }

    private static boolean isApproxDuration(final Long fromTs, final Long toTs, final long now, final long duration) {
        if (fromTs == null || toTs == null)
            return false;
        return Math.abs((toTs - fromTs) - duration) < 60_000L && Math.abs(toTs - now) < 120_000L;
    }

    private static String formatDateRange(final Long fromTs, final Long toTs) {
        if (fromTs == null && toTs == null)
            return "Any";
        final java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                .withZone(java.time.ZoneId.systemDefault());
        final String from = fromTs == null ? "..." : fmt.format(java.time.Instant.ofEpochMilli(fromTs));
        final String to = toTs == null ? "..." : fmt.format(java.time.Instant.ofEpochMilli(toTs));
        return from + " -> " + to;
    }

    private MenuItem buildCurrencyFilterItem(final MenuViewer viewer, final UUID viewerId, final String current) {
        final List<String> currencyIds = this.module.dataManager().getCurrencies().values().stream()
                .filter(Currency::isUsable)
                .map(Currency::id)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();

        return MenuItem.builder().defaultState(
                NightItem.fromType(Material.GOLD_INGOT)
                        .setDisplayName(YELLOW.wrap("Currency Filter"))
                        .setLore(List.of(
                                GRAY.wrap("Current: ") + WHITE.wrap(current == null ? "Any" : current),
                                "",
                                YELLOW.wrap("Left-click: next currency"),
                                YELLOW.wrap("Right-click: clear"))),
                e -> {
                    if (e.getEvent().isRightClick()) {
                        this.currencyByViewer.remove(viewerId);
                    } else {
                        this.cycleValue(this.currencyByViewer, viewerId, current, currencyIds);
                    }
                    viewer.setCurrentPage(1);
                    this.plugin.runTask(() -> this.show(this.plugin, e.getViewer().getPlayer()));
                }).slots(46).build();
    }

    private MenuItem buildTypeFilterItem(final MenuViewer viewer, final UUID viewerId, final TransactionType current) {
        final List<TransactionType> types = List.of(TransactionType.values());
        return MenuItem.builder().defaultState(
                NightItem.fromType(Material.COMPASS)
                        .setDisplayName(YELLOW.wrap("Type Filter"))
                        .setLore(List.of(
                                GRAY.wrap("Current: ") + WHITE.wrap(current == null ? "Any" : current.name()),
                                "",
                                YELLOW.wrap("Left-click: next type"),
                                YELLOW.wrap("Right-click: clear"))),
                e -> {
                    if (e.getEvent().isRightClick()) {
                        this.typeByViewer.remove(viewerId);
                    } else {
                        this.cycleValue(this.typeByViewer, viewerId, current, types);
                    }
                    viewer.setCurrentPage(1);
                    this.plugin.runTask(() -> this.show(this.plugin, e.getViewer().getPlayer()));
                }).slots(47).build();
    }

    private MenuItem buildBankFilterItem(final MenuViewer viewer, final UUID viewerId, final boolean bankOnly) {
        return MenuItem.builder().defaultState(
                NightItem.fromType(bankOnly ? Material.CHEST_MINECART : Material.CHEST)
                        .setDisplayName(GREEN.wrap("Bank Transactions"))
                        .setLore(List.of(
                                GRAY.wrap("Current: ") + WHITE.wrap(bankOnly ? "Bank only" : "All"),
                                "",
                                GREEN.wrap("Click to toggle"))),
                e -> {
                    if (bankOnly) {
                        this.bankOnlyByViewer.remove(viewerId);
                    } else {
                        this.bankOnlyByViewer.put(viewerId, Boolean.TRUE);
                    }
                    viewer.setCurrentPage(1);
                    this.plugin.runTask(() -> this.show(this.plugin, e.getViewer().getPlayer()));
                }).slots(49).build();
    }

    private <T> void cycleValue(final Map<UUID, T> map, final UUID viewerId, final T current, final List<T> values) {
        if (values.isEmpty()) {
            map.remove(viewerId);
            return;
        }
        if (current == null) {
            map.put(viewerId, values.get(0));
            return;
        }
        final int index = values.indexOf(current);
        if (index < 0 || index + 1 >= values.size()) {
            map.remove(viewerId);
        } else {
            map.put(viewerId, values.get(index + 1));
        }
    }

    private static String displayType(final TransactionType type) {
        return type == null ? "Other" : prettify(type.name());
    }

    private static String displayPartyName(final String value) {
        if (value == null) return null;
        final String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.equals("-")) return null;
        if (trimmed.equalsIgnoreCase("server") || trimmed.equalsIgnoreCase("console")) return null;
        return trimmed;
    }

    private static String buildRecordTitle(final TransactionRecord record, final Currency currency, final String gross,
            final String net, final boolean incoming, final boolean outgoing) {
        final TransactionType type = record.type();
        final String typeName = displayType(type);
        final String amount = gross;
        final String other = incoming ? displayPartyName(record.fromName()) : displayPartyName(record.toName());

        if (type == null) {
            return typeName + " " + amount;
        }

        return switch (type) {
            case PAY -> {
                if (incoming && other != null) yield "Pay from " + other + " " + amount;
                if (outgoing && other != null) yield "Pay " + other + " " + amount;
                yield "Pay " + amount;
            }
            case ADMIN_GIVE -> "Admin Give: " + amount;
            case ADMIN_TAKE -> "Admin Take: " + amount;
            case ADMIN_SET -> "Admin Set: " + amount;
            case ADMIN_RESET -> "Admin Reset" + (currency == null ? "" : ": " + currency.displayName());
            case EXCHANGE -> "Exchange " + gross + " -> " + net;
            case BANK_DEPOSIT -> "Bank Deposit " + amount;
            case BANK_WITHDRAW -> "Bank Withdraw " + amount;
            case BANK_TRANSFER -> "Bank Transfer " + amount;
            case ITEM_WITHDRAW -> "Item Withdraw " + amount;
            case ITEM_REDEEM -> "Item Redeem " + amount;
            case INTEREST -> "Interest " + net;
            case FEE -> "Fee " + amount;
            case TAX -> "Tax " + amount;
            case SALARY -> "Salary " + amount;
            case DEPOSIT -> "Deposit " + amount;
            case WITHDRAW -> "Withdraw " + amount;
            case OTHER -> (other != null ? typeName + " " + other + " " + amount : typeName + " " + amount);
        };
    }

    private static Material materialFor(final TransactionType type, final boolean incoming, final boolean outgoing) {
        if (type == null) {
            return Material.PAPER;
        }
        return switch (type) {
            case PAY -> incoming ? Material.LIME_DYE : Material.ORANGE_DYE;
            case ADMIN_GIVE, DEPOSIT, BANK_DEPOSIT, ITEM_REDEEM, SALARY, INTEREST -> Material.EMERALD;
            case ADMIN_TAKE, WITHDRAW, BANK_WITHDRAW, ITEM_WITHDRAW, TAX, FEE -> Material.REDSTONE;
            case ADMIN_SET -> Material.AMETHYST_SHARD;
            case ADMIN_RESET -> Material.BARRIER;
            case EXCHANGE -> Material.GOLD_INGOT;
            case BANK_TRANSFER -> Material.ENDER_PEARL;
            case OTHER -> incoming ? Material.LIME_WOOL : outgoing ? Material.ORANGE_WOOL : Material.PAPER;
        };
    }

    private static String prettify(final String raw) {
        final String[] parts = raw.toLowerCase().split("_");
        final StringBuilder builder = new StringBuilder();
        for (final String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                builder.append(part.substring(1));
            }
        }
        return builder.toString();
    }

    private static String formatAmount(final BigDecimal amount) {
        if (amount == null) {
            return "0";
        }
        final BigDecimal stripped = amount.stripTrailingZeros();
        if (stripped.scale() < 0) {
            return stripped.setScale(0).toPlainString();
        }
        return stripped.toPlainString();
    }

    private static String safe(final String value) {
        return value == null ? "" : value;
    }

    private static String blankToDash(final String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    @Override
    public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }

    @Override
    public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }
}
