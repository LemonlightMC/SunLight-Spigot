package su.nightexpress.sunlight.moduleImpl.economy.config;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import su.nightexpress.nightcore.configuration.AbstractConfig;
import su.nightexpress.nightcore.configuration.ConfigProperty;
import su.nightexpress.nightcore.configuration.ConfigTypes;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm;

public class EconomySettings extends AbstractConfig {

        private final ConfigProperty<Integer> dataSaveInterval = this.addProperty(ConfigTypes.INT, "Data.Save_Interval",
                        60,
                        "How often (seconds) dirty economy data is flushed to storage.");
        private final ConfigProperty<Integer> baltopRefreshInterval = this.addProperty(ConfigTypes.INT,
                        "Baltop.Refresh_Interval", 300,
                        "How often (seconds) leaderboards are recalculated.");
        private final ConfigProperty<Integer> baltopSize = this.addProperty(ConfigTypes.INT, "Baltop.Size", 10,
                        "Number of entries shown in baltop.");
        private final ConfigProperty<Integer> historyPageSize = this.addProperty(ConfigTypes.INT, "History.Page_Size",
                        10,
                        "Transactions per page in history views.");

        // Storage (eco module owns its DB; no backwards compat with old schema).
        private final ConfigProperty<String> dbType = this.addProperty(ConfigTypes.STRING, "Storage.Type", "SQLITE",
                        "Database type: SQLITE, MYSQL, or POSTGRES.");
        private final ConfigProperty<String> dbSqliteFile = this.addProperty(ConfigTypes.STRING, "Storage.Sqlite.File",
                        "economy.db", "SQLite file name (inside the economy module folder).");

        private final ConfigProperty<String> dbHost = this.addProperty(ConfigTypes.STRING, "Storage.MySQL.Host",
                        "127.0.0.1", "MySQL host.");
        private final ConfigProperty<Integer> dbPort = this.addProperty(ConfigTypes.INT, "Storage.MySQL.Port", 3306,
                        "MySQL port.");
        private final ConfigProperty<String> dbDatabase = this.addProperty(ConfigTypes.STRING, "Storage.MySQL.Database",
                        "sunlight", "MySQL database name.");
        private final ConfigProperty<String> dbUsername = this.addProperty(ConfigTypes.STRING, "Storage.MySQL.Username",
                        "root", "MySQL username.");
        private final ConfigProperty<String> dbPassword = this.addProperty(ConfigTypes.STRING, "Storage.MySQL.Password",
                        "", "MySQL password.");
        private final ConfigProperty<Boolean> dbSsl = this.addProperty(ConfigTypes.BOOLEAN, "Storage.MySQL.SSL", false,
                        "Enable SSL for MySQL.");
        private final ConfigProperty<Integer> dbPoolSize = this.addProperty(ConfigTypes.INT, "Storage.MySQL.PoolSize",
                        10, "MySQL HikariCP maximum pool size.");

        private final ConfigProperty<String> pgHost = this.addProperty(ConfigTypes.STRING, "Storage.PostgreSQL.Host",
                        "127.0.0.1", "PostgreSQL host.");
        private final ConfigProperty<Integer> pgPort = this.addProperty(ConfigTypes.INT, "Storage.PostgreSQL.Port", 5432,
                        "PostgreSQL port.");
        private final ConfigProperty<String> pgDatabase = this.addProperty(ConfigTypes.STRING, "Storage.PostgreSQL.Database",
                        "sunlight", "PostgreSQL database name.");
        private final ConfigProperty<String> pgUsername = this.addProperty(ConfigTypes.STRING, "Storage.PostgreSQL.Username",
                        "postgres", "PostgreSQL username.");
        private final ConfigProperty<String> pgPassword = this.addProperty(ConfigTypes.STRING, "Storage.PostgreSQL.Password",
                        "", "PostgreSQL password.");
        private final ConfigProperty<Boolean> pgSsl = this.addProperty(ConfigTypes.BOOLEAN, "Storage.PostgreSQL.SSL", false,
                        "Enable SSL for PostgreSQL.");
        private final ConfigProperty<Integer> pgPoolSize = this.addProperty(ConfigTypes.INT, "Storage.PostgreSQL.PoolSize",
                        10, "PostgreSQL HikariCP maximum pool size.");
        private final ConfigProperty<Integer> cacheAccountMaxSize = this.addProperty(ConfigTypes.INT,
                        "Storage.Cache.Account_Max_Size", 10000,
                        "Max cached player accounts (LRU eviction; dirty entries are flushed before eviction).");
        private final ConfigProperty<Integer> cacheAccountTtlMinutes = this.addProperty(ConfigTypes.INT,
                        "Storage.Cache.Account_TTL_Minutes", 30,
                        "How long (minutes) an unused cached account stays in memory (0 disables TTL).");

