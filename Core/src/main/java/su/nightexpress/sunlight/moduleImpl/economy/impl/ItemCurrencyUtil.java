package su.nightexpress.sunlight.moduleImpl.economy.impl;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.sunlight.SunLightPlugin;

public final class ItemCurrencyUtil {

    private ItemCurrencyUtil() {}

    public static ItemStack create(SunLightPlugin plugin, Currency currency, double amount) {
        NightItem item = NightItem.fromType(org.bukkit.Material.SUNFLOWER);
        item.setDisplayName("§e" + currency.format(amount) + " §7(" + currency.getName() + ")");
        item.setLore(java.util.List.of("§7Currency: §f" + currency.getName(), "§7Value: §a" + currency.format(amount), "§8Right-click to redeem"));
        ItemStack stack = item.getItemStack();
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            NamespacedKey keyCur = new NamespacedKey(plugin, "eco_currency");
            NamespacedKey keyAmt = new NamespacedKey(plugin, "eco_amount");
            meta.getPersistentDataContainer().set(keyCur, PersistentDataType.STRING, currency.getId());
            meta.getPersistentDataContainer().set(keyAmt, PersistentDataType.DOUBLE, amount);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public static String readCurrency(SunLightPlugin plugin, ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return null;
        return meta.getPersistentDataContainer().get(new NamespacedKey(plugin, "eco_currency"), PersistentDataType.STRING);
    }

    public static double readAmount(SunLightPlugin plugin, ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return 0D;
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return 0D;
        Double v = meta.getPersistentDataContainer().get(new NamespacedKey(plugin, "eco_amount"), PersistentDataType.DOUBLE);
        return v == null ? 0D : v;
    }
}
