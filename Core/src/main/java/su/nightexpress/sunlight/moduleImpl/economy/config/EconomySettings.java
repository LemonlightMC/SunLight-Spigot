package su.nightexpress.sunlight.moduleImpl.economy.config;

import su.nightexpress.nightcore.configuration.AbstractConfig;
import su.nightexpress.nightcore.configuration.ConfigProperty;
import su.nightexpress.nightcore.configuration.ConfigTypes;

import java.util.*;

public class EconomySettings extends AbstractConfig {

    private final ConfigProperty<Integer> dataSaveInterval = this.addProperty(ConfigTypes.INT, "Data.Save_Interval", 60,
            "How often (seconds) dirty economy data is flushed to storage.");
    private final ConfigProperty<Integer> baltopRefreshInterval = this.addProperty(ConfigTypes.INT, "Baltop.Refresh_Interval", 300,
            "How often (seconds) leaderboards are recalculated.");
    private final ConfigProperty<Integer> baltopSize = this.addProperty(ConfigTypes.INT, "Baltop.Size", 10,
            "Number of entries shown in baltop.");
    private final ConfigProperty<Integer> historyPageSize = this.addProperty(ConfigTypes.INT, "History.Page_Size", 10,
            "Transactions per page in history views.");
    private final ConfigProperty<Integer> historyRetention = this.addProperty(ConfigTypes.INT, "History.Retention", 5000,
            "Maximum transaction records kept in memory/storage (older pruned).");

    private final ConfigProperty<Boolean> offlinePayments = this.addProperty(ConfigTypes.BOOLEAN, "Payments.Allow_Offline", true,
            "Allow /pay to offline players.");
    private final ConfigProperty<Boolean> allowSelfPay = this.addProperty(ConfigTypes.BOOLEAN, "Payments.Allow_Self", false,
            "Allow paying yourself (usually false).");
    private final ConfigProperty<Boolean> trustedModeEnabled = this.addProperty(ConfigTypes.BOOLEAN, "Payments.Trusted_Mode_Enabled", true,
            "Allow players to restrict incoming payments to trusted players only.");

    // Global/default fees/taxes (currency can override when set >= 0)
    private final ConfigProperty<Double> paymentTaxPercent = this.addProperty(ConfigTypes.DOUBLE, "Fees.Payments.Tax_Percent", 0D,
            "Percent tax applied to payments (0-100).");
    private final ConfigProperty<Double> paymentFeeFixed = this.addProperty(ConfigTypes.DOUBLE, "Fees.Payments.Fee_Fixed", 0D,
            "Fixed fee applied to payments.");
    private final ConfigProperty<Double> paymentFeePercent = this.addProperty(ConfigTypes.DOUBLE, "Fees.Payments.Fee_Percent", 0D,
            "Percent fee applied to payments (0-100).");
    private final ConfigProperty<Double> exchangeFeePercent = this.addProperty(ConfigTypes.DOUBLE, "Fees.Exchange.Fee_Percent", 0D,
            "Percent fee applied to currency exchange (0-100).");
    private final ConfigProperty<Double> depositFeePercent = this.addProperty(ConfigTypes.DOUBLE, "Fees.Deposit.Fee_Percent", 0D,
            "Percent fee applied to bank deposits (0-100).");
    private final ConfigProperty<Double> withdrawFeePercent = this.addProperty(ConfigTypes.DOUBLE, "Fees.Withdraw.Fee_Percent", 0D,
            "Percent fee applied to bank withdrawals (0-100).");