        private final ConfigProperty<Boolean> offlinePayments = this.addProperty(ConfigTypes.BOOLEAN,
                        "Payments.Allow_Offline", true,
                        "Allow /pay to offline players.");
        private final ConfigProperty<Boolean> allowSelfPay = this.addProperty(ConfigTypes.BOOLEAN,
                        "Payments.Allow_Self", false,
                        "Allow paying yourself (usually false).");
        private final ConfigProperty<Boolean> trustedModeEnabled = this.addProperty(ConfigTypes.BOOLEAN,
                        "Payments.Trusted_Mode_Enabled", true,
                        "Allow players to restrict incoming payments to trusted players only.");

        // Global/default fees/taxes (currency can override when set >= 0)
        private final ConfigProperty<Double> paymentTaxPercent = this.addProperty(ConfigTypes.DOUBLE,
                        "Fees.Payments.Tax_Percent", 0D,
                        "Percent tax applied to payments (0-100).");
        private final ConfigProperty<Double> paymentFeeFixed = this.addProperty(ConfigTypes.DOUBLE,
                        "Fees.Payments.Fee_Fixed", 0D,
                        "Fixed fee applied to payments.");
        private final ConfigProperty<Double> paymentFeePercent = this.addProperty(ConfigTypes.DOUBLE,
                        "Fees.Payments.Fee_Percent", 0D,
                        "Percent fee applied to payments (0-100).");
        private final ConfigProperty<Double> exchangeFeePercent = this.addProperty(ConfigTypes.DOUBLE,
                        "Fees.Exchange.Fee_Percent", 0D,
                        "Percent fee applied to currency exchange (0-100).");
        private final ConfigProperty<String> exchangeSpreadDestination = this.addProperty(ConfigTypes.STRING,
                        "Fees.Exchange.Spread_Destination", "DESTROY",
                        "Where exchange spread goes: DESTROY or TREASURY.");
        private final ConfigProperty<Double> depositFeePercent = this.addProperty(ConfigTypes.DOUBLE,
                        "Fees.Deposit.Fee_Percent", 0D,
                        "Percent fee applied to bank deposits (0-100).");
        private final ConfigProperty<Double> withdrawBankFeePercent = this.addProperty(ConfigTypes.DOUBLE,
                        "Fees.WithdrawBank.Fee_Percent", 0D,
                        "Percent fee applied to bank withdrawals (0-100).");
        private final ConfigProperty<Double> withdrawItemFeePercent = this.addProperty(ConfigTypes.DOUBLE,
                        "Fees.WithdrawItem.Fee_Percent", 0D,
                        "Percent fee applied to item withdrawals (0-100).");
        // Global operation limits/cooldowns (-1 or 0 disables as noted)
        private final ConfigProperty<Double> payMinAmount = this.addProperty(ConfigTypes.DOUBLE,
                        "Limits.Pay.Min_Amount", 0.01D, "Minimum /pay amount.");
        private final ConfigProperty<Double> payMaxAmount = this.addProperty(ConfigTypes.DOUBLE,
                        "Limits.Pay.Max_Amount", -1D, "Maximum /pay amount (-1 disables).");
        private final ConfigProperty<Double> payDailyLimit = this.addProperty(ConfigTypes.DOUBLE,
                        "Limits.Pay.Daily_Amount", -1D, "Max total amount a player can send per day (-1 disables).");
        private final ConfigProperty<Integer> payDailyCount = this.addProperty(ConfigTypes.INT,
                        "Limits.Pay.Daily_Count", -1, "Max number of payments per day (-1 disables).");
        private final ConfigProperty<Double> exchangeMinAmount = this.addProperty(ConfigTypes.DOUBLE,
                        "Limits.Exchange.Min_Amount", 0.01D, "Minimum exchange amount.");
        private final ConfigProperty<Double> exchangeMaxAmount = this.addProperty(ConfigTypes.DOUBLE,
                        "Limits.Exchange.Max_Amount", -1D, "Maximum exchange amount (-1 disables).");
        private final ConfigProperty<Double> exchangeDailyLimit = this.addProperty(ConfigTypes.DOUBLE,
                        "Limits.Exchange.Daily_Amount", -1D, "Max total exchange amount per day (-1 disables).");

