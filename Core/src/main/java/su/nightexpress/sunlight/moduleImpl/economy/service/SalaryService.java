package su.nightexpress.sunlight.moduleImpl.economy.service;

import java.math.BigDecimal;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.sunlight.module.Module;
import su.nightexpress.sunlight.moduleImpl.afk.AfkModule;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomySettings;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomySettings.SalaryMode;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankMember;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.event.AbstractEconomyTransactionEvent;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomySalaryEvent;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;
import su.nightexpress.sunlight.utils.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class SalaryService {

    private final EconomyModule module;
    private final EconomySettings settings;
    private final EconomyService service;

    private volatile long lastScheduledRun;
    private long intervalMs;
    private Currency defaultCurrency;
    private SalaryMode mode;

    public SalaryService(final EconomyModule module) {
        this.module = module;
        this.settings = module.settings();
        this.service = module.service();
        this.reload();
    }

    public void reload() {
        this.intervalMs = Math.max(10, this.settings.salaryInterval()) * 1000L;
        this.defaultCurrency = this.service.resolveCurrency(this.settings.salaryCurrency());
        if (this.settings.isSalaryEnabled() && this.defaultCurrency == null) {
            this.module.warn("Invalid salary currency '" + this.settings.salaryCurrency() + "'. Salary payouts will be skipped until a valid currency is configured.");
        }
        this.mode = this.settings.salaryMode();
    }

    public SalaryMode salaryMode() {
        return mode;
    }

    public long lastScheduledRun() {
        return this.lastScheduledRun;
    }

    private int accrualIntervals(final PlayerAccount account, final long now, final boolean forced) {
        if (!this.settings.isSalaryOfflineAccrualEnabled()) {
            return 1;
        }
        final long last = account.lastSalaryPaidAt();
        if (last <= 0L) {
            account.setLastSalaryPaidAt(now);
            this.service.persistAccount(account);
            return 0;
        }
        final long elapsed = now - last;
        if (elapsed < this.intervalMs) {
            return forced ? 1 : 0;
        }
        final int max = Math.max(1, this.settings.salaryOfflineAccrualMaxIntervals());
        final int intervals = (int) Math.min(max, elapsed / this.intervalMs);
        return Math.max(forced ? 1 : 0, intervals);
    }

    public void processScheduled() {
        if (!this.settings.isSalaryEnabled()) {
            return;
        }
        final long now = System.currentTimeMillis();
        if (this.lastScheduledRun > 0L && now - this.lastScheduledRun < intervalMs - 1000L) {
            return;
        }
        this.lastScheduledRun = now;
        this.runAll(null, false);
    }

    public SalaryRunResult runAll(final CommandSender feedback, final boolean forced) {
        final List<PlayerAccount> targets = this.collectTargets();
        int paid = 0;
        int skipped = 0;
        int failed = 0;
        BigDecimal total = BigDecimal.ZERO;
        final long now = System.currentTimeMillis();

        for (final PlayerAccount account : targets) {
            final int intervals = this.accrualIntervals(account, now, forced);
            if (intervals <= 0) {
                skipped++;
                continue;
            }
            final SalaryPayout payout = this.resolvePayout(account, forced, intervals);
            if (!payout.payable()) {
                // Don't advance lastSalaryPaidAt when there's nothing configured; just baseline it.
                if (this.settings.isSalaryOfflineAccrualEnabled() && account.lastSalaryPaidAt() <= 0L) {
                    account.setLastSalaryPaidAt(now);
                    this.service.persistAccount(account);
                }
                skipped++;
                continue;
            }

            final SalaryPaymentResult result = this.payResolved(account, payout, forced, intervals, now);
            if (result.success()) {
                paid++;
                total = total.add(result.amount() == null ? BigDecimal.ZERO : result.amount());
                this.notifyPlayer(account.id(), result);
            } else {
                failed++;
            }
        }

        final SalaryRunResult summary = new SalaryRunResult(paid, skipped, failed, total, defaultCurrency);
        if (feedback != null) {
            this.sendSummary(feedback, summary);
        }
        return summary;
    }

    private List<PlayerAccount> collectTargets() {
        final List<PlayerAccount> targets = new ArrayList<>();
        PlayerAccount acc = null;
        for (final Player player : Bukkit.getOnlinePlayers()) {
            if (player.hasPermission(EconomyPerms.BYPASS_SALARY)) {
                continue;
            }
            if (this.settings.isSalarySkipAfk() && this.isAfk(player)) {
                continue;
            }
            acc = this.service.getAccount(player.getUniqueId());
            if (acc == null || acc.isFrozen()) {
                continue;
            }
            targets.add(acc);
        }
        if (this.settings.isSalaryOnlyOnline()) {
            return targets;
        }

        for (final PlayerAccount account : this.module.dataManager().getAccounts().values()) {
            if (account == null || account.isFrozen()) {
                continue;
            }
            if (!targets.contains(account)) {
                targets.add(account);
            }
        }
        return targets;
    }

    private SalaryPayout resolvePayout(final PlayerAccount account, final boolean ignoreOnlineChecks) {
        return this.resolvePayout(account, ignoreOnlineChecks, 1);
    }

    private SalaryPayout resolvePayout(final PlayerAccount account, final boolean ignoreOnlineChecks, final int intervals) {
        final List<String> skippedSources = new ArrayList<>();
        final List<SalarySource> bankSources = this.resolveBankSources(account, skippedSources, intervals);
        final List<SalarySource> applied = new ArrayList<>(bankSources);

        // Bank salaries always pay from every configured bank. The mode only
        // decides how the individual override combines with that payroll:
        // STACK pays both, HIGHEST_ONLY pays the larger of payroll vs override
        // (when they share a currency; incomparable currencies pay both).
        SalarySource individualSource = this.resolveIndividualSource(account);
        if (individualSource != null && intervals > 1 && individualSource.amount() != null) {
            individualSource = new SalarySource(individualSource.label() + " x" + intervals,
                    individualSource.amount().multiply(BigDecimal.valueOf(intervals)),
                    individualSource.currency(), individualSource.bank());
        }
        if (individualSource != null && individualSource.amount() != null && individualSource.amount().signum() > 0) {
            final BigDecimal payrollTotal = this.payrollTotal(individualSource, bankSources);
            if (mode == EconomySettings.SalaryMode.HIGHEST_ONLY && payrollTotal != null && payrollTotal.signum() >= 0) {
                if (individualSource.amount().compareTo(payrollTotal) > 0) {
                    applied.clear();
                    applied.add(individualSource);
                }
                // else Payroll wins, override is dropped.
            } else {
                applied.add(individualSource);
            }
        }

        if (applied.isEmpty()) {
            if (!skippedSources.isEmpty()) {
                return SalaryPayout.skipped(String.join(", ", skippedSources));
            }
            return SalaryPayout.skipped("No salary configured.");
        }

        final Currency currency = applied.get(0).currency();
        BigDecimal amount = BigDecimal.ZERO;
        for (final SalarySource source : applied) {
            if (source.currency() != null && currency != null
                    && source.currency().id().equalsIgnoreCase(currency.id())) {
                amount = amount.add(source.amount() == null ? BigDecimal.ZERO : source.amount());
            }
        }
        if (currency == null || amount .signum() <= 0) {
            return SalaryPayout.skipped("Salary amount is zero.");
        }

        return SalaryPayout.payable(account, currency, currency.normalize(amount), applied, skippedSources);
    }

    private BigDecimal payrollTotal(final SalarySource individualSource, final List<SalarySource> bankSources) {
        if (bankSources.isEmpty() || individualSource.currency() == null) {
            return BigDecimal.valueOf(-1);
        }
        BigDecimal total = BigDecimal.ZERO;
        for (final SalarySource source : bankSources) {
            if (source.currency() == null
                    || !source.currency().id().equalsIgnoreCase(individualSource.currency().id())) {
                return BigDecimal.valueOf(-1);
            }
            total = total.add(source.amount() == null ? BigDecimal.ZERO : source.amount());
        }
        return total;
    }

    private List<SalarySource> resolveBankSources(final PlayerAccount account, final List<String> skippedSources, final int intervals) {
        final List<SalarySource> sources = new ArrayList<>();
        for (final BankAccount bank : this.module.bankService().banksOf(account.id())) {
            final BankMember member = bank.getMember(account.id());
            if (member == null) {
                continue;
            }
            final BankPerm.Role role = member.role() == null ? BankPerm.Role.MEMBER : member.role();
            final BigDecimal configured = this.module.bankService().effectiveSalaryAmount(bank, role);
            if (configured .signum() <= 0) {
                continue;
            }
            if (defaultCurrency == null || !defaultCurrency.isUsable()) {
                skippedSources.add(bank.name() + ": invalid salary currency");
                continue;
            }
            final BigDecimal amount = defaultCurrency.normalize(configured.multiply(BigDecimal.valueOf(Math.max(1, intervals))));
            if (amount.signum() <= 0) {
                continue;
            }
            final String label = bank.name() + " (" + role.displayName() + ")" + (intervals > 1 ? " x" + intervals : "");
            if (bank.isFrozen()) {
                skippedSources.add(label + ": bank frozen");
                continue;
            }
            if (bank.getBalance(defaultCurrency).compareTo(amount) < 0) {
                skippedSources.add(label + ": insufficient funds");
                continue;
            }
            sources.add(new SalarySource(label, amount, defaultCurrency, bank));
        }
        return sources;
    }

    private SalarySource resolveIndividualSource(final PlayerAccount account) {
        if (!account.hasSalaryOverride()) {
            return null;
        }
        final BigDecimal amount = account.salaryOverrideAmount();
        if (amount == null || amount.signum() <= 0) {
            return null;
        }
        final Currency currency = account.salaryOverrideCurrency();
        return new SalarySource("Individual override", amount, currency == null ? defaultCurrency : currency, null);
    }

    private SalaryPaymentResult payResolved(final PlayerAccount account, final SalaryPayout payout,
            final boolean forced, final int intervals, final long now) {
        final List<SalarySource> paidSources = new ArrayList<>();
        final List<String> failedSources = new ArrayList<>();
        BigDecimal paidInPrimary = BigDecimal.ZERO;
        for (final SalarySource source : payout.sources()) {
            final boolean paid = source.bank() != null
                    ? this.module.bankService().paySalaryFromBank(source.bank(), account,
                            source.currency(), source.amount(), source.label())
                    : this.payServerSource(account, source);
            if (paid) {
                paidSources.add(source);
                if (source.currency().id().equalsIgnoreCase(payout.currency().id())) {
                    paidInPrimary = paidInPrimary.add(source.amount() == null ? BigDecimal.ZERO : source.amount());
                }
            } else {
                failedSources.add(source.label());
            }
        }

        if (paidSources.isEmpty()) {
            return SalaryPaymentResult.failed(failedSources.isEmpty()
                    ? "No amount paid."
                    : "Salary failed for: " + String.join(", ", failedSources));
        }

        // Advance accrual baseline only on successful payout.
        if (this.settings.isSalaryOfflineAccrualEnabled()) {
            final long last = account.lastSalaryPaidAt();
            if (last <= 0L) {
                account.setLastSalaryPaidAt(now);
            } else {
                account.setLastSalaryPaidAt(last + (long) Math.max(1, intervals) * this.intervalMs);
            }
            this.service.persistAccount(account);
        }

        return SalaryPaymentResult.success(account, payout.currency(), Utils.round2(paidInPrimary),
                formatSources(paidSources));
    }

    private boolean payServerSource(final PlayerAccount account, final SalarySource source) {
        if (!AbstractEconomyTransactionEvent.callPre(new EconomySalaryEvent(
                EconomyService.TREASURY_BANK_ID, "SERVER", account.id(), account.name(),
                source.currency(), source.amount(), "Salary: " + source.label()))) {
            return false;
        }
        if (!account.deposit(source.currency(), source.amount()).success) {
            return false;
        }
        this.service.persistAccount(account);
        this.module.transactionLogger().recordSuccess(
                TransactionType.SALARY,
                EconomyService.TREASURY_BANK_ID, "SERVER",
                account.id(), account.name(),
                source.currency(), source.amount(), BigDecimal.ZERO, BigDecimal.ZERO, source.amount(),
                "Salary: " + source.label());
        return true;
    }

    private void notifyPlayer(final UUID targetId, final SalaryPaymentResult result) {
        final Player player = Bukkit.getPlayer(targetId);
        if (player == null) {
            return;
        }
        this.module.sendPrefixed(EconomyLang.SALARY_RECEIVED, player, b -> b
                .with("%amount%", () -> result.currency().format(result.amount()))
                .with("%currency%", result.currency()::name)
                .with("%currency_name%", result.currency()::name)
                .with("%source%", result::source));
    }

    private void sendSummary(final CommandSender sender, final SalaryRunResult result) {
        final Currency currency = result.currency();
        this.module.sendPrefixed(EconomyLang.SALARY_RUN_RESULT, sender, b -> b
                .with("%paid%", () -> String.valueOf(result.paid()))
                .with("%skipped%", () -> String.valueOf(result.skipped()))
                .with("%failed%", () -> String.valueOf(result.failed()))
                .with("%amount%", () -> currency == null ? "0" : currency.format(result.totalAmount()))
                .with("%currency%", () -> currency == null ? this.settings.salaryCurrency() : currency.name())
                .with("%currency_name%", () -> currency == null ? this.settings.salaryCurrency() : currency.name()));
    }

    public SalaryPaymentResult payPlayer(final UUID targetId, final boolean forced) {
        if (targetId == null) {
            return SalaryPaymentResult.failed("Player not found.");
        }
        final PlayerAccount account = this.service.getAccount(targetId);
        if (account == null) {
            return SalaryPaymentResult.failed("Player has no Account.");
        }
        final long now = System.currentTimeMillis();
        final int intervals = this.accrualIntervals(account, now, forced);
        if (intervals <= 0) {
            return SalaryPaymentResult.failed("No accrued salary intervals.");
        }
        final SalaryPayout payout = this.resolvePayout(account, forced, intervals);
        if (!payout.payable()) {
            return SalaryPaymentResult.failed(payout.skipReason());
        }
        final SalaryPaymentResult result = this.payResolved(account, payout, forced, intervals, now);
        if (result.success()) {
            this.notifyPlayer(targetId, result);
        }
        return result;
    }

    public void payAccruedOnJoin(final Player player) {
        if (player == null || !this.settings.isSalaryEnabled() || !this.settings.isSalaryOfflineAccrualEnabled() || !this.settings.isSalaryOfflineAccrualPayOnJoin()) {
            return;
        }
        if (player.hasPermission(EconomyPerms.BYPASS_SALARY)) {
            return;
        }
        final PlayerAccount account = this.service.getAccount(player.getUniqueId());
        if (account == null || account.isFrozen()) {
            return;
        }
        final long now = System.currentTimeMillis();
        final int intervals = this.accrualIntervals(account, now, false);
        if (intervals <= 0) {
            return;
        }
        final SalaryPayout payout = this.resolvePayout(account, false, intervals);
        if (!payout.payable()) {
            return;
        }
        final SalaryPaymentResult result = this.payResolved(account, payout, false, intervals, now);
        if (result.success()) {
            this.notifyPlayer(account.id(), result);
        }
    }

    public SalaryPayout preview(final UUID targetId) {
        if (targetId == null) {
            return SalaryPayout.unavailable("Player not found.");
        }
        final PlayerAccount account = this.service.getAccount(targetId);
        if (account == null) {
            return SalaryPayout.skipped("Player has no Account.");
        }
        return this.resolvePayout(account, true);
    }

    private boolean isAfk(final Player player) {
        final Module afk = this.module.plugin().moduleManager().getById("afk");
        if (afk != null && afk instanceof final AfkModule afkModule) {
            return afkModule.isAfk(player);
        }
        return false;
    }

    public static String formatSources(final List<SalarySource> sources) {
        if (sources == null || sources.isEmpty()) {
            return "none";
        }
        final List<String> parts = new ArrayList<>();
        for (final SalarySource source : sources) {
            if (source.currency() == null) {
                parts.add(source.label());
            } else {
                parts.add(source.label() + ": " + source.currency().format(source.amount()));
            }
        }
        return String.join(", ", parts);
    }

    public record SalarySource(String label, BigDecimal amount, Currency currency, BankAccount bank) {

        public boolean isBankPaid() {
            return this.bank != null;
        }
    }

    public record SalaryPayout(boolean payable, String skipReason, PlayerAccount account, Currency currency,
            BigDecimal amount, List<SalarySource> sources, List<String> skippedSources) {

        public static SalaryPayout payable(final PlayerAccount account, final Currency currency, final BigDecimal amount,
                final List<SalarySource> sources,
                final List<String> skippedSources) {
            return new SalaryPayout(true, null, account, currency, amount,
                    sources == null ? List.of() : List.copyOf(sources),
                    skippedSources == null ? List.of() : List.copyOf(skippedSources));
        }

        public static SalaryPayout skipped(final String reason) {
            return new SalaryPayout(false, reason, null, null, BigDecimal.ZERO, List.of(), List.of());
        }

        public static SalaryPayout unavailable(final String reason) {
            return new SalaryPayout(false, reason, null, null, BigDecimal.ZERO, List.of(), List.of());
        }

        public String sourceSummary() {
            return formatSources(this.sources);
        }
    }

    public record SalaryPaymentResult(boolean success, String message, PlayerAccount account, Currency currency,
            BigDecimal amount,
            String source) {

        public static SalaryPaymentResult success(final PlayerAccount account, final Currency currency,
                final BigDecimal amount,
                final String source) {
            return new SalaryPaymentResult(true, null, account, currency, amount, source);
        }

        public static SalaryPaymentResult failed(final String message) {
            return new SalaryPaymentResult(false, message, null, null, BigDecimal.ZERO, "");
        }
    }

    public record SalaryRunResult(int paid, int skipped, int failed, BigDecimal totalAmount, Currency currency) {
    }
}
