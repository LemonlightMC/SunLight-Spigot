package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.util.List;
import java.util.Locale;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import su.nightexpress.nightcore.util.bukkit.NightItem;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;

public class Currency {

    private String id;
    private String name;
    private String namePlural;
    private String symbol;
    private String format;

    private int decimalPlaces = 0;
    private boolean primary;
    private boolean enabled;
    private boolean exchangeAllowed;
    private boolean leaderboardEnabled;
    private boolean payAllowed = true;
    private boolean bankDepositAllowed = true;
    private boolean bankWithdrawAllowed = true;
    private boolean itemWithdrawAllowed = true;

    // balance
    private double startBalance;
    private double minBalance;
    private double maxBalance;

    // Exchange/value
    private double exchangeRate = 1D; // value relative to base; conversion uses fromRate/toRate
    private double exchangeSpreadPercent = 0D;

    // Per-currency fees/taxes (override/global defaults when >= 0; -1 means use
    // global)
    private double payFeePercent = -1D;
    private double payFeeFixed = -1D;
    private double payTaxPercent = -1D;
    private double exchangeFeePercent = -1D;
    private double depositFeePercent = -1D;
    private double withdrawBankFeePercent = -1D;
    private double withdrawItemFeePercent = -1D;

    // Per-currency operation limits (-1 disables)
    private double minPayAmount = Double.MIN_VALUE;
    private double maxPayAmount = Double.MAX_VALUE;
    private double minExchangeAmount = Double.MAX_VALUE;
    private double maxExchangeAmount = Double.MAX_VALUE;
    private double minWithdrawAmount = Double.MIN_VALUE;
    private double maxWithdrawAmount = Double.MAX_VALUE;
    private double minDepositAmount = Double.MIN_VALUE;
    private double maxDepositAmount = Double.MAX_VALUE;

    // Permission/ownership controls (empty => no extra restriction beyond module
    // perms)
    private String transferPermission = "";
    private String receivePermission = "";
    private String ownPermission = "";

    // Per-currency physical item (ItemCurrency) appearance. Null/blank fields
    // fall back to the built-in default (SUNFLOWER with generated name/lore),
    // so currencies saved before these fields existed keep working unchanged.
    private Material itemMaterial;
    private String itemName;
    private List<String> itemLore;
    private String itemModel;
    private Float itemCustomModelData;
    private boolean itemGlint;
    private ItemStack item;

    // No-arg constructor for Gson deserialization.
    @SuppressWarnings("unused")
    private Currency() {
    }

    public Currency(final String id, final String name, final String namePlural, final String symbol,
            final String format,
            final boolean decimals, final boolean primary, final boolean enabled, final boolean exchangeAllowed,
            final boolean leaderboardEnabled, final double startBalance, final double minBalance,
            final double maxBalance) {
        this.id = prepare(id);
        this.name = name;
        this.namePlural = namePlural;
        this.symbol = symbol;
        this.format = format;
        this.decimalPlaces = decimals ? 2 : 0;
        this.primary = primary;
        this.enabled = enabled;
        this.exchangeAllowed = exchangeAllowed;
        this.leaderboardEnabled = leaderboardEnabled;
        this.startBalance = startBalance;
        this.minBalance = minBalance;
        this.maxBalance = maxBalance;
    }

    public Currency(final String id, final String name, final String namePlural, final String symbol,
            final String format,
            final int decimalPlaces, final boolean primary, final boolean enabled, final boolean exchangeAllowed,
            final boolean leaderboardEnabled, final double startBalance, final double minBalance,
            final double maxBalance) {
        this.id = prepare(id);
        this.name = name;
        this.namePlural = namePlural;
        this.symbol = symbol;
        this.format = format;
        this.decimalPlaces = decimalPlaces;
        this.primary = primary;
        this.enabled = enabled;
        this.exchangeAllowed = exchangeAllowed;
        this.leaderboardEnabled = leaderboardEnabled;
        this.startBalance = startBalance;
        this.minBalance = minBalance;
        this.maxBalance = maxBalance;
    }

    public static Currency createDefault() {
        final Currency currency = new Currency("coins", "Coin", "Coins", "$", "%symbol%%amount%", false, true, true,
                true, true, 0D, 0D, 1_000_000_000D);
        currency.setItemMaterial(Material.SUNFLOWER);
        return currency;
    }