        private final ConfigProperty<Double> withdrawMinAmount = this.addProperty(ConfigTypes.DOUBLE,
                        "Limits.Withdraw.Min_Amount", 0.01D, "Minimum bank/item withdraw amount.");
        private final ConfigProperty<Double> withdrawMaxAmount = this.addProperty(ConfigTypes.DOUBLE,
                        "Limits.Withdraw.Max_Amount", -1D, "Maximum bank/item withdraw amount (-1 disables).");

        private final ConfigProperty<Double> confirmThresholdAmount = this.addProperty(ConfigTypes.DOUBLE,
                        "Confirmations.Large_Amount_Threshold", 10000D,
                        "Operations with gross amount >= this value require confirmation (0 disables).");
        private final ConfigProperty<Integer> confirmTimeoutSeconds = this.addProperty(ConfigTypes.INT,
                        "Confirmations.Timeout_Seconds", 30,
                        "How long a pending confirmation stays valid.");
        private final ConfigProperty<Boolean> confirmUseDialog = this.addProperty(ConfigTypes.BOOLEAN,
                        "Confirmations.Use_Dialog", true,
                        "Use dialogs for confirmations by default. Bedrock players always use the confirmation menu.");

        private final ConfigProperty<Boolean> loggingEnabled = this.addProperty(ConfigTypes.BOOLEAN, "Logging.Enabled",
                        true,
                        "Write committed transactions to transactions.log.");
        private final ConfigProperty<String> logFileName = this.addProperty(ConfigTypes.STRING, "Logging.File",
                        "transactions.log",
                        "Transaction log file name (stored in module folder).");

        private final ConfigProperty<Boolean> multiServerEnabled = this.addProperty(ConfigTypes.BOOLEAN,
                        "MultiServer.Enabled", false,
                        "Enable multi-server synchronization features.");
        private final ConfigProperty<String> serverId = this.addProperty(ConfigTypes.STRING, "MultiServer.Server_Id",
                        "local",
                        "Unique id of this server instance for logs/sync.");

