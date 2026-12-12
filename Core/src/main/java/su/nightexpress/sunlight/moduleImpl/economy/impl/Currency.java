package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.util.Locale;

public class Currency {

    private String id;
    private String name;
    private String namePlural;
    private String symbol;
    private String format;

    private boolean decimals;
    private boolean primary;
    private boolean enabled;
    private boolean exchangeAllowed;
    private boolean leaderboardEnabled;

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
    private double withdrawFeePercent = -1D;

    // Per-currency operation limits (-1 disables)
    private double minPayAmount = -1D;
    private double maxPayAmount = -1D;
    private double minExchangeAmount = -1D;
    private double maxExchangeAmount = -1D;
    private double minWithdrawAmount = -1D;
    private double maxWithdrawAmount = -1D;

    // Permission/ownership controls (empty => no extra restriction beyond module
    // perms)
    private String transferPermission = "";
    private String receivePermission = "";
    private String ownPermission = "";

    // No-arg constructor for Gson deserialization.
    @SuppressWarnings("unused")
    private Currency() {
    }

    public Currency(final String id, final String name, final String namePlural, final String symbol,
            final String format,
            final boolean decimals, final boolean primary, final boolean enabled, final boolean exchangeAllowed,
            final boolean leaderboardEnabled, final double startBalance, final double minBalance,
            final double maxBalance) {
        this.id = id.toLowerCase(Locale.ROOT);
        this.name = name;
        this.namePlural = namePlural;
        this.symbol = symbol;
        this.format = format;
        this.decimals = decimals;
        this.primary = primary;
        this.enabled = enabled;
        this.exchangeAllowed = exchangeAllowed;
        this.leaderboardEnabled = leaderboardEnabled;
        this.startBalance = startBalance;
        this.minBalance = minBalance;
        this.maxBalance = maxBalance;
    }

    public static Currency createDefault() {
        return new Currency("coins", "Coin", "Coins", "$", "%symbol%%amount%", false, true, true, true, true, 0D, 0D,
                1_000_000_000D);
    }

    public static String prepare(final String currencyId) {
        if (currencyId == null || currencyId.isEmpty()) {
            return "";
        }
        return currencyId.trim().toLowerCase(Locale.ROOT);
    }

    public String format(final double amount) {
        final String num = this.decimals ? String.format(Locale.US, "%.2f", amount)
                : String.valueOf(Math.round(amount));
        return this.format.replace("%symbol%", this.symbol == null ? "" : this.symbol)
                .replace("%amount%", num)
                .replace("%name%", Math.abs(amount - 1D) < 1e-9 ? this.name : this.namePlural)
                .replace("%id%", this.id);
    }

    public double normalize(final double amount) {
        double value = this.decimals ? Math.round(amount * 100D) / 100D : Math.floor(amount);
        if (value < this.minBalance) {
            value = this.minBalance;
        }
        if (value > this.maxBalance) {
            value = this.maxBalance;
        }
        return value;
    }

    public boolean isUsable() {
        return this.enabled;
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

    public boolean isDecimals() {
        return decimals;
    }

    public void setDecimals(final boolean decimals) {
        this.decimals = decimals;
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

    public double withdrawFeePercent() {
        return withdrawFeePercent;
    }

    public void setWithdrawFeePercent(final double withdrawFeePercent) {
        this.withdrawFeePercent = withdrawFeePercent;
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

    public String getTransferPermission() {
        return transferPermission == null ? "" : transferPermission;
    }

    public void setTransferPermission(final String transferPermission) {
        this.transferPermission = transferPermission;
    }

    public String getReceivePermission() {
        return receivePermission == null ? "" : receivePermission;
    }

    public void setReceivePermission(final String receivePermission) {
        this.receivePermission = receivePermission;
    }

    public String getOwnPermission() {
        return ownPermission == null ? "" : ownPermission;
    }

    public void setOwnPermission(final String ownPermission) {
        this.ownPermission = ownPermission;
    }
}