    public static String prepare(final String currencyId) {
        if (currencyId == null || currencyId.isEmpty()) {
            return null;
        }
        return currencyId.trim().toLowerCase(Locale.ROOT);
    }

    public void sanitize(final EconomyModule module) {
        this.id = prepare(this.id);
        if (this.name == null || this.name.isBlank()) {
            this.name = this.id.isBlank() ? "Money" : this.id;
        }
        if (this.namePlural == null || this.namePlural.isBlank()) {
            this.namePlural = this.name;
        }
        if (this.symbol == null || this.symbol.isBlank()) {
            this.symbol = "";
        }
        if (this.format == null || this.format.isBlank()) {
            this.format = "%symbol%%amount%";
        }
        this.decimalPlaces = Math.max(0, Math.min(8, this.decimalPlaces));

        this.minBalance = Math.max(0D, this.minBalance);
        this.maxBalance = Math.max(0D, this.maxBalance);
        if (this.maxBalance < this.minBalance) {
            final double temp = this.minBalance;
            this.minBalance = this.maxBalance;
            this.maxBalance = temp;
        }
        this.startBalance = Math.max(Math.min(this.startBalance, this.maxBalance), this.minBalance);
        this.exchangeSpreadPercent = Math.max(0, Math.min(100D, exchangeSpreadPercent));
        this.payFeePercent = sanitizePercent(this.payFeePercent, module.settings().paymentFeePercent());
        this.payTaxPercent = sanitizePercent(this.payTaxPercent, module.settings().paymentTaxPercent());
        this.exchangeFeePercent = sanitizePercent(this.exchangeFeePercent, module.settings().exchangeFeePercent());
        this.depositFeePercent = sanitizePercent(this.depositFeePercent, module.settings().depositFeePercent());
        this.withdrawBankFeePercent = sanitizePercent(this.withdrawBankFeePercent,
                module.settings().withdrawBankFeePercent());
        this.withdrawItemFeePercent = sanitizePercent(this.withdrawItemFeePercent,
                module.settings().withdrawItemFeePercent());

        this.payFeeFixed = sanitizeAmount(this.payFeeFixed, module.settings().paymentFeeFixed());
        this.minPayAmount = sanitizeAmount(this.minPayAmount, module.settings().payMinAmount());
        this.maxPayAmount = sanitizeAmount(this.maxPayAmount, module.settings().payMaxAmount());
        this.minExchangeAmount = sanitizeAmount(this.minExchangeAmount, module.settings().exchangeMinAmount());
        this.maxExchangeAmount = sanitizeAmount(this.maxExchangeAmount, module.settings().exchangeMaxAmount());
        this.minWithdrawAmount = sanitizeAmount(this.minWithdrawAmount, module.settings().withdrawMinAmount());
        this.maxWithdrawAmount = sanitizeAmount(this.maxWithdrawAmount, module.settings().withdrawMaxAmount());
        this.minDepositAmount = sanitizeAmount(this.minDepositAmount, 0);
        this.maxDepositAmount = sanitizeAmount(this.maxDepositAmount, Double.MAX_VALUE);

        if (this.minPayAmount >= 0D && this.maxPayAmount >= 0D && this.maxPayAmount < this.minPayAmount) {
            this.maxPayAmount = this.minPayAmount;
        }
        if (this.minExchangeAmount >= 0D && this.maxExchangeAmount >= 0D
                && this.maxExchangeAmount < this.minExchangeAmount) {
            this.maxExchangeAmount = this.minExchangeAmount;
        }
        if (this.minWithdrawAmount >= 0D && this.maxWithdrawAmount >= 0D
                && this.maxWithdrawAmount < this.minWithdrawAmount) {
            this.maxWithdrawAmount = this.minWithdrawAmount;
        }
        if (this.minDepositAmount >= 0D && this.maxDepositAmount >= 0D
                && this.maxDepositAmount < this.minDepositAmount) {
            this.maxDepositAmount = this.minDepositAmount;
        }
        this.transferPermission = normalizePermission(this.transferPermission);
        this.receivePermission = normalizePermission(this.receivePermission);
        this.ownPermission = normalizePermission(this.ownPermission);

        this.itemName = this.itemName == null || this.itemName.isBlank() ? null : this.itemName;
        if (this.itemLore != null) {
            this.itemLore = this.itemLore.stream().filter(java.util.Objects::nonNull).toList();
        }
        this.itemModel = normalizeItemModel(this.itemModel);
        if (this.itemCustomModelData != null && (!Float.isFinite(this.itemCustomModelData)
                || this.itemCustomModelData < 0F)) {
            this.itemCustomModelData = null;
        }
    }