    // Global operation limits/cooldowns (-1 or 0 disables as noted)
    private final ConfigProperty<Double> payMinAmount = this.addProperty(ConfigTypes.DOUBLE, "Limits.Pay.Min_Amount", 0.01D, "Minimum /pay amount.");
    private final ConfigProperty<Double> payMaxAmount = this.addProperty(ConfigTypes.DOUBLE, "Limits.Pay.Max_Amount", -1D, "Maximum /pay amount (-1 disables).");
    private final ConfigProperty<Double> payDailyLimit = this.addProperty(ConfigTypes.DOUBLE, "Limits.Pay.Daily_Amount", -1D, "Max total amount a player can send per day (-1 disables).");
    private final ConfigProperty<Integer> payDailyCount = this.addProperty(ConfigTypes.INT, "Limits.Pay.Daily_Count", -1, "Max number of payments per day (-1 disables).");
    private final ConfigProperty<Integer> payCooldownSeconds = this.addProperty(ConfigTypes.INT, "Limits.Pay.Cooldown_Seconds", 0, "Cooldown between payments in seconds (0 disables).");

    private final ConfigProperty<Double> exchangeMinAmount = this.addProperty(ConfigTypes.DOUBLE, "Limits.Exchange.Min_Amount", 0.01D, "Minimum exchange amount.");
    private final ConfigProperty<Double> exchangeMaxAmount = this.addProperty(ConfigTypes.DOUBLE, "Limits.Exchange.Max_Amount", -1D, "Maximum exchange amount (-1 disables).");
    private final ConfigProperty<Double> exchangeDailyLimit = this.addProperty(ConfigTypes.DOUBLE, "Limits.Exchange.Daily_Amount", -1D, "Max total exchange amount per day (-1 disables).");

    private final ConfigProperty<Double> withdrawMinAmount = this.addProperty(ConfigTypes.DOUBLE, "Limits.Withdraw.Min_Amount", 0.01D, "Minimum bank/item withdraw amount.");
    private final ConfigProperty<Double> withdrawMaxAmount = this.addProperty(ConfigTypes.DOUBLE, "Limits.Withdraw.Max_Amount", -1D, "Maximum bank/item withdraw amount (-1 disables).");

    private final ConfigProperty<Double> confirmThresholdAmount = this.addProperty(ConfigTypes.DOUBLE, "Confirmations.Large_Amount_Threshold", 10000D,
            "Operations with gross amount >= this value require confirmation (0 disables).");
    private final ConfigProperty<Integer> confirmTimeoutSeconds = this.addProperty(ConfigTypes.INT, "Confirmations.Timeout_Seconds", 30,
            "How long a pending confirmation stays valid.");

    private final ConfigProperty<Boolean> loggingEnabled = this.addProperty(ConfigTypes.BOOLEAN, "Logging.Enabled", true,
            "Write committed transactions to transactions.log.");
    private final ConfigProperty<String> logFileName = this.addProperty(ConfigTypes.STRING, "Logging.File", "transactions.log",
            "Transaction log file name (stored in module folder).");

    private final ConfigProperty<Boolean> multiServerEnabled = this.addProperty(ConfigTypes.BOOLEAN, "MultiServer.Enabled", false,
            "Enable multi-server synchronization features.");
    private final ConfigProperty<String> serverId = this.addProperty(ConfigTypes.STRING, "MultiServer.Server_Id", "local",
            "Unique id of this server instance for logs/sync.");

    private final ConfigProperty<Integer> maxBanksPerPlayer = this.addProperty(ConfigTypes.INT, "Banks.Max_Per_Player", 1,
            "Maximum number of banks a player can own.");
    private final ConfigProperty<Double> bankInterestPercent = this.addProperty(ConfigTypes.DOUBLE, "Banks.Interest.Percent", 0D,
            "Periodic interest percent for bank balances (0 disables).");
    private final ConfigProperty<Integer> bankInterestInterval = this.addProperty(ConfigTypes.INT, "Banks.Interest.Interval_Seconds", 3600,
            "Interest payout interval in seconds.");
    private final ConfigProperty<Double> bankInterestCap = this.addProperty(ConfigTypes.DOUBLE, "Banks.Interest.Cap_Per_Payout", -1D,
            "Maximum interest amount per payout per bank/currency (-1 disables).");
    private final ConfigProperty<Double> bankUpkeepPercent = this.addProperty(ConfigTypes.DOUBLE, "Banks.Upkeep.Percent", 0D,
            "Periodic upkeep/tax percent taken from bank balances (0 disables).");
    private final ConfigProperty<Integer> bankUpkeepInterval = this.addProperty(ConfigTypes.INT, "Banks.Upkeep.Interval_Seconds", 86400,
            "Upkeep interval in seconds.");

