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
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class CurrencyListMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;

    public CurrencyListMenu(final SunLightPlugin plugin, final EconomyModule module) {
        super(MenuType.GENERIC_9X4, AQUA.wrap("Currencies"));
        this.plugin = plugin;
        this.module = module;
        this.load(plugin);
    }

    public boolean open(final Player viewer) {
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
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(27, 36).toArray());
    }

    @Override
    public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
            final List<MenuItem> list) {
        final Player player = context.getPlayer();
        final List<Currency> currencies = new ArrayList<>(this.module.dataManager().getCurrencies().values());
        currencies.sort(Comparator.comparing(Currency::id, String.CASE_INSENSITIVE_ORDER));

        int slot = 0;
        for (final Currency currency : currencies) {
            if (slot >= 27) {
                break;
            }
            final List<String> lore = new ArrayList<>();
            lore.add(GRAY.wrap("Symbol: ") + WHITE.wrap(currency.symbol()));
            lore.add(GRAY.wrap("Format: ") + WHITE.wrap(currency.format()));
            lore.add(GRAY.wrap("Example: ") + WHITE.wrap(currency.format(BigDecimal.valueOf(1234))));
            lore.add(GRAY.wrap("Enabled: ") + (currency.isEnabled() ? GREEN.wrap("Yes") : RED.wrap("No")));
            if (currency.isPrimary()) {
                lore.add(GRAY.wrap("Primary: ") + GREEN.wrap("Yes"));
            }
            lore.add(GRAY.wrap("Exchange: ") + (currency.isExchangeAllowed() ? GREEN.wrap("Yes") : RED.wrap("No")));
            lore.add("");
            lore.add(YELLOW.wrap("Click to edit this currency"));
            final NightItem item = NightItem.fromType(currency.itemMaterial())
                    .setDisplayName(GOLD.wrap(capitalizeName(currency.name())) + DARK_GRAY.wrap(" (" + currency.id() + ")"))
                    .setLore(lore);
            list.add(MenuItem.builder().defaultState(item, e -> this.module.openCurrencySettingsMenu(player, currency))
                    .slots(slot++).build());
        }

        if (currencies.isEmpty()) {
            list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER)
                    .setDisplayName(RED.wrap("No currencies"))
                    .setLore(List.of(GRAY.wrap("Click \"Create Currency\" to add one."))), e -> {
                    }).slots(13).build());
        }

        final List<String> createLore = new ArrayList<>();
        createLore.add(GRAY.wrap("Creates a new currency with default settings."));
        createLore.add("");
        createLore.add(YELLOW.wrap("Click to create a currency"));
        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.EMERALD)
                        .setDisplayName(GREEN.wrap("Create Currency"))
                        .setLore(createLore), e -> {
                    if (!player.hasPermission(EconomyPerms.COMMAND_ECO_CURRENCY)) {
                        this.module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
                        return;
                    }
                    this.module.openCurrencyValueDialog(player, "", false, (p, raw) -> {
                        if (!p.hasPermission(EconomyPerms.COMMAND_ECO_CURRENCY)) {
                            this.module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, p);
                            return;
                        }
                        final String id = Currency.prepare(raw);
                        if (id == null || id.isBlank()) {
                            this.module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_INVALID_VALUE, p,
                                    b -> b.with("%error%", () -> "Currency id cannot be empty."));
                            this.plugin.runTask(() -> this.module.openCurrencyListMenu(p));
                            return;
                        }
                        if (this.module.dataManager().getCurrencies().containsKey(id)) {
                            this.module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_EXISTS, p);
                            this.plugin.runTask(() -> this.module.openCurrencyListMenu(p));
                            return;
                        }
                        final Currency created = new Currency(id, id, id, "$", "%amount% %name%", false, false, true,
                                true, true, BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("1000000000"));
                        created.sanitize(this.module);
                        this.module.dataManager().getCurrencies().put(id, created);
                        this.module.dataManager().saveCurrencies();
                        this.module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_CREATED, p,
                                b -> b.with("%currency%", () -> id));
                        this.plugin.runTask(() -> this.module.openCurrencySettingsMenu(p, created));
                    });
                })
                .slots(27).build());

        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close")),
                        e -> e.getViewer().closeMenu())
                .slots(35).build());
    }

    private static String capitalizeName(final String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        final int first = value.offsetByCodePoints(0, 0);
        final int second = value.offsetByCodePoints(first, 1);
        return value.substring(first, second).toUpperCase(Locale.ROOT) + value.substring(second);
    }

    @Override
    public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }

    @Override
    public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }
}
