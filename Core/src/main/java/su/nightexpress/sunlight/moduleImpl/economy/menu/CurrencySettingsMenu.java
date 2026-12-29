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
import su.nightexpress.nightcore.ui.inventory.action.MenuItemAction;
import su.nightexpress.nightcore.ui.inventory.item.MenuItem;
import su.nightexpress.nightcore.ui.inventory.menu.AbstractMenu;
import su.nightexpress.nightcore.ui.inventory.viewer.ViewerContext;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class CurrencySettingsMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;
    private final Map<UUID, String> currencyByViewer = new ConcurrentHashMap<>();

    public CurrencySettingsMenu(final SunLightPlugin plugin, final EconomyModule module) {
        super(MenuType.GENERIC_9X5, GOLD.wrap("Currency Settings"));
        this.plugin = plugin;
        this.module = module;
        this.load(plugin);
    }

    public boolean open(final Player viewer, final Currency currency) {
        this.currencyByViewer.put(viewer.getUniqueId(), currency.id());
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
        this.currencyByViewer.remove(context.getPlayer().getUniqueId());
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(36, 45).toArray());
    }

    @Override
    public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
            final List<MenuItem> list) {
        final Player player = context.getPlayer();
        final String currencyId = this.currencyByViewer.get(player.getUniqueId());
        final Currency currency = currencyId == null ? null : this.module.dataManager().getCurrency(currencyId);
        if (currency == null) {
            list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER)
                    .setDisplayName(RED.wrap("Currency not found")), e -> e.getViewer().closeMenu()).slots(13)
                    .build());
            return;
        }

        // Identity
        addTextButton(list, 10, Material.NAME_TAG, "Name", currency.name(),
                "Click to edit display name", e -> editText(player, currency.name(), (p, raw) -> {
                    if (raw.isBlank()) {
                        invalid(p, currency, "Name cannot be empty");
                        return;
                    }
                    currency.setName(raw.trim());
                    currency.setNamePlural(raw.trim());
                    save(p, currency, "name", raw.trim());
                }));
        addTextButton(list, 11, Material.GOLD_NUGGET, "Symbol", currency.symbol(),
                "Click to edit symbol (e.g. $, €)", e -> editText(player, currency.symbol(), (p, raw) -> {
                    currency.setSymbol(raw.trim());
                    save(p, currency, "symbol", raw.trim());
                }));
        addTextButton(list, 12, Material.PAPER, "Format", currency.format(),
                "Click to edit format. Placeholders: %symbol% %amount% %name%", e -> editText(player,
                        currency.format(), (p, raw) -> {
                            if (raw.isBlank()) {
                                invalid(p, currency, "Format cannot be empty");
                                return;
                            }
                            currency.setFormat(raw.trim());
                            save(p, currency, "format", raw.trim());
                        }));
        addTextButton(list, 13, Material.COMPARATOR, "Decimal Places", String.valueOf(currency.decimalPlaces()),
                "Click to edit (0-8)", e -> editText(player, String.valueOf(currency.decimalPlaces()),
                        (p, raw) -> {
                            try {
                                final int value = Integer.parseInt(raw.trim());
                                if (value < 0 || value > 8) {
                                    throw new NumberFormatException();
                                }
                                currency.setDecimalPlaces(value);
                                save(p, currency, "decimal_places", String.valueOf(value));
                            } catch (final Exception ex) {
                                invalid(p, currency, "Invalid decimal places (0-8): " + raw);
                            }
                        }));

        // Toggles
        addToggle(list, 14, "Enabled", currency.isEnabled(),
                "Whether this currency is active", e -> {
                    if (!checkPermission(player)) return;
                    currency.setEnabled(!currency.isEnabled());
                    save(player, currency, "enabled", String.valueOf(currency.isEnabled()));
                });
        addToggle(list, 15, "Primary", currency.isPrimary(),
                "Primary currency (used by Vault/defaults)", e -> {
                    if (!checkPermission(player)) return;
                    final boolean makePrimary = !currency.isPrimary();
                    if (makePrimary) {
                        for (final Currency other : this.module.dataManager().getCurrencies().values()) {
                            other.setPrimary(other.id().equals(currency.id()));
                        }
                    } else {
                        currency.setPrimary(false);
                    }
                    this.module.dataManager().saveCurrencies();
                    this.module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_PRIMARY_SET, player,
                            b -> b.with("%currency%", currency::id));
                    this.plugin.runTask(() -> this.module.openCurrencySettingsMenu(player, currency));
                });
        addToggle(list, 16, "Exchange Allowed", currency.isExchangeAllowed(),
                "Whether players can exchange this currency", e -> {
                    if (!checkPermission(player)) return;
                    currency.setExchangeAllowed(!currency.isExchangeAllowed());
                    save(player, currency, "exchange_allowed", String.valueOf(currency.isExchangeAllowed()));
                });

        // Balances / rate
        addTextButton(list, 19, Material.EMERALD, "Start Balance", currency.startBalance().toPlainString(),
                "Click to edit starting balance", e -> editText(player, currency.startBalance().toPlainString(),
                        (p, raw) -> editNumber(p, currency, raw, value -> {
                            currency.setStartBalance(value);
                            save(p, currency, "start_balance", value.toPlainString());
                        })));
        addTextButton(list, 20, Material.REDSTONE, "Min Balance", currency.minBalance().toPlainString(),
                "Click to edit minimum balance", e -> editText(player, currency.minBalance().toPlainString(),
                        (p, raw) -> editNumber(p, currency, raw, value -> {
                            currency.setMinBalance(value);
                            save(p, currency, "min_balance", value.toPlainString());
                        })));
        addTextButton(list, 21, Material.DIAMOND, "Max Balance", currency.maxBalance().toPlainString(),
                "Click to edit maximum balance", e -> editText(player, currency.maxBalance().toPlainString(),
                        (p, raw) -> editNumber(p, currency, raw, value -> {
                            currency.setMaxBalance(value);
                            save(p, currency, "max_balance", value.toPlainString());
                        })));
        addTextButton(list, 22, Material.GOLD_INGOT, "Exchange Rate", currency.exchangeRate().toPlainString(),
                "Click to edit exchange rate", e -> editText(player, currency.exchangeRate().toPlainString(),
                        (p, raw) -> editNumber(p, currency, raw, value -> {
                            if (value.compareTo(BigDecimal.ZERO) <= 0) {
                                invalid(p, currency, "Exchange rate must be greater than 0.");
                                return;
                            }
                            currency.setExchangeRate(value);
                            save(p, currency, "exchange_rate", value.toPlainString());
                        })));

        // Item appearance shortcut
        addButton(list, 24, NightItem.fromType(currency.itemMaterial()), GOLD.wrap("Item Appearance"),
                "Open item appearance editor",
                "Click to edit how this currency looks as a physical item",
                e -> this.module.openCurrencyItemMenu(player, currency));

        // Preview
        final List<String> previewLore = new ArrayList<>();
        previewLore.add(GRAY.wrap("ID: ") + WHITE.wrap(currency.id()));
        previewLore.add(GRAY.wrap("Example: ") + WHITE.wrap(currency.format(BigDecimal.valueOf(1234))));
        previewLore.add("");
        previewLore.add(DARK_GRAY.wrap("Use /eco currency subcommands for advanced fields."));
        list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BOOK)
                .setDisplayName(YELLOW.wrap("Currency Preview"))
                .setLore(previewLore), e -> {
                }).slots(4).build());

        // Navigation
        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.CHEST).setDisplayName(GRAY.wrap("Back to Currencies")),
                        e -> this.module.openCurrencyListMenu(player))
                .slots(36).build());

        final List<String> deleteLore = new ArrayList<>();
        deleteLore.add(GRAY.wrap("Permanently deletes this currency."));
        deleteLore.add(GRAY.wrap("Primary currencies cannot be deleted."));
        deleteLore.add("");
        deleteLore.add(RED.wrap("Shift-click to delete."));
        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.TNT).setDisplayName(RED.wrap("Delete Currency"))
                        .setLore(deleteLore),
                        e -> {
                            if (!checkPermission(player)) return;
                            if (!e.getEvent().isShiftClick()) {
                                this.module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_INVALID_VALUE, player,
                                        b -> b.with("%error%", () -> "Shift-click to confirm deletion."));
                                return;
                            }
                            if (currency.isPrimary()) {
                                this.module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_PRIMARY_DELETE, player);
                                return;
                            }
                            this.module.dataManager().deleteCurrency(currency);
                            this.module.sendPrefixed(EconomyLang.ECO_CURRENCY_DELETED, player,
                                    b -> b.with(EconomyPlaceholders.CURRENCY_NAME, currency::name));
                            this.plugin.runTask(() -> this.module.openCurrencyListMenu(player));
                        })
                .slots(40).build());

        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close")),
                        e -> e.getViewer().closeMenu())
                .slots(44).build());
    }

    private void addTextButton(final List<MenuItem> list, final int slot, final Material material,
            final String name, final String current, final String hint,
            final MenuItemAction action) {
        addButton(list, slot, NightItem.fromType(material), GOLD.wrap(name), current, hint, action);
    }

    private void addButton(final List<MenuItem> list, final int slot, final NightItem icon,
            final String name, final String current, final String hint,
            final MenuItemAction action) {
        final List<String> lore = new ArrayList<>();
        lore.add(GRAY.wrap("Current: ") + WHITE.wrap(current));
        lore.add("");
        lore.add(YELLOW.wrap(hint));
        icon.setDisplayName(name).setLore(lore);
        list.add(MenuItem.builder().defaultState(icon, action).slots(slot).build());
    }

    private void addToggle(final List<MenuItem> list, final int slot, final String name,
            final boolean value, final String hint, final MenuItemAction action) {
        final Material material = value ? Material.LIME_DYE : Material.GRAY_DYE;
        final List<String> lore = new ArrayList<>();
        lore.add(GRAY.wrap("Current: ") + (value ? GREEN.wrap("Enabled") : RED.wrap("Disabled")));
        lore.add("");
        lore.add(DARK_GRAY.wrap(hint));
        lore.add(YELLOW.wrap("Click to toggle"));
        final NightItem item = NightItem.fromType(material)
                .setDisplayName(GOLD.wrap(name))
                .setLore(lore);
        list.add(MenuItem.builder().defaultState(item, action).slots(slot).build());
    }

    private boolean checkPermission(final Player player) {
        if (player.hasPermission(EconomyPerms.COMMAND_ECO_CURRENCY)) {
            return true;
        }
        this.module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
        return false;
    }

    private void editText(final Player player, final String initial,
            final java.util.function.BiConsumer<Player, String> onValue) {
        this.module.openCurrencyValueDialog(player, initial, false, onValue);
    }

    private void editNumber(final Player player, final Currency currency, final String raw,
            final java.util.function.Consumer<BigDecimal> onValue) {
        if (!checkPermission(player)) {
            return;
        }
        final String value = raw == null ? "" : raw.trim();
        if (value.isBlank()) {
            invalid(player, currency, "Value cannot be empty");
            return;
        }
        try {
            onValue.accept(new BigDecimal(value));
        } catch (final Exception ex) {
            invalid(player, currency, "Invalid number: " + value);
        }
    }

    private void save(final Player player, final Currency currency, final String field, final String value) {
        if (!checkPermission(player)) {
            return;
        }
        currency.sanitize(this.module);
        this.module.dataManager().saveCurrencies();
        this.module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_UPDATED, player, b -> b
                .with("%currency%", currency::id)
                .with("%field%", () -> field)
                .with("%value%", () -> value));
        this.plugin.runTask(() -> this.module.openCurrencySettingsMenu(player, currency));
    }

    private void invalid(final Player player, final Currency currency, final String error) {
        this.module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_INVALID_VALUE, player,
                b -> b.with("%error%", () -> error));
        this.plugin.runTask(() -> this.module.openCurrencySettingsMenu(player, currency));
    }

    @Override
    public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }

    @Override
    public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }
}