    // Sinks/rewards/treasury
    private final ConfigProperty<Boolean> treasuryEnabled = this.addProperty(ConfigTypes.BOOLEAN, "Treasury.Enabled", false,
            "Collect eligible fees/taxes into a server treasury bank.");
    private final ConfigProperty<String> treasuryBankId = this.addProperty(ConfigTypes.STRING, "Treasury.Bank_Id", "server-treasury",
            "Bank id used as treasury when enabled.");
    private final ConfigProperty<String> treasuryBankName = this.addProperty(ConfigTypes.STRING, "Treasury.Bank_Name", "Server Treasury",
            "Display name for treasury bank when auto-created.");

    private final ConfigProperty<Boolean> salaryEnabled = this.addProperty(ConfigTypes.BOOLEAN, "Rewards.Salary.Enabled", false,
            "Enable periodic salary payouts by permission group mapping.");
    private final ConfigProperty<Integer> salaryInterval = this.addProperty(ConfigTypes.INT, "Rewards.Salary.Interval_Seconds", 3600,
            "Salary payout interval in seconds.");
    private final ConfigProperty<String> salaryCurrency = this.addProperty(ConfigTypes.STRING, "Rewards.Salary.Currency", "coins",
            "Currency id used for salary payouts.");

    private final ConfigProperty<Boolean> dailyRewardEnabled = this.addProperty(ConfigTypes.BOOLEAN, "Rewards.Daily.Enabled", false,
            "Enable daily login reward.");
    private final ConfigProperty<String> dailyRewardCurrency = this.addProperty(ConfigTypes.STRING, "Rewards.Daily.Currency", "coins",
            "Currency id used for daily reward.");
    private final ConfigProperty<Double> dailyRewardAmount = this.addProperty(ConfigTypes.DOUBLE, "Rewards.Daily.Amount", 100D,
            "Daily reward amount.");

    // Alerts/reporting basics
    private final ConfigProperty<Double> alertLargeAmount = this.addProperty(ConfigTypes.DOUBLE, "Alerts.Large_Amount", 100000D,
            "Log/flag transactions with gross amount >= this value (0 disables).");
    private final ConfigProperty<Integer> alertRapidCount = this.addProperty(ConfigTypes.INT, "Alerts.Rapid_Transfer.Count", 10,
            "Flag when actor performs >= this many transfers within window (0 disables).");
    private final ConfigProperty<Integer> alertRapidWindowSeconds = this.addProperty(ConfigTypes.INT, "Alerts.Rapid_Transfer.Window_Seconds", 60,
            "Window for rapid transfer alerts.");

    private final ConfigProperty<Set<String>> baltopExcluded = this.addProperty(ConfigTypes.STRING_SET_LOWER_CASE, "Baltop.Excluded_Names",
            Set.of(), "Player names excluded from baltop (case-insensitive).");

    public int getDataSaveInterval() { return this.dataSaveInterval.get(); }
    public int getBaltopRefreshInterval() { return this.baltopRefreshInterval.get(); }
    public int getBaltopSize() { return this.baltopSize.get(); }
    public int getHistoryPageSize() { return this.historyPageSize.get(); }
    public int getHistoryRetention() { return Math.max(100, this.historyRetention.get()); }

    public boolean isOfflinePayments() { return this.offlinePayments.get(); }
    public boolean isAllowSelfPay() { return this.allowSelfPay.get(); }
    public boolean isTrustedModeEnabled() { return this.trustedModeEnabled.get(); }

    public double getPaymentTaxPercent() { return this.paymentTaxPercent.get(); }
    public double getPaymentFeeFixed() { return this.paymentFeeFixed.get(); }
    public double getPaymentFeePercent() { return this.paymentFeePercent.get(); }
    public double getExchangeFeePercent() { return this.exchangeFeePercent.get(); }
    public double getDepositFeePercent() { return this.depositFeePercent.get(); }
    public double getWithdrawFeePercent() { return this.withdrawFeePercent.get(); }

