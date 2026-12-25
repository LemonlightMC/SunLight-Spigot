package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
    private BigDecimal startBalance = BigDecimal.ZERO;
    private BigDecimal minBalance = BigDecimal.ZERO;
    private BigDecimal maxBalance = new BigDecimal("1000000000");

    // Exchange/value
    private BigDecimal exchangeRate = BigDecimal.ONE; // value relative to base; conversion uses fromRate/toRate
    private BigDecimal exchangeSpreadPercent = BigDecimal.ZERO;

    // Per-currency fees/taxes (override/global defaults when >= 0; -1 means use
    // global)
    private BigDecimal payFeePercent = BigDecimal.valueOf(-1);
    private BigDecimal payFeeFixed = BigDecimal.valueOf(-1);
    private BigDecimal payTaxPercent = BigDecimal.valueOf(-1);
    private BigDecimal exchangeFeePercent = BigDecimal.valueOf(-1);
    private BigDecimal depositFeePercent = BigDecimal.valueOf(-1);
    private BigDecimal withdrawBankFeePercent = BigDecimal.valueOf(-1);
    private BigDecimal withdrawItemFeePercent = BigDecimal.valueOf(-1);

    // Per-currency operation limits (-1 disables)
    private BigDecimal minPayAmount = BigDecimal.valueOf(-1);
    private BigDecimal maxPayAmount = BigDecimal.valueOf(-1);
    private BigDecimal minExchangeAmount = BigDecimal.valueOf(-1);
    private BigDecimal maxExchangeAmount = BigDecimal.valueOf(-1);
    private BigDecimal minWithdrawAmount = BigDecimal.valueOf(-1);
    private BigDecimal maxWithdrawAmount = BigDecimal.valueOf(-1);
    private BigDecimal minDepositAmount = BigDecimal.valueOf(-1);
    private BigDecimal maxDepositAmount = BigDecimal.valueOf(-1);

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

    // No-arg constructor for Gson deserialization.
    @SuppressWarnings("unused")
    private Currency() {
    }

    public Currency(final String id, final String name, final String namePlural, final String symbol,
            final String format,
            final boolean decimals, final boolean primary, final boolean enabled, final boolean exchangeAllowed,
            final boolean leaderboardEnabled, final BigDecimal startBalance, final BigDecimal minBalance,
            final BigDecimal maxBalance) {
        this(id, name, namePlural, symbol, format, decimals ? 2 : 0, primary, enabled, exchangeAllowed,
                leaderboardEnabled, startBalance, minBalance, maxBalance);
    }

    public Currency(final String id, final String name, final String namePlural, final String symbol,
            final String format,
            final int decimalPlaces, final boolean primary, final boolean enabled, final boolean exchangeAllowed,
            final boolean leaderboardEnabled, final BigDecimal startBalance, final BigDecimal minBalance,
            final BigDecimal maxBalance) {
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
                true, true, BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("1000000000"));
        currency.setItemMaterial(Material.SUNFLOWER);
        return currency;
    }

    public static String prepare(final String currencyId) {
        if (currencyId == null || currencyId.isEmpty()) {
            return null;
        }
        return currencyId.trim().toLowerCase(Locale.ROOT);
    }

    private static BigDecimal nz(final BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public void sanitize(final EconomyModule module) {
        this.id = prepare(this.id);
        if (this.name == null || this.name.isBlank()) {
            this.name = this.id == null || this.id.isBlank() ? "Money" : this.id;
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

        this.minBalance = nz(this.minBalance).max(BigDecimal.ZERO);
        this.maxBalance = nz(this.maxBalance).max(BigDecimal.ZERO);
        if (this.maxBalance.compareTo(this.minBalance) < 0) {
            final BigDecimal temp = this.minBalance;
            this.minBalance = this.maxBalance;
            this.maxBalance = temp;
        }
        this.startBalance = nz(this.startBalance).max(this.minBalance).min(this.maxBalance);
        this.exchangeSpreadPercent = clampPercent(nz(this.exchangeSpreadPercent));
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
        this.minDepositAmount = sanitizeAmount(this.minDepositAmount, BigDecimal.ZERO);
        this.maxDepositAmount = sanitizeAmount(this.maxDepositAmount, BigDecimal.valueOf(-1));

        normalizeMinMax(this.minPayAmount, this.maxPayAmount, v -> this.maxPayAmount = v);
        normalizeMinMax(this.minExchangeAmount, this.maxExchangeAmount, v -> this.maxExchangeAmount = v);
        normalizeMinMax(this.minWithdrawAmount, this.maxWithdrawAmount, v -> this.maxWithdrawAmount = v);
        normalizeMinMax(this.minDepositAmount, this.maxDepositAmount, v -> this.maxDepositAmount = v);

        this.transferPermission = normalizePermission(this.transferPermission);
        this.receivePermission = normalizePermission(this.receivePermission);
        this.ownPermission = normalizePermission(this.ownPermission);

        if (this.itemMaterial == null || !this.itemMaterial.isItem()) {
            this.itemMaterial = Material.SUNFLOWER;
        }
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

    private interface BigDecimalConsumer {
        void accept(BigDecimal value);
    }

    private static void normalizeMinMax(final BigDecimal min, final BigDecimal max, final BigDecimalConsumer setMax) {
        if (min != null && max != null && min.signum() >= 0 && max.signum() >= 0 && max.compareTo(min) < 0) {
            setMax.accept(min);
        }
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

    private static BigDecimal sanitizePercent(final BigDecimal v, final BigDecimal def) {
        if (v == null || v.signum() < 0)
            return def;
        return v.min(new BigDecimal("100"));
    }

    private static BigDecimal clampPercent(final BigDecimal v) {
        if (v == null || v.signum() < 0) {
            return BigDecimal.ZERO;
        }
        return v.min(new BigDecimal("100"));
    }

    private static BigDecimal sanitizeAmount(final BigDecimal v, final BigDecimal def) {
        return v == null || v.signum() < 0 ? def : v;
    }

    public String format(final BigDecimal amount) {
        final BigDecimal normalized = this.normalizeForDisplay(amount);
        final String num;
        if (this.decimalPlaces() <= 0) {
            num = normalized.setScale(0, RoundingMode.DOWN).toPlainString();
        } else {
            num = normalized.setScale(this.decimalPlaces(), RoundingMode.HALF_UP).toPlainString();
        }
        final BigDecimal one = BigDecimal.ONE.setScale(Math.max(0, this.decimalPlaces()), RoundingMode.DOWN);
        final boolean singular = normalized.compareTo(one) == 0;
        return this.format.replace("%symbol%", this.symbol == null ? "" : this.symbol)
                .replace("%amount%", num)
                .replace("%name%", singular ? this.name : this.namePlural)
                .replace("%id%", this.id);
    }

    public BigDecimal normalize(final BigDecimal amount) {
        if (amount == null) {
            return this.minBalance;
        }
        final int places = this.decimalPlaces();
        BigDecimal value;
        if (places <= 0) {
            value = amount.setScale(0, RoundingMode.DOWN);
        } else {
            value = amount.setScale(places, RoundingMode.HALF_UP);
        }
        if (value.compareTo(this.minBalance) < 0) {
            value = this.minBalance;
        }
        if (value.compareTo(this.maxBalance) > 0) {
            value = this.maxBalance;
        }
        return value;
    }

    private BigDecimal normalizeForDisplay(final BigDecimal amount) {
        if (amount == null) {
            return BigDecimal.ZERO;
        }
        if (decimalPlaces == 0) {
            return amount.setScale(0, RoundingMode.DOWN);
        }
        return amount.setScale(decimalPlaces, RoundingMode.HALF_UP);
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

    public BigDecimal normalizeMaxExchangeAmount(final BigDecimal amount) {
        if (amount == null) {
            return BigDecimal.ZERO;
        }
        if (maxExchangeAmount == null || maxExchangeAmount.signum() < 0) {
            return amount;
        }
        return amount.min(maxExchangeAmount);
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

    public BigDecimal startBalance() {
        return startBalance;
    }

    public void setStartBalance(final BigDecimal startBalance) {
        this.startBalance = nz(startBalance);
    }

    public BigDecimal minBalance() {
        return minBalance;
    }

    public void setMinBalance(final BigDecimal minBalance) {
        this.minBalance = nz(minBalance);
    }

    public BigDecimal maxBalance() {
        return maxBalance;
    }

    public void setMaxBalance(final BigDecimal maxBalance) {
        this.maxBalance = nz(maxBalance);
    }

    public BigDecimal exchangeRate() {
        return exchangeRate;
    }

    public void setExchangeRate(final BigDecimal exchangeRate) {
        this.exchangeRate = exchangeRate;
    }

    public BigDecimal exchangeSpreadPercent() {
        return exchangeSpreadPercent;
    }

    public void setExchangeSpreadPercent(final BigDecimal exchangeSpreadPercent) {
        this.exchangeSpreadPercent = exchangeSpreadPercent;
    }

    public BigDecimal payFeePercent() {
        return payFeePercent;
    }

    public void setPayFeePercent(final BigDecimal payFeePercent) {
        this.payFeePercent = payFeePercent;
    }

    public BigDecimal payFeeFixed() {
        return payFeeFixed;
    }

    public void setPayFeeFixed(final BigDecimal payFeeFixed) {
        this.payFeeFixed = payFeeFixed;
    }

    public BigDecimal payTaxPercent() {
        return payTaxPercent;
    }

    public void setPayTaxPercent(final BigDecimal payTaxPercent) {
        this.payTaxPercent = payTaxPercent;
    }

    public BigDecimal exchangeFeePercent() {
        return exchangeFeePercent;
    }

    public void setExchangeFeePercent(final BigDecimal exchangeFeePercent) {
        this.exchangeFeePercent = exchangeFeePercent;
    }

    public BigDecimal depositFeePercent() {
        return depositFeePercent;
    }

    public void setDepositFeePercent(final BigDecimal depositFeePercent) {
        this.depositFeePercent = depositFeePercent;
    }

    public BigDecimal withdrawBankFeePercent() {
        return withdrawBankFeePercent;
    }

    public void setWithdrawBankFeePercent(final BigDecimal withdrawBankFeePercent) {
        this.withdrawBankFeePercent = withdrawBankFeePercent;
    }

    public BigDecimal withdrawItemFeePercent() {
        return withdrawItemFeePercent;
    }

    public void setWithdrawItemFeePercent(final BigDecimal withdrawItemFeePercent) {
        this.withdrawItemFeePercent = withdrawItemFeePercent;
    }

    public BigDecimal minPayAmount() {
        return minPayAmount;
    }

    public void setMinPayAmount(final BigDecimal minPayAmount) {
        this.minPayAmount = minPayAmount;
    }

    public BigDecimal maxPayAmount() {
        return maxPayAmount;
    }

    public void setMaxPayAmount(final BigDecimal maxPayAmount) {
        this.maxPayAmount = maxPayAmount;
    }

    public BigDecimal minExchangeAmount() {
        return minExchangeAmount;
    }

    public void setMinExchangeAmount(final BigDecimal minExchangeAmount) {
        this.minExchangeAmount = minExchangeAmount;
    }

    public BigDecimal maxExchangeAmount() {
        return maxExchangeAmount;
    }

    public void setMaxExchangeAmount(final BigDecimal maxExchangeAmount) {
        this.maxExchangeAmount = maxExchangeAmount;
    }

    public BigDecimal minWithdrawAmount() {
        return minWithdrawAmount;
    }

    public void setMinWithdrawAmount(final BigDecimal minWithdrawAmount) {
        this.minWithdrawAmount = minWithdrawAmount;
    }

    public BigDecimal maxWithdrawAmount() {
        return maxWithdrawAmount;
    }

    public void setMaxWithdrawAmount(final BigDecimal maxWithdrawAmount) {
        this.maxWithdrawAmount = maxWithdrawAmount;
    }

    public BigDecimal minDepositAmount() {
        return minDepositAmount;
    }

    public void setMinDepositAmount(final BigDecimal minDepositAmount) {
        this.minDepositAmount = minDepositAmount;
    }

    public BigDecimal maxDepositAmount() {
        return maxDepositAmount;
    }

    public void setMaxDepositAmount(final BigDecimal maxDepositAmount) {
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

    public ItemStack toItemStack(final BigDecimal amount) {
        final NightItem item = NightItem.fromType(itemMaterial());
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
            meta.getPersistentDataContainer().set(KEY_AMOUNT, PersistentDataType.STRING,
                    amount == null ? "0" : amount.stripTrailingZeros().toPlainString());
            meta.setMaxStackSize(1);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private String applyPlaceholders(final String template, final BigDecimal amount) {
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
        return itemMaterial != null && itemMaterial.isItem() ? itemMaterial : Material.SUNFLOWER;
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
        return 31 + (id == null ? 0 : id.hashCode());
    }

    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        final Currency other = (Currency) obj;
        return id != null && id.equals(other.id);
    }

    @Override
    public String toString() {
        return "Currency [id=" + id + ", name=" + name + ", symbol=" + symbol + ", decimalPlaces=" + decimalPlaces
                + ", primary=" + primary + ", enabled=" + enabled + ", startBalance=" + startBalance + ", minBalance="
                + minBalance + ", maxBalance=" + maxBalance + ", exchangeRate=" + exchangeRate + "]";
    }
}