    private static Material normalizeItemMaterial(final String material) {
        if (material == null || material.isBlank()) {
            return null;
        }
        final Material resolved = Material.matchMaterial(material.trim());
        return resolved != null && resolved.isItem() ? resolved : null;
    }

    private static String normalizeItemModel(final String model) {
        if (model == null || model.isBlank()) {
            return null;
        }
        final NamespacedKey key = NamespacedKey.fromString(model.trim().toLowerCase(Locale.ROOT));
        return key == null ? null : key.toString();
    }

    private static String normalizePermission(final String permission) {
        return permission == null || permission.isBlank() ? null : permission.trim();
    }

    private static double sanitizePercent(final double v, final double def) {
        return !Double.isFinite(v) || v < 0D ? def : Math.min(100D, v);
    }

    private static double sanitizeAmount(final double v, final double def) {
        return !Double.isFinite(v) || v < 0D ? def : v;
    }

    public String format(final double amount) {
        final double normalized = this.normalizeForDisplay(amount);
        final String num;
        if (this.decimalPlaces() <= 0) {
            num = String.valueOf(Math.round(normalized));
        } else {
            num = String.format(Locale.US, "%." + this.decimalPlaces() + "f", normalized);
        }
        return this.format.replace("%symbol%", this.symbol == null ? "" : this.symbol)
                .replace("%amount%", num)
                .replace("%name%", Math.abs(normalized - 1D) < 1e-9 ? this.name : this.namePlural)
                .replace("%id%", this.id);
    }

    public double normalize(final double amount) {
        if (!Double.isFinite(amount)) {
            return this.minBalance;
        }
        final int places = this.decimalPlaces();
        final double factor = Math.pow(10D, places);
        double value = places <= 0 ? Math.floor(amount) : Math.round(amount * factor) / factor;
        if (value < this.minBalance) {
            value = this.minBalance;
        }
        if (value > this.maxBalance) {
            value = this.maxBalance;
        }
        return value;
    }

    private double normalizeForDisplay(final double amount) {
        if (!Double.isFinite(amount)) {
            return 0D;
        }
        if (decimalPlaces == 0) {
            return Math.floor(amount);
        }
        final double factor = Math.pow(10D, decimalPlaces);
        return Math.round(amount * factor) / factor;
    }

    public boolean isUsable() {
        return this.enabled;
    }

    public boolean hasPermission(final org.bukkit.entity.Player player, final String permission) {
        if (permission == null || permission.isBlank()) {
            return true;
        }
        return player != null && player.hasPermission(permission);
    }