        private final ConfigProperty<Integer> maxBanksPerPlayer = this.addProperty(ConfigTypes.INT,
                        "Banks.Max_Per_Player", 1,
                        "Maximum number of banks a player can own.");
        private final ConfigProperty<Integer> bankDefaultMemberLimit = this.addProperty(ConfigTypes.INT,
                        "Banks.Default_Member_Limit", -1,
                        "Default member limit for new banks (-1 disables).");
        private final ConfigProperty<Integer> bankInviteExpirySeconds = this.addProperty(ConfigTypes.INT,
                        "Banks.Invite_Expiry_Seconds", 900,
                        "How long bank invites stay valid (seconds).");
        private final ConfigProperty<Integer> bankAuditCap = this.addProperty(ConfigTypes.INT, "Banks.Audit_Cap", 200,
                        "Max audit entries stored per bank.");
        private final ConfigProperty<Double> bankInterestPercent = this.addProperty(ConfigTypes.DOUBLE,
                        "Banks.Interest.Percent", 0D,
                        "Periodic interest percent for bank balances (0 disables).");
        private final ConfigProperty<Integer> bankInterestInterval = this.addProperty(ConfigTypes.INT,
                        "Banks.Interest.Interval_Seconds", 3600,
                        "Interest payout interval in seconds.");
        private final ConfigProperty<Double> bankInterestCap = this.addProperty(ConfigTypes.DOUBLE,
                        "Banks.Interest.Cap_Per_Payout", -1D,
                        "Maximum interest amount per payout per bank/currency (-1 disables).");
        private final ConfigProperty<Double> bankUpkeepPercent = this.addProperty(ConfigTypes.DOUBLE,
                        "Banks.Upkeep.Percent", 0D,
                        "Periodic upkeep/tax percent taken from bank balances (0 disables).");
        private final ConfigProperty<Double> bankUpkeepCap = this.addProperty(ConfigTypes.DOUBLE,
                        "Banks.Upkeep.Cap_Per_Charge", -1D,
                        "Maximum upkeep amount per charge per bank/currency (-1 disables).");
        private final ConfigProperty<Integer> bankUpkeepInterval = this.addProperty(ConfigTypes.INT,
                        "Banks.Upkeep.Interval_Seconds", 86400,
                        "Upkeep interval in seconds.");

        // Sinks/rewards/treasury
        private final ConfigProperty<Boolean> treasuryEnabled = this.addProperty(ConfigTypes.BOOLEAN,
                        "Treasury.Enabled", false,
                        "Collect eligible fees/taxes into a server treasury bank.");
        private final ConfigProperty<String> treasuryBankId = this.addProperty(ConfigTypes.STRING, "Treasury.Bank_Id",
                        "server-treasury",
                        "Bank id used as treasury when enabled.");
        private final ConfigProperty<String> treasuryBankName = this.addProperty(ConfigTypes.STRING,
                        "Treasury.Bank_Name", "Server Treasury",
                        "Display name for treasury bank when auto-created.");

        private final ConfigProperty<Boolean> salaryEnabled = this.addProperty(ConfigTypes.BOOLEAN,
                        "Rewards.Salary.Enabled", false,
                        "Enable periodic salary payouts.");
        private final ConfigProperty<Integer> salaryInterval = this.addProperty(ConfigTypes.INT,
                        "Rewards.Salary.Interval_Seconds", 3600,
                        "Salary payout interval in seconds.");
        private final ConfigProperty<String> salaryCurrency = this.addProperty(ConfigTypes.STRING,
                        "Rewards.Salary.Currency", "coins",
                        "Default currency id used for salary payouts.");
        private final ConfigProperty<Boolean> salaryOnlyOnline = this.addProperty(ConfigTypes.BOOLEAN,
                        "Rewards.Salary.Only_Online", true,
                        "Pay salary only to online players.");
        private final ConfigProperty<Boolean> salarySkipAfk = this.addProperty(ConfigTypes.BOOLEAN,
                        "Rewards.Salary.Skip_AFK", true,
                        "Skip AFK players when paying salary.");
        private final ConfigProperty<String> salaryMode = this.addProperty(ConfigTypes.STRING,
                        "Rewards.Salary.Mode", SalaryMode.HIGHEST_ONLY.name(),
                        "How the individual salary override combines with bank payroll: HIGHEST_ONLY or STACK. Each bank with a configured salary always pays its members from its own balance.");
        private final ConfigProperty<Boolean> salaryOfflineAccrualEnabled = this.addProperty(ConfigTypes.BOOLEAN,
                        "Rewards.Salary.Offline_Accrual.Enabled", false,
                        "Accrue missed salary intervals while players are offline/server was down.");
        private final ConfigProperty<Integer> salaryOfflineAccrualMaxIntervals = this.addProperty(ConfigTypes.INT,
                        "Rewards.Salary.Offline_Accrual.Max_Intervals", 24,
                        "Maximum number of missed salary intervals to accrue per player.");
        private final ConfigProperty<Boolean> salaryOfflineAccrualPayOnJoin = this.addProperty(ConfigTypes.BOOLEAN,
                        "Rewards.Salary.Offline_Accrual.Pay_On_Join", true,
                        "Pay accrued offline salary when the player joins.");
        private final ConfigProperty<Double> salaryRoleOwner = this.addProperty(ConfigTypes.DOUBLE,
                        "Rewards.Salary.Roles.OWNER", 0D,
                        "Salary amount for bank members with OWNER role.");
        private final ConfigProperty<Double> salaryRoleManager = this.addProperty(ConfigTypes.DOUBLE,
                        "Rewards.Salary.Roles.MANAGER", 0D,
                        "Salary amount for bank members with MANAGER role.");
        private final ConfigProperty<Double> salaryRoleMember = this.addProperty(ConfigTypes.DOUBLE,
                        "Rewards.Salary.Roles.MEMBER", 0D,
                        "Salary amount for bank members with MEMBER role.");

