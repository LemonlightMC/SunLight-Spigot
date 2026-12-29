package su.nightexpress.sunlight.moduleImpl.economy.menu;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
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
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class CurrencyItemMenu extends AbstractMenu {

    private final SunLightPlugin plugin;
    private final EconomyModule module;
    private final Map<UUID, String> currencyByViewer = new ConcurrentHashMap<>();

    public CurrencyItemMenu(final SunLightPlugin plugin, final EconomyModule module) {
        super(MenuType.GENERIC_9X4, GOLD.wrap("Currency Item"));
        this.plugin = plugin;
        this.module = module;
        this.load(plugin);
    }

    public boolean open(final Player viewer, final Currency currency) {
        currencyByViewer.put(viewer.getUniqueId(), currency.id());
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
        currencyByViewer.remove(context.getPlayer().getUniqueId());
    }

    @Override
    public void defineDefaultLayout() {
        this.addBackgroundItem(Material.BLACK_STAINED_GLASS_PANE, IntStream.range(27, 36).toArray());
    }

    @Override
    public void onPrepare(final ViewerContext context, final InventoryView view, final Inventory inventory,
            final List<MenuItem> list) {
        final Player player = context.getPlayer();
        final String currencyId = currencyByViewer.get(player.getUniqueId());
        final Currency currency = currencyId == null ? null : module.dataManager().getCurrency(currencyId);
        if (currency == null) {
            list.add(MenuItem.builder().defaultState(NightItem.fromType(Material.BARRIER)
                    .setDisplayName(RED.wrap("Currency not found")), e -> e.getViewer().closeMenu()).slots(13)
                    .build());
            return;
        }

        list.add(MenuItem.builder()
                .defaultState(NightItem.fromItemStack(currency.toItemStack(java.math.BigDecimal.ONE)), e -> {
                }).slots(4).build());

        addButton(list, 10, NightItem.fromType(currency.itemMaterial()),
                GOLD.wrap("Material"), currency.itemMaterial().name(),
                "Click to change the item material", e -> editMaterial(player, currency));
        addButton(list, 11, NightItem.fromType(Material.NAME_TAG),
                GOLD.wrap("Custom Name"),
                currency.itemName() == null ? "(default)" : currency.itemName(),
                "Click to edit. Placeholders: %amount% %name%", e -> module.openCurrencyItemTextDialog(player,
                        currency, currency.itemName() == null ? "" : currency.itemName(), false,
                        (p, raw) -> applyName(p, currency, raw)));
        addButton(list, 12, NightItem.fromType(Material.WRITABLE_BOOK),
                GOLD.wrap("Custom Lore"),
                currency.itemLore() == null ? "(default)" : currency.itemLore().size() + " line(s)",
                "Click to edit (one line per row)", e -> module.openCurrencyItemTextDialog(player, currency,
                        currency.itemLore() == null ? "" : String.join("\n", currency.itemLore()), true,
                        (p, raw) -> applyLore(p, currency, raw)));
        addButton(list, 13, NightItem.fromType(Material.ITEM_FRAME),
                GOLD.wrap("Item Model"),
                currency.itemModel() == null ? "(none)" : currency.itemModel(),
                "Click to edit (e.g. mymod:coin)", e -> module.openCurrencyItemTextDialog(player, currency,
                        currency.itemModel() == null ? "" : currency.itemModel(), false,
                        (p, raw) -> applyModel(p, currency, raw)));
        addButton(list, 14, NightItem.fromType(Material.COMPARATOR),
                GOLD.wrap("Custom Model Data"),
                currency.itemCustomModelData() == null ? "(none)" : String.valueOf(currency.itemCustomModelData()),
                "Click to edit (number)", e -> module.openCurrencyItemTextDialog(player, currency,
                        currency.itemCustomModelData() == null ? "" : String.valueOf(currency.itemCustomModelData()),
                        false, (p, raw) -> applyCustomModelData(p, currency, raw)));
        addButton(list, 15,
                NightItem.fromType(currency.isItemGlint() ? Material.ENCHANTED_BOOK : Material.BOOK),
                GOLD.wrap("Enchant Glint"), String.valueOf(currency.isItemGlint()),
                "Click to toggle", e -> {
                    if (!checkPermission(player)) {
                        return;
                    }
                    currency.setItemGlint(!currency.isItemGlint());
                    save(player, currency, "item_glint", String.valueOf(currency.isItemGlint()));
                });
        addButton(list, 16, NightItem.fromType(Material.BARRIER),
                RED.wrap("Reset to Defaults"), "(sunflower, generated name/lore)",
                "Click to clear all custom item settings", e -> {
                    if (!checkPermission(player)) {
                        return;
                    }
                    currency.setItemMaterial(null);
                    currency.setItemName(null);
                    currency.setItemLore(null);
                    currency.setItemModel(null);
                    currency.setItemCustomModelData(null);
                    currency.setItemGlint(false);
                    save(player, currency, "item", "reset");
                });

        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.CHEST).setDisplayName(GRAY.wrap("All Currencies")),
                        e -> module.openCurrencyListMenu(player))
                .slots(27).build());
        list.add(MenuItem.builder()
                .defaultState(NightItem.fromType(Material.BARRIER).setDisplayName(GRAY.wrap("Close")),
                        e -> e.getViewer().closeMenu())
                .slots(35).build());
    }

    private void addButton(final List<MenuItem> list, final int slot, final NightItem icon, final String name,
            final String current, final String hint,
            final MenuItemAction action) {
        final List<String> lore = new ArrayList<>();
        lore.add(GRAY.wrap("Current: ") + WHITE.wrap(current));
        lore.add("");
        lore.add(YELLOW.wrap(hint));
        icon.setDisplayName(name).setLore(lore);
        list.add(MenuItem.builder().defaultState(icon, action).slots(slot).build());
    }

    private boolean checkPermission(final Player player) {
        if (player.hasPermission(EconomyPerms.COMMAND_ECO_CURRENCY)) {
            return true;
        }
        module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
        return false;
    }

    private void editMaterial(final Player player, final Currency currency) {
        module.openCurrencyItemTextDialog(player, currency, currency.itemMaterial().name(), false,
                (p, raw) -> applyMaterial(p, currency, raw));
    }

    private void applyMaterial(final Player player, final Currency currency, final String raw) {
        if (!checkPermission(player)) {
            return;
        }
        final String value = raw == null ? "" : raw.trim();
        if (value.isBlank() || value.equalsIgnoreCase("none")) {
            currency.setItemMaterial(null);
            save(player, currency, "item_material", "none");
            return;
        }
        final Material material = Material.matchMaterial(value);
        if (material == null || !material.isItem()) {
            invalid(player, currency, "Unknown item material: " + value);
            return;
        }
        currency.setItemMaterial(material);
        save(player, currency, "item_material", material.name());
    }

    private void applyName(final Player player, final Currency currency, final String raw) {
        if (!checkPermission(player)) {
            return;
        }
        final String value = raw == null ? "" : raw.trim();
        currency.setItemName(value.isBlank() || value.equalsIgnoreCase("none") ? null : value);
        save(player, currency, "item_name", value.isBlank() ? "none" : value);
    }

    private void applyLore(final Player player, final Currency currency, final String raw) {
        if (!checkPermission(player)) {
            return;
        }
        final String value = raw == null ? "" : raw.trim();
        if (value.isBlank() || value.equalsIgnoreCase("none")) {
            currency.setItemLore(null);
            save(player, currency, "item_lore", "none");
            return;
        }
        final List<String> lore = raw.lines().filter(line -> !line.isBlank()).toList();
        currency.setItemLore(lore);
        save(player, currency, "item_lore", lore.size() + " line(s)");
    }

    private void applyModel(final Player player, final Currency currency, final String raw) {
        if (!checkPermission(player)) {
            return;
        }
        final String value = raw == null ? "" : raw.trim();
        if (value.isBlank() || value.equalsIgnoreCase("none")) {
            currency.setItemModel(null);
            save(player, currency, "item_model", "none");
            return;
        }
        final NamespacedKey model = NamespacedKey.fromString(value.toLowerCase(Locale.ROOT));
        if (model == null) {
            invalid(player, currency, "Invalid item model: " + value);
            return;
        }
        currency.setItemModel(model.toString());
        save(player, currency, "item_model", model.toString());
    }

    private void applyCustomModelData(final Player player, final Currency currency, final String raw) {
        if (!checkPermission(player)) {
            return;
        }
        final String value = raw == null ? "" : raw.trim();
        if (value.isBlank() || value.equalsIgnoreCase("none")) {
            currency.setItemCustomModelData(null);
            save(player, currency, "item_custom_model_data", "none");
            return;
        }
        try {
            final Float parsed = Float.parseFloat(value);
            if (!Float.isFinite(parsed) || parsed < 0F) {
                throw new NumberFormatException();
            }
            currency.setItemCustomModelData(parsed);
            save(player, currency, "item_custom_model_data", String.valueOf(parsed));
        } catch (final Exception e) {
            invalid(player, currency, "Invalid custom model data: " + value);
        }
    }

    private void save(final Player player, final Currency currency, final String field, final String value) {
        module.dataManager().saveCurrencies();
        module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_ITEM_SET, player, b -> b
                .with("%currency%", currency::id)
                .with("%field%", () -> field)
                .with("%value%", () -> value));
        this.plugin.runTask(() -> module.openCurrencyItemMenu(player, currency));
    }

    private void invalid(final Player player, final Currency currency, final String error) {
        module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_INVALID_VALUE, player,
                b -> b.with("%error%", () -> error));
        this.plugin.runTask(() -> module.openCurrencyItemMenu(player, currency));
    }

    @Override
    public void onReady(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }

    @Override
    public void onRender(final ViewerContext context, final InventoryView view, final Inventory inventory) {
    }
}