    public double normalizeMaxExchangeAmount(final double amount) {
        if (maxExchangeAmount < 0D) {
            return amount;
        }
        return Math.min(amount, maxExchangeAmount);
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public void setName(final String name) {
        this.name = name;
    }

    public String namePlural() {
        return namePlural;
    }

    public void setNamePlural(final String namePlural) {
        this.namePlural = namePlural;
    }

    public String symbol() {
        return symbol;
    }

    public void setSymbol(final String symbol) {
        this.symbol = symbol;
    }

    public String format() {
        return format;
    }

    public void setFormat(final String format) {
        this.format = format;
    }

    public int decimalPlaces() {
        return Math.max(0, Math.min(8, this.decimalPlaces));
    }

    public void setDecimalPlaces(final int decimalPlaces) {
        this.decimalPlaces = Math.max(0, Math.min(8, decimalPlaces));
    }

    public boolean isPrimary() {
        return primary;
    }

    public void setPrimary(final boolean primary) {
        this.primary = primary;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(final boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isExchangeAllowed() {
        return exchangeAllowed;
    }

    public void setExchangeAllowed(final boolean exchangeAllowed) {
        this.exchangeAllowed = exchangeAllowed;
    }

    public boolean isLeaderboardEnabled() {
        return leaderboardEnabled;
    }

    public void setLeaderboardEnabled(final boolean leaderboardEnabled) {
        this.leaderboardEnabled = leaderboardEnabled;
    }

    public boolean isPayAllowed() {
        return payAllowed;
    }

    public void setPayAllowed(final boolean payAllowed) {
        this.payAllowed = payAllowed;
    }

    public boolean isBankDepositAllowed() {
        return bankDepositAllowed;
    }

    public void setBankDepositAllowed(final boolean bankDepositAllowed) {
        this.bankDepositAllowed = bankDepositAllowed;
    }

    public boolean isBankWithdrawAllowed() {
        return bankWithdrawAllowed;
    }

    public void setBankWithdrawAllowed(final boolean bankWithdrawAllowed) {
        this.bankWithdrawAllowed = bankWithdrawAllowed;
    }

    public boolean isItemWithdrawAllowed() {
        return itemWithdrawAllowed;
    }

    public void setItemWithdrawAllowed(final boolean itemWithdrawAllowed) {
        this.itemWithdrawAllowed = itemWithdrawAllowed;
    }

    public double startBalance() {
        return startBalance;
    }

    public void setStartBalance(final double startBalance) {
        this.startBalance = startBalance;
    }

    public double minBalance() {
        return minBalance;
    }

    public void setMinBalance(final double minBalance) {
        this.minBalance = minBalance;
    }

    public double maxBalance() {
        return maxBalance;
    }

    public void setMaxBalance(final double maxBalance) {
        this.maxBalance = maxBalance;
    }

    public double exchangeRate() {
        return exchangeRate <= 0D ? 1D : exchangeRate;
    }

    public void setExchangeRate(final double exchangeRate) {
        this.exchangeRate = exchangeRate;
    }

    public double exchangeSpreadPercent() {
        return Math.max(0D, exchangeSpreadPercent);
    }

    public void setExchangeSpreadPercent(final double exchangeSpreadPercent) {
        this.exchangeSpreadPercent = exchangeSpreadPercent;
    }

    public double payFeePercent() {
        return payFeePercent;
    }

    public void setPayFeePercent(final double payFeePercent) {
        this.payFeePercent = payFeePercent;
    }

    public double payFeeFixed() {
        return payFeeFixed;
    }

    public void setPayFeeFixed(final double payFeeFixed) {
        this.payFeeFixed = payFeeFixed;
    }

    public double payTaxPercent() {
        return payTaxPercent;
    }

    public void setPayTaxPercent(final double payTaxPercent) {
        this.payTaxPercent = payTaxPercent;
    }

    public double exchangeFeePercent() {
        return exchangeFeePercent;
    }

    public void setExchangeFeePercent(final double exchangeFeePercent) {
        this.exchangeFeePercent = exchangeFeePercent;
    }

    public double depositFeePercent() {
        return depositFeePercent;
    }

    public void setDepositFeePercent(final double depositFeePercent) {
        this.depositFeePercent = depositFeePercent;
    }

    public double withdrawBankFeePercent() {
        return withdrawBankFeePercent;
    }

    public void setWithdrawBankFeePercent(final double withdrawBankFeePercent) {
        this.withdrawBankFeePercent = withdrawBankFeePercent;
    }

    public double withdrawItemFeePercent() {
        return withdrawItemFeePercent;
    }

    public void setWithdrawItemFeePercent(final double withdrawItemFeePercent) {
        this.withdrawItemFeePercent = withdrawItemFeePercent;
    }

    public double minPayAmount() {
        return minPayAmount;
    }

    public void setMinPayAmount(final double minPayAmount) {
        this.minPayAmount = minPayAmount;
    }

    public double maxPayAmount() {
        return maxPayAmount;
    }

    public void setMaxPayAmount(final double maxPayAmount) {
        this.maxPayAmount = maxPayAmount;
    }

    public double minExchangeAmount() {
        return minExchangeAmount;
    }

    public void setMinExchangeAmount(final double minExchangeAmount) {
        this.minExchangeAmount = minExchangeAmount;
    }

    public double maxExchangeAmount() {
        return maxExchangeAmount;
    }

    public void setMaxExchangeAmount(final double maxExchangeAmount) {
        this.maxExchangeAmount = maxExchangeAmount;
    }

    public double minWithdrawAmount() {
        return minWithdrawAmount;
    }

    public void setMinWithdrawAmount(final double minWithdrawAmount) {
        this.minWithdrawAmount = minWithdrawAmount;
    }

    public double maxWithdrawAmount() {
        return maxWithdrawAmount;
    }

    public void setMaxWithdrawAmount(final double maxWithdrawAmount) {
        this.maxWithdrawAmount = maxWithdrawAmount;
    }

    public double minDepositAmount() {
        return minDepositAmount;
    }

    public void setMinDepositAmount(final double minDepositAmount) {
        this.minDepositAmount = minDepositAmount;
    }

    public double maxDepositAmount() {
        return maxDepositAmount;
    }

    public void setMaxDepositAmount(final double maxDepositAmount) {
        this.maxDepositAmount = maxDepositAmount;
    }

    public String transferPermission() {
        return transferPermission == null ? "" : transferPermission;
    }

    public void setTransferPermission(final String transferPermission) {
        this.transferPermission = transferPermission;
    }

    public String receivePermission() {
        return receivePermission == null ? "" : receivePermission;
    }

    public void setReceivePermission(final String receivePermission) {
        this.receivePermission = receivePermission;
    }

    public String ownPermission() {
        return ownPermission == null ? "" : ownPermission;
    }

    public void setOwnPermission(final String ownPermission) {
        this.ownPermission = ownPermission;
    }

    public static final NamespacedKey KEY_CURRENCY = new NamespacedKey(SunLightPlugin.getInstance(), "eco_currency");
    public static final NamespacedKey KEY_AMOUNT = new NamespacedKey(SunLightPlugin.getInstance(), "eco_amount");

    public ItemStack toItemStack(final double amount) {
        if (item != null) {
            return item.clone();
        }
        final NightItem item = NightItem.fromType(itemMaterial);
        item.setDisplayName(
                itemName != null ? applyPlaceholders(itemName, amount)
                        : "§e" + format(amount) + " §7(" + name + ")");
        if (itemLore != null) {
            item.setLore(itemLore.stream().map(str -> applyPlaceholders(str, amount)).toList());
        } else {
            item.setLore(java.util.List.of("§7Currency: §f" + name,
                    "§7Value: §a" + format(amount), "§8Right-click to redeem"));
        }
        if (itemModel != null) {
            final NamespacedKey model = NamespacedKey.fromString(itemModel);
            if (model != null) {
                item.setModelPath(model);
            }
        }
        if (itemCustomModelData != null) {
            item.setCustomModelData(itemCustomModelData);
        }
        if (itemGlint) {
            item.setEnchantGlint(true);
        }
        item.setAmount(1);
        final ItemStack stack = item.getItemStack();

        final ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(KEY_CURRENCY, PersistentDataType.STRING, id);
            meta.getPersistentDataContainer().set(KEY_AMOUNT, PersistentDataType.DOUBLE, amount);
            meta.setMaxStackSize(1);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private String applyPlaceholders(final String template, final double amount) {
        if (template == null) {
            return null;
        }
        return template.replace("%name_plural%", namePlural)
                .replace("%amount%", format(amount))
                .replace("%name%", name)
                .replace("%symbol%", symbol == null ? "" : symbol)
                .replace("%id%", id);
    }

    // Resolved item material; SUNFLOWER when this currency has no custom item.
    public Material itemMaterial() {
        return itemMaterial;
    }

    public void setItemMaterial(final Material itemMaterial) {
        this.itemMaterial = itemMaterial;
    }

    public String itemName() {
        return this.itemName;
    }

    public void setItemName(final String itemName) {
        this.itemName = itemName == null || itemName.isBlank() ? null : itemName;
    }

    public List<String> itemLore() {
        return this.itemLore;
    }

    public void setItemLore(final List<String> itemLore) {
        this.itemLore = itemLore;
    }

    public String itemModel() {
        return this.itemModel;
    }

    public void setItemModel(final String itemModel) {
        this.itemModel = itemModel;
    }

    public Float itemCustomModelData() {
        return this.itemCustomModelData;
    }

    public void setItemCustomModelData(final Float itemCustomModelData) {
        this.itemCustomModelData = itemCustomModelData;
    }

    public boolean isItemGlint() {
        return this.itemGlint;
    }

    public void setItemGlint(final boolean itemGlint) {
        this.itemGlint = itemGlint;
    }

    @Override
    public int hashCode() {
        return 31 + id.hashCode();
    }

    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        return id.equals(((Currency) obj).id);
    }

    @Override
    public String toString() {
        return "Currency [id=" + id + ", name=" + name + ", symbol=" + symbol + ", decimalPlaces=" + decimalPlaces
                + ", primary=" + primary + ", enabled=" + enabled + ", startBalance=" + startBalance + ", minBalance="
                + minBalance + ", maxBalance=" + maxBalance + ", exchangeRate=" + exchangeRate + "]";
    }
}