        private final ConfigProperty<Boolean> dailyRewardEnabled = this.addProperty(ConfigTypes.BOOLEAN,
                        "Rewards.Daily.Enabled", false,
                        "Enable daily login reward.");
        private final ConfigProperty<String> dailyRewardCurrency = this.addProperty(ConfigTypes.STRING,
                        "Rewards.Daily.Currency", "coins",
                        "Currency id used for daily reward.");
        private final ConfigProperty<Double> dailyRewardAmount = this.addProperty(ConfigTypes.DOUBLE,
                        "Rewards.Daily.Amount", 100D,
                        "Daily reward amount.");

        // Alerts/reporting basics
        private final ConfigProperty<Double> alertLargeAmount = this.addProperty(ConfigTypes.DOUBLE,
                        "Alerts.Large_Amount", 100000D,
                        "Log/flag transactions with gross amount >= this value (0 disables).");
        private final ConfigProperty<Integer> alertRapidCount = this.addProperty(ConfigTypes.INT,
                        "Alerts.Rapid_Transfer.Count", 10,
                        "Flag when actor performs >= this many transfers within window (0 disables).");
        private final ConfigProperty<Integer> alertRapidWindowSeconds = this.addProperty(ConfigTypes.INT,
                        "Alerts.Rapid_Transfer.Window_Seconds", 60,
                        "Window for rapid transfer alerts.");

        private final ConfigProperty<Set<String>> baltopExcluded = this.addProperty(ConfigTypes.STRING_SET_LOWER_CASE,
                        "Baltop.Excluded_Names",
                        Set.of(), "Player names excluded from baltop (case-insensitive).");

        public int dataSaveInterval() {
                return this.dataSaveInterval.get();
        }

        public String dbType() {
                return this.dbType.get();
        }

        public String dbSqliteFile() {
                return this.dbSqliteFile.get();
        }

        public String dbHost() {
                return this.dbHost.get();
        }

        public int dbPort() {
                return this.dbPort.get();
        }

        public String dbDatabase() {
                return this.dbDatabase.get();
        }

        public String dbUsername() {
                return this.dbUsername.get();
        }

        public String dbPassword() {
                return this.dbPassword.get();
        }

        public boolean dbSsl() {
                return this.dbSsl.get();
        }

        public int dbPoolSize() {
                return this.dbPoolSize.get();
        }

        public String pgHost() {
                return this.pgHost.get();
        }

        public int pgPort() {
                return this.pgPort.get();
        }

        public String pgDatabase() {
                return this.pgDatabase.get();
        }

        public String pgUsername() {
                return this.pgUsername.get();
        }

        public String pgPassword() {
                return this.pgPassword.get();
        }

        public boolean pgSsl() {
                return this.pgSsl.get();
        }

        public int pgPoolSize() {
                return this.pgPoolSize.get();
        }

        public int cacheAccountMaxSize() {
                return this.cacheAccountMaxSize.get();
        }

        public int cacheAccountTtlMinutes() {
                return this.cacheAccountTtlMinutes.get();
        }

        public int baltopRefreshInterval() {
                return this.baltopRefreshInterval.get();
        }

        public int baltopSize() {
                return this.baltopSize.get();
        }

        public int historyPageSize() {
                return this.historyPageSize.get();
        }

