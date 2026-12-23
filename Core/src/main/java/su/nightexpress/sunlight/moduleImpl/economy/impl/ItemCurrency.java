package su.nightexpress.sunlight.moduleImpl.economy.impl;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;

public record ItemCurrency(Currency currency, double amount) {

    private static final NamespacedKey KEY_CURRENCY = new NamespacedKey(SunLightPlugin.getInstance(), "eco_currency");
    private static final NamespacedKey KEY_AMOUNT = new NamespacedKey(SunLightPlugin.getInstance(), "eco_amount");

    public ItemStack toItem() {
        final NightItem item = NightItem.fromType(org.bukkit.Material.SUNFLOWER);
        item.setDisplayName("§e" + currency.format(amount) + " §7(" + currency.name() + ")");
        item.setLore(java.util.List.of("§7Currency: §f" + currency.name(), "§7Value: §a" + currency.format(amount),
                "§8Right-click to redeem"));
        final ItemStack stack = item.getItemStack();

        final ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(KEY_CURRENCY, PersistentDataType.STRING, currency.id());
            meta.getPersistentDataContainer().set(KEY_AMOUNT, PersistentDataType.DOUBLE, amount);
            meta.setMaxStackSize(1);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public static void redeemItem(final EconomyModule module, final ItemStack stack, final Player player,
            final boolean redeemAll) {
        if (stack == null || !stack.hasItemMeta()) {
            return;
        }
        final ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return;
        }
        final Currency currency = module.service()
                .resolveCurrency(meta.getPersistentDataContainer().get(KEY_CURRENCY, PersistentDataType.STRING));
        if (currency == null) {
            return;
        }
        final Double amount = meta.getPersistentDataContainer().get(
                KEY_AMOUNT,
                PersistentDataType.DOUBLE);

        final EconomyResult<?> result = module.service().adminGive(player.getUniqueId(), player.getName(), currency,
                amount,
                "Redeem Item");
        if (result.isSuccess()) {
            if (redeemAll) {
                player.getInventory().removeItem(stack);
            } else {
                stack.setAmount(stack.getAmount() - 1);
            }
            result.sendMessage(module, EconomyLang.ITEM_REDEEM, player, null);
        } else {
            result.sendMessage(module, player);
        }
    }

    public static ItemCurrency fromItem(final EconomyModule module, final ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        final ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return null;
        }
        final Currency currency = module.service()
                .resolveCurrency(meta.getPersistentDataContainer().get(KEY_CURRENCY, PersistentDataType.STRING));
        if (currency == null) {
            return null;
        }
        final Double amount = meta.getPersistentDataContainer().get(
                KEY_AMOUNT,
                PersistentDataType.DOUBLE);
        return new ItemCurrency(currency, amount != null ? amount : 0);
    }
}
