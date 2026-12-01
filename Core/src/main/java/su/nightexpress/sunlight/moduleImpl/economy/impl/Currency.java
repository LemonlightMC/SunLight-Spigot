package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.util.Locale;

public class Currency {

    private final String id;
    private String name;
    private String namePlural;
    private String symbol;
    private String format;
    private boolean decimals;
    private boolean primary;
    private boolean enabled;
    private boolean exchangeAllowed;
    private boolean leaderboardEnabled;
    private double startBalance;
    private double minBalance;
    private double maxBalance;

    // Exchange/value
    private double exchangeRate = 1D; // value relative to base; conversion uses fromRate/toRate
    private double exchangeSpreadPercent = 0D;

    // Per-currency fees/taxes (override/global defaults when >= 0; -1 means use global)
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

    // Permission/ownership controls (empty => no extra restriction beyond module perms)
    private String transferPermission = "";
    private String receivePermission = "";
    private String ownPermission = "";

    // Temporary/event currency
    private long expiresAt = 0L; // epoch millis, 0 = never

    public Currency(String id, String name, String namePlural, String symbol, String format,
                    boolean decimals, boolean primary, boolean enabled, boolean exchangeAllowed,
                    boolean leaderboardEnabled, double startBalance, double minBalance, double maxBalance) {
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
        return new Currency("coins", "Coin", "Coins", "$", "%symbol%%amount%", false, true, true, true, true, 0D, 0D, 1_000_000_000D);
    }

    public String format(double amount) {
        String num = this.decimals ? String.format(Locale.US, "%.2f", amount) : String.valueOf(Math.round(amount));
        return this.format.replace("%symbol%", this.symbol == null ? "" : this.symbol)
                .replace("%amount%", num)
                .replace("%name%", Math.abs(amount - 1D) < 1e-9 ? this.name : this.namePlural)
                .replace("%id%", this.id);
    }

    public double normalize(double amount) {
        double value = this.decimals ? Math.round(amount * 100D) / 100D : Math.floor(amount);
        if (value < this.minBalance) value = this.minBalance;
        if (value > this.maxBalance) value = this.maxBalance;
        return value;
    }

    public boolean isExpired() {
        return this.expiresAt > 0L && System.currentTimeMillis() >= this.expiresAt;
    }

    public boolean isUsable() {
        return this.enabled && !this.isExpired();
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getNamePlural() { return namePlural; }
    public void setNamePlural(String namePlural) { this.namePlural = namePlural; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getFormat() { return format; }
    public void setFormat(String format) { this.format = format; }
    public boolean isDecimals() { return decimals; }
    public void setDecimals(boolean decimals) { this.decimals = decimals; }
    public boolean isPrimary() { return primary; }
    public void setPrimary(boolean primary) { this.primary = primary; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isExchangeAllowed() { return exchangeAllowed; }
    public void setExchangeAllowed(boolean exchangeAllowed) { this.exchangeAllowed = exchangeAllowed; }
    public boolean isLeaderboardEnabled() { return leaderboardEnabled; }
    public void setLeaderboardEnabled(boolean leaderboardEnabled) { this.leaderboardEnabled = leaderboardEnabled; }
    public double getStartBalance() { return startBalance; }
    public void setStartBalance(double startBalance) { this.startBalance = startBalance; }
    public double getMinBalance() { return minBalance; }
    public void setMinBalance(double minBalance) { this.minBalance = minBalance; }
    public double getMaxBalance() { return maxBalance; }
    public void setMaxBalance(double maxBalance) { this.maxBalance = maxBalance; }

    public double getExchangeRate() { return exchangeRate <= 0D ? 1D : exchangeRate; }
    public void setExchangeRate(double exchangeRate) { this.exchangeRate = exchangeRate; }
    public double getExchangeSpreadPercent() { return Math.max(0D, exchangeSpreadPercent); }
    public void setExchangeSpreadPercent(double exchangeSpreadPercent) { this.exchangeSpreadPercent = exchangeSpreadPercent; }

    public double getPayFeePercent() { return payFeePercent; }
    public void setPayFeePercent(double payFeePercent) { this.payFeePercent = payFeePercent; }
    public double getPayFeeFixed() { return payFeeFixed; }
    public void setPayFeeFixed(double payFeeFixed) { this.payFeeFixed = payFeeFixed; }
    public double getPayTaxPercent() { return payTaxPercent; }
    public void setPayTaxPercent(double payTaxPercent) { this.payTaxPercent = payTaxPercent; }
    public double getExchangeFeePercent() { return exchangeFeePercent; }
    public void setExchangeFeePercent(double exchangeFeePercent) { this.exchangeFeePercent = exchangeFeePercent; }
    public double getDepositFeePercent() { return depositFeePercent; }
    public void setDepositFeePercent(double depositFeePercent) { this.depositFeePercent = depositFeePercent; }
    public double getWithdrawFeePercent() { return withdrawFeePercent; }
    public void setWithdrawFeePercent(double withdrawFeePercent) { this.withdrawFeePercent = withdrawFeePercent; }

    public double getMinPayAmount() { return minPayAmount; }
    public void setMinPayAmount(double minPayAmount) { this.minPayAmount = minPayAmount; }
    public double getMaxPayAmount() { return maxPayAmount; }
    public void setMaxPayAmount(double maxPayAmount) { this.maxPayAmount = maxPayAmount; }
    public double getMinExchangeAmount() { return minExchangeAmount; }
    public void setMinExchangeAmount(double minExchangeAmount) { this.minExchangeAmount = minExchangeAmount; }
    public double getMaxExchangeAmount() { return maxExchangeAmount; }
    public void setMaxExchangeAmount(double maxExchangeAmount) { this.maxExchangeAmount = maxExchangeAmount; }
    public double getMinWithdrawAmount() { return minWithdrawAmount; }
    public void setMinWithdrawAmount(double minWithdrawAmount) { this.minWithdrawAmount = minWithdrawAmount; }
    public double getMaxWithdrawAmount() { return maxWithdrawAmount; }
    public void setMaxWithdrawAmount(double maxWithdrawAmount) { this.maxWithdrawAmount = maxWithdrawAmount; }

    public String getTransferPermission() { return transferPermission == null ? "" : transferPermission; }
    public void setTransferPermission(String transferPermission) { this.transferPermission = transferPermission; }
    public String getReceivePermission() { return receivePermission == null ? "" : receivePermission; }
    public void setReceivePermission(String receivePermission) { this.receivePermission = receivePermission; }
    public String getOwnPermission() { return ownPermission == null ? "" : ownPermission; }
    public void setOwnPermission(String ownPermission) { this.ownPermission = ownPermission; }

    public long getExpiresAt() { return expiresAt; }
    public void setExpiresAt(long expiresAt) { this.expiresAt = expiresAt; }
}