        public boolean isOfflinePayments() {
                return this.offlinePayments.get();
        }

        public boolean isAllowSelfPay() {
                return this.allowSelfPay.get();
        }

        public boolean isTrustedModeEnabled() {
                return this.trustedModeEnabled.get();
        }

        public BigDecimal paymentTaxPercent() {
                return BigDecimal.valueOf(this.paymentTaxPercent.get());
        }

        public BigDecimal paymentFeeFixed() {
                return BigDecimal.valueOf(this.paymentFeeFixed.get());
        }

        public BigDecimal paymentFeePercent() {
                return BigDecimal.valueOf(this.paymentFeePercent.get());
        }

        public BigDecimal exchangeFeePercent() {
                return BigDecimal.valueOf(this.exchangeFeePercent.get());
        }

        public String exchangeSpreadDestination() {
                return this.exchangeSpreadDestination.get();
        }

        public boolean isExchangeSpreadToTreasury() {
                return "TREASURY".equalsIgnoreCase(exchangeSpreadDestination());
        }

        public BigDecimal depositFeePercent() {
                return BigDecimal.valueOf(this.depositFeePercent.get());
        }

        public BigDecimal withdrawBankFeePercent() {
                return BigDecimal.valueOf(this.withdrawBankFeePercent.get());
        }

        public BigDecimal withdrawItemFeePercent() {
                return BigDecimal.valueOf(this.withdrawItemFeePercent.get());
        }

        public BigDecimal payMinAmount() {
                return BigDecimal.valueOf(this.payMinAmount.get());
        }

        public BigDecimal payMaxAmount() {
                return BigDecimal.valueOf(this.payMaxAmount.get());
        }

        public BigDecimal payDailyLimit() {
                return BigDecimal.valueOf(this.payDailyLimit.get());
        }

        public int payDailyCount() {
                return this.payDailyCount.get();
        }

        public BigDecimal exchangeMinAmount() {
                return BigDecimal.valueOf(this.exchangeMinAmount.get());
        }

        public BigDecimal exchangeMaxAmount() {
                return BigDecimal.valueOf(this.exchangeMaxAmount.get());
        }

        public BigDecimal exchangeDailyLimit() {
                return BigDecimal.valueOf(this.exchangeDailyLimit.get());
        }

        public BigDecimal withdrawMinAmount() {
                return BigDecimal.valueOf(this.withdrawMinAmount.get());
        }

        public BigDecimal withdrawMaxAmount() {
                return BigDecimal.valueOf(this.withdrawMaxAmount.get());
        }

        public BigDecimal confirmThresholdAmount() {
                return BigDecimal.valueOf(this.confirmThresholdAmount.get());
        }

        public int confirmTimeoutSeconds() {
                return this.confirmTimeoutSeconds.get();
        }

        public boolean isConfirmUseDialog() {
                return this.confirmUseDialog.get();
        }

        public boolean isLoggingEnabled() {
                return this.loggingEnabled.get();
        }

        public String logFileName() {
                return this.logFileName.get();
        }

        public boolean isMultiServerEnabled() {
                return this.multiServerEnabled.get();
        }

        public String serverId() {
                return this.serverId.get();
        }

        public int maxBanksPerPlayer() {
                return this.maxBanksPerPlayer.get();
        }

        public int bankDefaultMemberLimit() {
                return this.bankDefaultMemberLimit.get();
        }

        public int bankInviteExpirySeconds() {
                return Math.max(30, this.bankInviteExpirySeconds.get());
        }

        public int bankAuditCap() {
                return Math.max(20, this.bankAuditCap.get());
        }

        public BigDecimal bankInterestPercent() {
                return BigDecimal.valueOf(this.bankInterestPercent.get());
        }

        public int bankInterestInterval() {
                return this.bankInterestInterval.get();
        }

        public BigDecimal bankInterestCap() {
                return BigDecimal.valueOf(this.bankInterestCap.get());
        }

        public BigDecimal bankUpkeepPercent() {
                return BigDecimal.valueOf(this.bankUpkeepPercent.get());
        }