    public double getPayMinAmount() { return this.payMinAmount.get(); }
    public double getPayMaxAmount() { return this.payMaxAmount.get(); }
    public double getPayDailyLimit() { return this.payDailyLimit.get(); }
    public int getPayDailyCount() { return this.payDailyCount.get(); }
    public int getPayCooldownSeconds() { return this.payCooldownSeconds.get(); }

    public double getExchangeMinAmount() { return this.exchangeMinAmount.get(); }
    public double getExchangeMaxAmount() { return this.exchangeMaxAmount.get(); }
    public double getExchangeDailyLimit() { return this.exchangeDailyLimit.get(); }

    public double getWithdrawMinAmount() { return this.withdrawMinAmount.get(); }
    public double getWithdrawMaxAmount() { return this.withdrawMaxAmount.get(); }

    public double getConfirmThresholdAmount() { return this.confirmThresholdAmount.get(); }
    public int getConfirmTimeoutSeconds() { return this.confirmTimeoutSeconds.get(); }

    public boolean isLoggingEnabled() { return this.loggingEnabled.get(); }
    public String getLogFileName() { return this.logFileName.get(); }

    public boolean isMultiServerEnabled() { return this.multiServerEnabled.get(); }
    public String getServerId() { return this.serverId.get(); }

    public int getMaxBanksPerPlayer() { return this.maxBanksPerPlayer.get(); }
    public double getBankInterestPercent() { return this.bankInterestPercent.get(); }
    public int getBankInterestInterval() { return this.bankInterestInterval.get(); }
    public double getBankInterestCap() { return this.bankInterestCap.get(); }
    public double getBankUpkeepPercent() { return this.bankUpkeepPercent.get(); }
    public int getBankUpkeepInterval() { return this.bankUpkeepInterval.get(); }

    public boolean isTreasuryEnabled() { return this.treasuryEnabled.get(); }
    public String getTreasuryBankId() { return this.treasuryBankId.get(); }
    public String getTreasuryBankName() { return this.treasuryBankName.get(); }

    public boolean isSalaryEnabled() { return this.salaryEnabled.get(); }
    public int getSalaryInterval() { return this.salaryInterval.get(); }
    public String getSalaryCurrency() { return this.salaryCurrency.get(); }
    public boolean isDailyRewardEnabled() { return this.dailyRewardEnabled.get(); }
    public String getDailyRewardCurrency() { return this.dailyRewardCurrency.get(); }
    public double getDailyRewardAmount() { return this.dailyRewardAmount.get(); }

    public double getAlertLargeAmount() { return this.alertLargeAmount.get(); }
    public int getAlertRapidCount() { return this.alertRapidCount.get(); }
    public int getAlertRapidWindowSeconds() { return this.alertRapidWindowSeconds.get(); }

    public Set<String> getBaltopExcluded() { return this.baltopExcluded.get(); }

    public Map<String, Object> asEditableMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("Payments.Allow_Offline", this.offlinePayments.get());
        map.put("Fees.Payments.Tax_Percent", this.paymentTaxPercent.get());
        map.put("Fees.Payments.Fee_Percent", this.paymentFeePercent.get());
        map.put("Fees.Payments.Fee_Fixed", this.paymentFeeFixed.get());
        map.put("Fees.Exchange.Fee_Percent", this.exchangeFeePercent.get());
        map.put("Fees.Deposit.Fee_Percent", this.depositFeePercent.get());
        map.put("Fees.Withdraw.Fee_Percent", this.withdrawFeePercent.get());
        map.put("Confirmations.Large_Amount_Threshold", this.confirmThresholdAmount.get());
        map.put("Logging.Enabled", this.loggingEnabled.get());
        map.put("Banks.Interest.Percent", this.bankInterestPercent.get());
        map.put("Banks.Upkeep.Percent", this.bankUpkeepPercent.get());
        map.put("Treasury.Enabled", this.treasuryEnabled.get());
        return map;
    }
}