        public BigDecimal bankUpkeepCap() {
                return BigDecimal.valueOf(this.bankUpkeepCap.get());
        }

        public int bankUpkeepInterval() {
                return this.bankUpkeepInterval.get();
        }

        public boolean isTreasuryEnabled() {
                return this.treasuryEnabled.get();
        }

        public String treasuryBankId() {
                return this.treasuryBankId.get();
        }

        public String treasuryBankName() {
                return this.treasuryBankName.get();
        }

        public boolean isSalaryEnabled() {
                return this.salaryEnabled.get();
        }

        public int salaryInterval() {
                return this.salaryInterval.get();
        }

        public String salaryCurrency() {
                return this.salaryCurrency.get();
        }

        public boolean isSalaryOnlyOnline() {
                return this.salaryOnlyOnline.get();
        }

        public boolean isSalarySkipAfk() {
                return this.salarySkipAfk.get();
        }

        public SalaryMode salaryMode() {
                return SalaryMode.from(this.salaryMode.get());
        }

        public boolean isSalaryOfflineAccrualEnabled() {
                return this.salaryOfflineAccrualEnabled.get();
        }

        public int salaryOfflineAccrualMaxIntervals() {
                return Math.max(1, this.salaryOfflineAccrualMaxIntervals.get());
        }

        public boolean isSalaryOfflineAccrualPayOnJoin() {
                return this.salaryOfflineAccrualPayOnJoin.get();
        }

        public BigDecimal salaryRoleAmount(final BankPerm.Role role) {
                if (role == null) {
                        return BigDecimal.ZERO;
                }
                final double value = switch (role) {
                        case OWNER -> this.salaryRoleOwner.get();
                        case MANAGER -> this.salaryRoleManager.get();
                        case MEMBER -> this.salaryRoleMember.get();
                };
                return BigDecimal.valueOf(value);
        }

        public void setSalaryRoleAmount(final BankPerm.Role role, final BigDecimal amount) {
                if (role == null) {
                        return;
                }
                final double value = amount == null ? 0D : Math.max(0D, amount.doubleValue());
                switch (role) {
                        case OWNER -> this.salaryRoleOwner.set(value);
                        case MANAGER -> this.salaryRoleManager.set(value);
                        case MEMBER -> this.salaryRoleMember.set(value);
                }
        }

        public Map<BankPerm.Role, BigDecimal> salaryRoleAmounts() {
                final Map<BankPerm.Role, BigDecimal> map = new EnumMap<>(BankPerm.Role.class);
                for (final BankPerm.Role role : BankPerm.Role.values()) {
                        final BigDecimal amount = this.salaryRoleAmount(role);
                        map.put(role, amount.signum() < 0 ? BigDecimal.ZERO : amount);
                }
                return map;
        }

        public boolean isDailyRewardEnabled() {
                return this.dailyRewardEnabled.get();
        }

        public String dailyRewardCurrency() {
                return this.dailyRewardCurrency.get();
        }

        public BigDecimal dailyRewardAmount() {
                return BigDecimal.valueOf(this.dailyRewardAmount.get());
        }

        public BigDecimal alertLargeAmount() {
                return BigDecimal.valueOf(this.alertLargeAmount.get());
        }

        public int alertRapidCount() {
                return this.alertRapidCount.get();
        }

        public int alertRapidWindowSeconds() {
                return this.alertRapidWindowSeconds.get();
        }

        public Set<String> baltopExcluded() {
                return this.baltopExcluded.get();
        }

        public void validate(final java.util.function.Consumer<String> warn) {
                clampWarn("Fees.Payments.Tax_Percent", paymentTaxPercent, 0D, 100D, warn);
                clampWarn("Fees.Payments.Fee_Percent", paymentFeePercent, 0D, 100D, warn);
                clampWarn("Fees.Exchange.Fee_Percent", exchangeFeePercent, 0D, 100D, warn);
                clampWarn("Fees.Deposit.Fee_Percent", depositFeePercent, 0D, 100D, warn);
                clampWarn("Fees.WithdrawBank.Fee_Percent", withdrawBankFeePercent, 0D, 100D, warn);
                clampWarn("Fees.WithdrawItem.Fee_Percent", withdrawItemFeePercent, 0D, 100D, warn);
                if (paymentFeeFixed.get() < 0D) {
                        warn.accept("Fees.Payments.Fee_Fixed was negative; reset to 0.");
                        paymentFeeFixed.set(0D);
                }
                if (confirmThresholdAmount.get() < 0D) {
                        warn.accept("Confirmations.Large_Amount_Threshold was negative; reset to 0.");
                        confirmThresholdAmount.set(0D);
                }
                if (payMinAmount.get() < 0D) {
                        warn.accept("Limits.Pay.Min_Amount was negative; reset to 0.");
                        payMinAmount.set(0D);
                }
                if (payMaxAmount.get() >= 0D && payMaxAmount.get() < payMinAmount.get()) {
                        warn.accept("Limits.Pay.Max_Amount < Min_Amount; max disabled.");
                        payMaxAmount.set(-1D);
                }
                if (exchangeMinAmount.get() < 0D) {
                        exchangeMinAmount.set(0D);
                }
                if (exchangeMaxAmount.get() >= 0D && exchangeMaxAmount.get() < exchangeMinAmount.get()) {
                        exchangeMaxAmount.set(-1D);
                }
                if (withdrawMinAmount.get() < 0D) {
                        withdrawMinAmount.set(0D);
                }
                if (withdrawMaxAmount.get() >= 0D && withdrawMaxAmount.get() < withdrawMinAmount.get()) {
                        withdrawMaxAmount.set(-1D);
                }
                if (maxBanksPerPlayer.get() < 0) {
                        maxBanksPerPlayer.set(0);
                }
                if (bankAuditCap.get() < 20) {
                        bankAuditCap.set(20);
                }
                if (bankInviteExpirySeconds.get() < 30) {
                        bankInviteExpirySeconds.set(30);
                }
                final String dest = exchangeSpreadDestination();
                if (!"DESTROY".equalsIgnoreCase(dest) && !"TREASURY".equalsIgnoreCase(dest)) {
                        warn.accept("Fees.Exchange.Spread_Destination must be DESTROY or TREASURY; reset to DESTROY.");
                        exchangeSpreadDestination.set("DESTROY");
                }
                this.validateSalary(warn);
        }

        public void validateSalary(final java.util.function.Consumer<String> warn) {
                if (this.salaryInterval.get() < 10) {
                        warn.accept("Rewards.Salary.Interval_Seconds was too low; clamped to 10.");
                        this.salaryInterval.set(10);
                }
                final SalaryMode mode = SalaryMode.from(this.salaryMode.get());
                if (!mode.name().equalsIgnoreCase(this.salaryMode.get())) {
                        this.salaryMode.set(mode.name());
                }
                for (final BankPerm.Role role : BankPerm.Role.values()) {
                        final BigDecimal value = this.salaryRoleAmount(role);
                        if (value == null || value.signum() < 0) {
                                warn.accept("Rewards.Salary.Roles." + role.name() + " was invalid; clamped to 0.");
                                this.setSalaryRoleAmount(role, BigDecimal.ZERO);
                        }
                }
        }

        private static void clampWarn(final String name, final ConfigProperty<Double> prop, final double min,
                        final double max, final java.util.function.Consumer<String> warn) {
                final Double v = prop.get();
                if (v == null || v < min || v > max) {
                        final double nv = v == null ? min : Math.max(min, Math.min(max, v));
                        warn.accept(name + " was out of range; clamped to " + nv + ".");
                        prop.set(nv);
                }
        }

        public enum SalaryMode {
                HIGHEST_ONLY,
                STACK;

                public static SalaryMode from(final String raw) {
                        if (raw == null) {
                                return HIGHEST_ONLY;
                        }
                        try {
                                return SalaryMode.valueOf(raw.trim().toUpperCase(Locale.ROOT));
                        } catch (final IllegalArgumentException ignored) {
                                return HIGHEST_ONLY;
                        }
                }
        }
}
