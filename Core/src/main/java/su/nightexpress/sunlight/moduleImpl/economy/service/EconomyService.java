package su.nightexpress.sunlight.moduleImpl.economy.service;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomySettings;
import su.nightexpress.sunlight.moduleImpl.economy.data.EconomyDataManager;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyTransactionEvent;
import su.nightexpress.sunlight.moduleImpl.economy.impl.*;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankWithdrawalRequest.BankWithdrawalStatus;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationPending;
import su.nightexpress.sunlight.utils.Utils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class EconomyService {

    public static class OperationResult {
        public final boolean success;
        public final String messageKey;
        public final double gross;
        public final double fee;
        public final double tax;
        public final double net;
        public final String txId;
        public final ConfirmationPending confirmation;
        public final String requestId;

        private OperationResult(final boolean success, final String messageKey, final double gross, final double fee,
                final double tax, final double net,
                final String txId, final ConfirmationPending confirmation, final String requestId) {
            this.success = success;
            this.messageKey = messageKey;
            this.gross = gross;
            this.fee = fee;
            this.tax = tax;
            this.net = net;
            this.txId = txId;
            this.confirmation = confirmation;
            this.requestId = requestId;
        }

        public static OperationResult ok(final double gross, final double fee, final double tax, final double net,
                final String txId) {
            return new OperationResult(true, null, gross, fee, tax, net, txId, null, null);
        }

        public static OperationResult fail(final String key) {
            return new OperationResult(false, key, 0, 0, 0, 0, null, null, null);
        }

        public static OperationResult confirm(final ConfirmationPending p) {
            return new OperationResult(false, "CONFIRM", p.gross, p.fee, p.tax, p.net, null, p, null);
        }

        public static OperationResult pendingApproval(final String requestId, final double gross, final double fee,
                final double tax, final double net) {
            return new OperationResult(true, "APPROVAL_PENDING", gross, fee, tax, net, null, null, requestId);
        }
    }

    private final EconomyModule module;
    private final EconomySettings settings;
    private final EconomyDataManager dataManager;

    public record PayRequest(UUID from, UUID to, String currencyId, double amount, long createdAt, long expiresAt) {
        public boolean isExpired() {
            return expiresAt > 0 && System.currentTimeMillis() > expiresAt;
        }
    }

    private final ConfirmationService confirmations = new ConfirmationService();

    private final Map<String, List<Map.Entry<UUID, Double>>> baltopCache = new ConcurrentHashMap<>();
    private final Map<UUID, Deque<Long>> rapidByActor = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastDailyReward = new ConcurrentHashMap<>();
    private final Map<UUID, List<PayRequest>> payRequests = new ConcurrentHashMap<>();

    public EconomyService(final EconomyModule module) {
        this.module = module;
        this.settings = module.settings();
        this.dataManager = module.dataManager();

        dataManager.setHistoryRetention(module.settings().getHistoryRetention());
    }

    public Currency resolveCurrency(final String id) {
        final Currency c = id == null ? module.dataManager().getPrimaryCurrency()
                : module.dataManager().getCurrency(id);
        return c != null && c.isUsable() ? c : null;
    }

    public EconomyAccount getAccount(final UUID id) {
        final OfflinePlayer off = Bukkit.getOfflinePlayer(id);
        final String name = off.getName() != null ? off.getName() : "Unknown";
        final EconomyAccount acc = module.dataManager().getOrCreateAccount(id, name);
        if (off.getName() != null && !off.getName().equals(acc.ownerName())) {
            acc.setOwnerName(off.getName());
            acc.markDirty();
        }
        return acc;
    }

    public Optional<UUID> resolvePlayerId(final String name) {
        if (name == null)
            return Optional.empty();
        final Player online = Bukkit.getPlayerExact(name);
        if (online != null)
            return Optional.of(online.getUniqueId());
        for (final EconomyAccount acc : dataManager.getAccounts().values()) {
            if (acc.ownerName() != null && acc.ownerName().equalsIgnoreCase(name))
                return Optional.of(acc.ownerId());
        }
        final OfflinePlayer off = Bukkit.getOfflinePlayer(name);
        if (off != null && (off.hasPlayedBefore() || off.isOnline()))
            return Optional.of(off.getUniqueId());
        return Optional.empty();
    }

    public ConfirmationService getConfirmations() {
        return confirmations;
    }

    public PayRequest createPayRequest(final UUID from, final UUID to, final String currencyId, final double amount) {
        final PayRequest req = new PayRequest(from, to, currencyId, amount, System.currentTimeMillis(),
                System.currentTimeMillis() + 15 * 60 * 1000L);
        payRequests.computeIfAbsent(to, k -> Collections.synchronizedList(new ArrayList<>()))
                .removeIf(PayRequest::isExpired);
        payRequests.computeIfAbsent(to, k -> Collections.synchronizedList(new ArrayList<>())).add(req);
        return req;
    }

    public List<PayRequest> getPayRequests(final UUID to) {
        final List<PayRequest> list = payRequests.getOrDefault(to, List.of());
        synchronized (list) {
            list.removeIf(PayRequest::isExpired);
            return new ArrayList<>(list);
        }
    }

    private double round2(final double v) {
        return Math.round(v * 100D) / 100D;
    }

    private double fee(final double amount, final double percent, final double fixed) {
        return round2(Math.max(0D, amount * percent / 100D + fixed));
    }

    private boolean needsConfirm(final UUID actor, final double gross, final boolean bypass) {
        if (bypass)
            return false;
        final double th = settings.getConfirmThresholdAmount();
        return th > 0D && gross >= th;
    }

    private boolean apHasAdmin(final UUID target) {
        final Player p = Bukkit.getPlayer(target);
        return p != null && p.hasPermission(EconomyPerms.COMMAND_ECO_ADMIN);
    }

    private String record(final TransactionType type, final String actorId, final String actorName, final String src,
            final String tgt,
            final Currency currency,
            final double gross, final double feeAmt, final double tax, final double net, final String status,
            final String reason) {
        final TransactionRecord record = TransactionRecord.of(settings.getServerId(), type, actorId, actorName, src,
                tgt,
                currency.id(), gross, feeAmt, tax, net, status, reason);
        dataManager.appendHistory(record);
        if (settings.isLoggingEnabled()) {
            module.transactionLogger().log(record);
        }
        if ("OK".equalsIgnoreCase(status)) {
            checkAlerts(record);
            UUID actor = null;
            try {
                if (actorId != null)
                    actor = UUID.fromString(actorId);
            } catch (final Exception ignored) {
            }
            final EconomyTransactionEvent event = new EconomyTransactionEvent(false, type, actor, src, tgt,
                    currency.id(), gross, feeAmt, tax, net, reason);
            if (Bukkit.isPrimaryThread()) {
                Bukkit.getScheduler().runTaskAsynchronously(this.module.plugin(),
                        () -> Bukkit.getPluginManager().callEvent(event));
            } else {
                Bukkit.getPluginManager().callEvent(event);
            }
        }
        return record.id();
    }

    private void checkAlerts(final TransactionRecord rec) {
        final double large = settings.getAlertLargeAmount();
        if (large > 0D && rec.gross() >= large) {
            module.plugin().warn("[Economy][Alert] Large transaction " + rec.id() + " type=" + rec.type() + " actor="
                    + rec.actorName() + " gross=" + rec.gross() + " " + rec.currencyId());
        }
        if (rec.actorId() != null) {
            try {
                final UUID actor = UUID.fromString(rec.actorId());
                final int n = settings.getAlertRapidCount();
                final int win = settings.getAlertRapidWindowSeconds();
                if (n > 0 && win > 0 && (rec.type() == TransactionType.PAY || rec.type() == TransactionType.EXCHANGE
                        || rec.type() == TransactionType.BANK_WITHDRAW)) {
                    final Deque<Long> dq = rapidByActor.computeIfAbsent(actor, k -> new ArrayDeque<>());
                    final long now = System.currentTimeMillis();
                    dq.addLast(now);
                    while (!dq.isEmpty() && now - dq.peekFirst() > win * 1000L)
                        dq.removeFirst();
                    if (dq.size() >= n) {
                        module.plugin().warn("[Economy][Alert] Rapid activity by " + rec.actorName() + " (" + dq.size()
                                + " ops in " + win + "s)");
                    }
                }
            } catch (final Exception ignored) {
            }
        }
    }

    private double payFeePercent(final Currency c) {
        return c.payFeePercent() >= 0D ? c.payFeePercent() : settings.getPaymentFeePercent();
    }

    private double payFeeFixed(final Currency c) {
        return c.payFeeFixed() >= 0D ? c.payFeeFixed() : settings.getPaymentFeeFixed();
    }

    private double payTaxPercent(final Currency c) {
        return c.payTaxPercent() >= 0D ? c.payTaxPercent() : settings.getPaymentTaxPercent();
    }

    private double exFeePercent(final Currency c) {
        return c.exchangeFeePercent() >= 0D ? c.exchangeFeePercent() : settings.getExchangeFeePercent();
    }

    private double depFeePercent(final Currency c) {
        return c.depositFeePercent() >= 0D ? c.depositFeePercent() : settings.getDepositFeePercent();
    }

    private double wdFeePercent(final Currency c) {
        return c.withdrawFeePercent() >= 0D ? c.withdrawFeePercent() : settings.getWithdrawFeePercent();
    }

    private void routeToTreasury(final Currency currency, final double amount, final String reason) {
        if (!settings.isTreasuryEnabled() || amount <= 0D)
            return;
        final BankAccount treasury = getOrCreateTreasury();
        treasury.setBalance(currency.id(), round2(treasury.getBalance(currency.id()) + amount));
        treasury.addAudit("treasury +" + currency.format(amount) + " reason=" + reason);
        treasury.markDirty();
    }

    public BankAccount getOrCreateTreasury() {
        final String id = settings.getTreasuryBankId().toLowerCase(Locale.ROOT);
        BankAccount b = dataManager.getBanks().get(id);
        if (b != null)
            return b;
        final UUID owner = new UUID(0, 0);
        b = new BankAccount(id, settings.getTreasuryBankName(), owner);
        b.setType(BankAccount.Type.GOVERNMENT);
        dataManager.getBanks().put(id, b);
        b.markDirty();
        dataManager.saveBank(b);
        return b;
    }

    public synchronized OperationResult pay(final UUID actor, final UUID target, final Currency currency,
            final double gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        final OperationResult v = validatePay(actor, target, currency, gross);
        if (v != null)
            return v;
        final EconomyAccount from = getAccount(actor);
        final EconomyAccount to = getAccount(target);
        final double tax = bypassFees ? 0D : round2(gross * payTaxPercent(currency) / 100D);
        final double fees = bypassFees ? 0D : fee(gross, payFeePercent(currency), payFeeFixed(currency));
        final double totalDebit = round2(gross + fees + tax);
        final double net = round2(gross);
        if (totalDebit <= 0D)
            return OperationResult.fail("AMOUNT");
        if (from.getBalance(currency.id()) + 1e-9 < totalDebit)
            return OperationResult.fail("FUNDS");
        if (to.getBalance(currency.id()) + net > currency.maxBalance())
            return OperationResult.fail("LIMIT");

        if (needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationPending p = confirmations.create(actor, "PAY", to.ownerName(), currency, gross,
                    fees,
                    tax, net, () -> {
                        executePay(actor, target, currency, gross, fees, tax, net);
                    }, settings.getConfirmTimeoutSeconds());
            return OperationResult.confirm(p);
        }
        return executePay(actor, target, currency, gross, fees, tax, net);
    }

    private OperationResult validatePay(final UUID actor, final UUID target, final Currency currency,
            final double gross) {
        if (actor.equals(target) && !settings.isAllowSelfPay())
            return OperationResult.fail("SELF");
        if (gross <= 0D)
            return OperationResult.fail("AMOUNT");
        final double min = Math.max(settings.getPayMinAmount(),
                currency.minPayAmount() < 0 ? Double.NEGATIVE_INFINITY : currency.minPayAmount());
        if (gross < min)
            return OperationResult.fail("AMOUNT");
        double max = settings.getPayMaxAmount();
        if (currency.maxPayAmount() >= 0D)
            max = max < 0D ? currency.maxPayAmount() : Math.min(max, currency.maxPayAmount());
        if (max >= 0D && gross > max)
            return OperationResult.fail("LIMIT");
        final EconomyAccount from = getAccount(actor);
        final EconomyAccount to = getAccount(target);
        if (from.isFrozen())
            return OperationResult.fail("FROZEN");
        if (to.isFrozen())
            return OperationResult.fail("TARGET_FROZEN");
        if (!settings.isOfflinePayments() && Bukkit.getPlayer(target) == null)
            return OperationResult.fail("OFFLINE");
        if (!to.isPayEnabled())
            return OperationResult.fail("PAY_DISABLED");
        if (settings.isTrustedModeEnabled() && to.isTrustedOnly() && !to.isTrusted(actor))
            return OperationResult.fail("NOT_TRUSTED");
        final Player ap = Bukkit.getPlayer(actor);
        final String tPerm = currency.getTransferPermission();
        final String rPerm = currency.getReceivePermission();
        if (!tPerm.isBlank() && ap != null && !ap.hasPermission(tPerm)
                && !ap.hasPermission(EconomyPerms.COMMAND_ECO_ADMIN))
            return OperationResult.fail("NO_PERMISSION");
        final Player tp = Bukkit.getPlayer(target);
        if (!rPerm.isBlank() && tp != null && !tp.hasPermission(rPerm) && !apHasAdmin(target))
            return OperationResult.fail("NO_PERMISSION");
        if (settings.getPayDailyLimit() >= 0D
                && from.dailyTotal("PAY", currency.id()) + gross > settings.getPayDailyLimit())
            return OperationResult.fail("DAILY_LIMIT");
        if (settings.getPayDailyCount() >= 0
                && from.dailyCount("PAY", currency.id()) + 1 > settings.getPayDailyCount())
            return OperationResult.fail("DAILY_LIMIT");
        return null;
    }

    private synchronized OperationResult executePay(final UUID actor, final UUID target, final Currency currency,
            final double gross,
            final double fees, final double tax, final double net) {
        final EconomyAccount from = getAccount(actor);
        final EconomyAccount to = getAccount(target);
        final OperationResult v = validatePay(actor, target, currency, gross);
        if (v != null)
            return v;
        final double totalDebit = round2(gross + fees + tax);
        if (!from.withdraw(currency.id(), totalDebit, currency))
            return OperationResult.fail("FUNDS");
        if (!to.deposit(currency.id(), net, currency)) {
            from.deposit(currency.id(), totalDebit, currency);
            return OperationResult.fail("LIMIT");
        }
        from.recordDaily(TransactionType.PAY, currency.id(), gross);
        routeToTreasury(currency, round2(fees + tax), "pay:" + from.ownerName() + "->" + to.ownerName());
        final String txId = record(TransactionType.PAY, actor.toString(), from.ownerName(), actor.toString(),
                target.toString(), currency, gross, fees, tax, net, "OK", "pay");
        return OperationResult.ok(gross, fees, tax, net, txId);
    }

    public synchronized OperationResult adminGive(final UUID actor, final UUID target, final Currency currency,
            final double amount,
            final String reason) {
        if (amount <= 0D)
            return OperationResult.fail("AMOUNT");
        final EconomyAccount to = getAccount(target);
        if (!to.deposit(currency.id(), amount, currency))
            return OperationResult.fail("LIMIT");
        final String txId = record(TransactionType.ADMIN_GIVE, actor.toString(), Utils.nameOf(actor), "SERVER",
                target.toString(),
                currency, amount, 0, 0, amount, "OK", reason);
        return OperationResult.ok(amount, 0, 0, amount, txId);
    }

    public synchronized OperationResult adminTake(final UUID actor, final UUID target, final Currency currency,
            final double amount,
            final String reason) {
        if (amount <= 0D)
            return OperationResult.fail("AMOUNT");
        final EconomyAccount to = getAccount(target);
        if (!to.withdraw(currency.id(), amount, currency))
            return OperationResult.fail("FUNDS");
        final String txId = record(TransactionType.ADMIN_TAKE, actor.toString(), Utils.nameOf(actor), target.toString(),
                "SERVER",
                currency, amount, 0, 0, amount, "OK", reason);
        return OperationResult.ok(amount, 0, 0, amount, txId);
    }

    public synchronized OperationResult adminSet(final UUID actor, final UUID target, final Currency currency,
            final double amount,
            final String reason) {
        if (amount < currency.minBalance() || amount > currency.maxBalance())
            return OperationResult.fail("LIMIT");
        final EconomyAccount to = getAccount(target);
        final double old = to.getBalance(currency.id());
        to.setBalance(currency.id(), currency.normalize(amount));
        final String txId = record(TransactionType.ADMIN_SET, actor.toString(), Utils.nameOf(actor), target.toString(),
                target.toString(), currency, Math.abs(amount - old), 0, 0, amount, "OK", reason);
        return OperationResult.ok(amount, 0, 0, amount, txId);
    }

    public synchronized OperationResult exchange(final UUID actor, final Currency fromCur, final Currency toCur,
            final double gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (fromCur.id().equals(toCur.id()))
            return OperationResult.fail("SAME");
        if (gross <= 0D)
            return OperationResult.fail("AMOUNT");
        if (!fromCur.isUsable() || !toCur.isUsable())
            return OperationResult.fail("EXCHANGE_DISABLED");
        if (!fromCur.isExchangeAllowed() || !toCur.isExchangeAllowed())
            return OperationResult.fail("EXCHANGE_DISABLED");
        final double min = Math.max(settings.getExchangeMinAmount(), Math.max(fromCur.minExchangeAmount(), 0D));
        if (gross < min)
            return OperationResult.fail("AMOUNT");
        double max = settings.getExchangeMaxAmount();
        if (fromCur.maxExchangeAmount() >= 0D)
            max = max < 0D ? fromCur.maxExchangeAmount() : Math.min(max, fromCur.maxExchangeAmount());
        if (max >= 0D && gross > max)
            return OperationResult.fail("LIMIT");
        final EconomyAccount acc = getAccount(actor);
        if (acc.isFrozen())
            return OperationResult.fail("FROZEN");
        final double feeAmt = bypassFees ? 0D : fee(gross, exFeePercent(fromCur), 0D);
        final double debit = round2(gross + feeAmt);
        final double raw = gross * (fromCur.exchangeRate() / Math.max(0.0000001D, toCur.exchangeRate()));
        final double spread = bypassFees ? 0D : (raw * Math.max(0D, toCur.exchangeSpreadPercent()) / 100D);
        final double netTo = toCur.normalize(Math.max(0D, raw - spread));
        if (netTo <= 0D)
            return OperationResult.fail("AMOUNT");
        if (settings.getExchangeDailyLimit() >= 0D
                && acc.dailyTotal("EXCHANGE", fromCur.id()) + gross > settings.getExchangeDailyLimit())
            return OperationResult.fail("DAILY_LIMIT");
        if (acc.getBalance(fromCur.id()) + 1e-9 < debit)
            return OperationResult.fail("FUNDS");
        if (acc.getBalance(toCur.id()) + netTo > toCur.maxBalance())
            return OperationResult.fail("LIMIT");
        if (needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationPending p = confirmations.create(actor, "EXCHANGE", toCur.name(), fromCur,
                    gross,
                    feeAmt, 0, netTo, () -> {
                        executeExchange(actor, fromCur, toCur, gross, feeAmt, netTo);
                    }, settings.getConfirmTimeoutSeconds());
            return OperationResult.confirm(p);
        }
        return executeExchange(actor, fromCur, toCur, gross, feeAmt, netTo);
    }

    private synchronized OperationResult executeExchange(final UUID actor, final Currency fromCur, final Currency toCur,
            final double gross,
            final double feeAmt, final double netTo) {
        final EconomyAccount acc = getAccount(actor);
        final double debit = round2(gross + feeAmt);
        if (!acc.withdraw(fromCur.id(), debit, fromCur))
            return OperationResult.fail("FUNDS");
        if (!acc.deposit(toCur.id(), netTo, toCur)) {
            acc.deposit(fromCur.id(), debit, fromCur);
            return OperationResult.fail("LIMIT");
        }
        acc.recordDaily("EXCHANGE", fromCur.id(), gross);
        routeToTreasury(fromCur, feeAmt, "exchange:" + acc.ownerName());
        final String txId = record(TransactionType.EXCHANGE, actor.toString(), acc.ownerName(), actor.toString(),
                actor.toString(), fromCur, gross, feeAmt, 0, netTo, "OK", "to=" + toCur.id() + ";net=" + netTo);
        return OperationResult.ok(gross, feeAmt, 0, netTo, txId);
    }

    private OperationResult validateBankWithdraw(final UUID actor, final BankAccount bank, final Currency currency,
            final double gross, final boolean ignoreApproval) {
        if (bank.isFrozen())
            return OperationResult.fail("BANK_FROZEN");
        if (gross <= 0D)
            return OperationResult.fail("AMOUNT");
        final double min = Math.max(settings.getWithdrawMinAmount(),
                currency.minWithdrawAmount() < 0 ? Double.NEGATIVE_INFINITY : currency.minWithdrawAmount());
        if (gross < min)
            return OperationResult.fail("AMOUNT");
        double max = settings.getWithdrawMaxAmount();
        if (currency.maxWithdrawAmount() >= 0D)
            max = max < 0D ? currency.maxWithdrawAmount() : Math.min(max, currency.maxWithdrawAmount());
        if (max >= 0D && gross > max)
            return OperationResult.fail("LIMIT");
        if (!bank.canWithdraw(actor))
            return OperationResult.fail("NO_PERMISSION");
        if (!bank.canWithdrawAmount(actor, currency.id(), gross))
            return OperationResult.fail("DAILY_LIMIT");
        if (!ignoreApproval && bank.approvalThreshold() >= 0D && gross >= bank.approvalThreshold()
                && !bank.canApprove(actor))
            return OperationResult.fail("APPROVAL_REQUIRED");
        return null;
    }

    public synchronized OperationResult bankDeposit(final UUID actor, final BankAccount bank, final Currency currency,
            final double gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (bank.isFrozen())
            return OperationResult.fail("BANK_FROZEN");
        if (gross <= 0D)
            return OperationResult.fail("AMOUNT");
        if (!bank.canDeposit(actor))
            return OperationResult.fail("NO_PERMISSION");
        if (!bank.canDepositAmount(currency.id(), gross))
            return OperationResult.fail("DAILY_LIMIT");
        final EconomyAccount acc = getAccount(actor);
        if (acc.isFrozen())
            return OperationResult.fail("FROZEN");
        final double feeAmt = bypassFees ? 0D : fee(gross, depFeePercent(currency), 0D);
        final double debit = round2(gross + feeAmt);
        final double net = round2(gross);
        if (acc.getBalance(currency.id()) + 1e-9 < debit)
            return OperationResult.fail("FUNDS");
        if (bank.getBalance(currency.id()) + net > currency.maxBalance())
            return OperationResult.fail("LIMIT");
        if (needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationPending p = confirmations.create(actor, "BANK_DEPOSIT", bank.name(), currency,
                    gross,
                    feeAmt, 0, net, () -> executeBankDeposit(actor, bank, currency, gross, feeAmt, net),
                    settings.getConfirmTimeoutSeconds());
            return OperationResult.confirm(p);
        }
        return executeBankDeposit(actor, bank, currency, gross, feeAmt, net);
    }

    private synchronized OperationResult executeBankDeposit(final UUID actor, final BankAccount bank,
            final Currency currency,
            final double gross, final double feeAmt, final double net) {
        final EconomyAccount acc = getAccount(actor);
        final double debit = round2(gross + feeAmt);
        if (!acc.withdraw(currency.id(), debit, currency))
            return OperationResult.fail("FUNDS");
        bank.setBalance(currency.id(), round2(bank.getBalance(currency.id()) + net));
        bank.recordDeposit(actor, currency.id(), gross);
        bank.addAudit(acc.ownerName() + " deposited " + currency.format(net));
        routeToTreasury(currency, feeAmt, "bank_deposit:" + bank.id());
        final String txId = record(TransactionType.BANK_DEPOSIT, actor.toString(), acc.ownerName(), actor.toString(),
                "bank:" + bank.id(), currency, gross, feeAmt, 0, net, "OK", bank.id());
        return OperationResult.ok(gross, feeAmt, 0, net, txId);
    }

    public synchronized OperationResult bankWithdraw(final UUID actor, final BankAccount bank, final Currency currency,
            final double gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        final OperationResult v = validateBankWithdraw(actor, bank, currency, gross, true);
        if (v != null)
            return v;
        final EconomyAccount acc = getAccount(actor);
        if (acc.isFrozen())
            return OperationResult.fail("FROZEN");
        final double feeAmt = bypassFees ? 0D : fee(gross, wdFeePercent(currency), 0D);
        final double net = round2(gross - feeAmt);
        if (net < 0D)
            return OperationResult.fail("AMOUNT");
        if (bank.getBalance(currency.id()) + 1e-9 < gross)
            return OperationResult.fail("FUNDS");
        if (acc.getBalance(currency.id()) + net > currency.maxBalance())
            return OperationResult.fail("LIMIT");

        final boolean needsApproval = bank.approvalThreshold() >= 0D && gross >= bank.approvalThreshold()
                && !bank.canApprove(actor);
        if (needsApproval) {
            final String requestId = UUID.randomUUID().toString().substring(0, 8);
            final long now = System.currentTimeMillis();
            final long expires = now + Math.max(60, settings.getConfirmTimeoutSeconds()) * 1000L * 30L; // 30x confirm
            // timeout, min 30min
            final BankWithdrawalRequest req = new BankWithdrawalRequest(requestId, bank.id(), actor,
                    currency.id(),
                    round2(gross), round2(feeAmt), 0D, round2(net), now, expires);
            bank.addWithdrawalRequest(req);
            bank.addAudit(
                    acc.ownerName() + " requested withdrawal " + currency.format(gross) + " [" + requestId + "]");
            bank.markDirty();
            dataManager.saveBank(bank);
            return OperationResult.pendingApproval(requestId, gross, feeAmt, 0D, net);
        }

        if (needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationPending p = confirmations.create(actor, "BANK_WITHDRAW", bank.name(), currency,
                    gross, feeAmt, 0, net, () -> executeBankWithdraw(actor, bank, currency, gross, feeAmt, net, true),
                    settings.getConfirmTimeoutSeconds());
            return OperationResult.confirm(p);
        }
        return executeBankWithdraw(actor, bank, currency, gross, feeAmt, net, true);
    }

    private synchronized OperationResult executeBankWithdraw(final UUID actor, final BankAccount bank,
            final Currency currency,
            final double gross, final double feeAmt, final double net, final boolean ignoreApproval) {
        final EconomyAccount acc = getAccount(actor);
        final OperationResult v = validateBankWithdraw(actor, bank, currency, gross, ignoreApproval);
        if (v != null)
            return v;
        if (bank.getBalance(currency.id()) + 1e-9 < gross)
            return OperationResult.fail("FUNDS");
        bank.setBalance(currency.id(), round2(bank.getBalance(currency.id()) - gross));
        if (!acc.deposit(currency.id(), net, currency)) {
            bank.setBalance(currency.id(), round2(bank.getBalance(currency.id()) + gross));
            return OperationResult.fail("LIMIT");
        }
        bank.recordWithdraw(actor, currency.id(), gross);
        bank.addAudit(acc.ownerName() + " withdrew " + currency.format(gross));
        routeToTreasury(currency, feeAmt, "bank_withdraw:" + bank.id());
        final String txId = record(TransactionType.BANK_WITHDRAW, actor.toString(), acc.ownerName(),
                "bank:" + bank.id(), actor.toString(), currency, gross, feeAmt, 0, net, "OK", bank.id());
        return OperationResult.ok(gross, feeAmt, 0, net, txId);
    }

    public synchronized OperationResult approveBankWithdrawal(final UUID approverId, final BankAccount bank,
            final String requestId) {
        bank.pruneExpired();
        final Optional<BankWithdrawalRequest> opt = bank.getWithdrawalRequest(requestId);
        if (opt.isEmpty())
            return OperationResult.fail("NOT_FOUND");
        final BankWithdrawalRequest req = opt.get();
        if (!req.isPending())
            return OperationResult.fail("NOT_PENDING");
        if (!bank.canApprove(approverId))
            return OperationResult.fail("NO_PERMISSION");
        final Currency currency = dataManager.getCurrency(req.currencyId());
        if (currency == null || !currency.isUsable())
            return OperationResult.fail("UNKNOWN_CURRENCY");

        final OperationResult res = executeBankWithdraw(req.actorId(), bank, currency, req.gross(), req.fee(),
                req.net(),
                true);
        if (!res.success) {
            final BankWithdrawalRequest failed = req.withStatus("FAILED", approverId,
                    res.messageKey == null ? "failed" : res.messageKey);
            bank.updateWithdrawalRequest(failed);
            bank.addAudit("withdraw request " + req.id() + " failed: " + failed.note());
            dataManager.saveBank(bank);
            return res;
        }
        final BankWithdrawalRequest done = req.withStatus("EXECUTED", approverId, "approved");
        bank.updateWithdrawalRequest(done);
        bank.addAudit(Utils.nameOf(approverId) + " approved withdrawal request " + req.id());
        dataManager.saveBank(bank);
        return OperationResult.ok(req.gross(), req.fee(), req.tax(), req.net(), res.txId);
    }

    public synchronized OperationResult denyBankWithdrawal(final UUID approverId, final BankAccount bank,
            final String requestId, final String note) {
        bank.pruneExpired();
        final Optional<BankWithdrawalRequest> opt = bank.getWithdrawalRequest(requestId);
        if (opt.isEmpty())
            return OperationResult.fail("NOT_FOUND");
        final BankWithdrawalRequest req = opt.get();
        if (!req.isPending())
            return OperationResult.fail("NOT_PENDING");
        if (!bank.canApprove(approverId))
            return OperationResult.fail("NO_PERMISSION");
        final BankWithdrawalRequest denied = req.withStatus("DENIED", approverId, note == null ? "" : note);
        bank.updateWithdrawalRequest(denied);
        bank.addAudit(Utils.nameOf(approverId) + " denied withdrawal request " + req.id());
        dataManager.saveBank(bank);
        return OperationResult.ok(req.gross(), req.fee(), req.tax(), req.net(), null);
    }

    public synchronized OperationResult withdrawToItem(final UUID actor, final Currency currency, final double amount,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (amount <= 0D)
            return OperationResult.fail("AMOUNT");
        final double min = Math.max(settings.getWithdrawMinAmount(),
                currency.minWithdrawAmount() < 0 ? Double.NEGATIVE_INFINITY : currency.minWithdrawAmount());
        if (amount < min)
            return OperationResult.fail("AMOUNT");
        final EconomyAccount acc = getAccount(actor);
        if (acc.isFrozen())
            return OperationResult.fail("FROZEN");
        final double feeAmt = bypassFees ? 0D : fee(amount, wdFeePercent(currency), 0D);
        final double total = round2(amount + feeAmt);
        if (acc.getBalance(currency.id()) + 1e-9 < total)
            return OperationResult.fail("FUNDS");
        if (needsConfirm(actor, amount, bypassConfirm)) {
            final ConfirmationPending p = confirmations.create(actor, "ITEM_WITHDRAW", currency.name(),
                    currency,
                    amount, feeAmt, 0, amount, () -> executeWithdrawToItem(actor, currency, amount, feeAmt),
                    settings.getConfirmTimeoutSeconds());
            return OperationResult.confirm(p);
        }
        return executeWithdrawToItem(actor, currency, amount, feeAmt);
    }

    private synchronized OperationResult executeWithdrawToItem(final UUID actor, final Currency currency,
            final double amount,
            final double feeAmt) {
        final Player player = Bukkit.getPlayer(actor);
        if (player == null) {
            return OperationResult.fail("OFFLINE");
        }
        final EconomyAccount acc = getAccount(actor);
        final double total = round2(amount + feeAmt);
        if (!acc.withdraw(currency.id(), total, currency)) {
            return OperationResult.fail("FUNDS");
        }
        player.getInventory().addItem(new ItemCurrency(currency, amount).toItem());

        routeToTreasury(currency, feeAmt, "item_withdraw:" + acc.ownerName());
        final String txId = record(TransactionType.ITEM_WITHDRAW, actor.toString(), acc.ownerName(),
                actor.toString(),
                "ITEM", currency, amount, feeAmt, 0, amount, "OK", "item withdraw");
        return OperationResult.ok(amount, feeAmt, 0, amount, txId);
    }

    public synchronized void depositRaw(final UUID target, final Currency currency, final double amount,
            final TransactionType type,
            final String reason) {
        if (amount <= 0D) {
            return;
        }
        final EconomyAccount acc = getAccount(target);
        if (acc.deposit(currency.id(), amount, currency)) {
            record(type, "SYSTEM", "SYSTEM", "SYSTEM", target.toString(), currency, amount, 0, 0, amount, "OK", reason);
        }
    }

    public synchronized boolean withdrawRaw(final UUID target, final Currency currency, final double amount,
            final TransactionType type,
            final String reason) {
        if (amount <= 0D)
            return false;
        final EconomyAccount acc = getAccount(target);
        if (!acc.withdraw(currency.id(), amount, currency))
            return false;
        record(type, target.toString(), acc.ownerName(), target.toString(), "SYSTEM", currency, amount, 0, 0, amount,
                "OK", reason);
        return true;
    }

    public synchronized void processBankInterest() {
        if (settings.getBankInterestPercent() <= 0D)
            return;
        for (final BankAccount bank : dataManager.getBanks().values()) {
            for (final Currency c : dataManager.getCurrencies().values()) {
                if (!c.isUsable())
                    continue;
                final double bal = bank.getBalance(c.id());
                if (bal <= 0D)
                    continue;
                double interest = round2(bal * settings.getBankInterestPercent() / 100D);
                if (settings.getBankInterestCap() >= 0D)
                    interest = Math.min(interest, settings.getBankInterestCap());
                if (interest <= 0D)
                    continue;
                if (bal + interest > c.maxBalance())
                    interest = Math.max(0D, c.maxBalance() - bal);
                if (interest <= 0D)
                    continue;
                bank.setBalance(c.id(), round2(bal + interest));
                bank.addAudit("interest +" + c.format(interest));
                record(TransactionType.INTEREST, "SYSTEM", "SYSTEM", "SYSTEM", "bank:" + bank.id(), c, interest, 0,
                        0, interest, "OK", "bank interest");
            }
            bank.markDirty();
        }
    }

    public synchronized void processBankUpkeep() {
        if (settings.getBankUpkeepPercent() <= 0D)
            return;
        for (final BankAccount bank : dataManager.getBanks().values()) {
            for (final Currency c : dataManager.getCurrencies().values()) {
                if (!c.isUsable())
                    continue;
                final double bal = bank.getBalance(c.id());
                if (bal <= 0D)
                    continue;
                double tax = round2(bal * settings.getBankUpkeepPercent() / 100D);
                if (tax <= 0D)
                    continue;
                final double next = Math.max(c.minBalance(), bal - tax);
                tax = round2(bal - next);
                if (tax <= 0D)
                    continue;
                bank.setBalance(c.id(), next);
                bank.addAudit("upkeep -" + c.format(tax));
                routeToTreasury(c, tax, "bank_upkeep:" + bank.id());
                record(TransactionType.TAX, "SYSTEM", "SYSTEM", "bank:" + bank.id(), "TREASURY", c, tax, 0, 0, tax,
                        "OK", "bank upkeep");
            }
            bank.markDirty();
        }
    }

    public synchronized void processSalaries() {
        if (!settings.isSalaryEnabled())
            return;
        final Currency c = resolveCurrency(settings.getSalaryCurrency());
        if (c == null)
            return;
        for (final Player p : Bukkit.getOnlinePlayers()) {
            double amount = 0D;
            for (final org.bukkit.permissions.PermissionAttachmentInfo pai : p.getEffectivePermissions()) {
                if (!pai.getValue())
                    continue;
                final String perm = pai.getPermission();
                if (perm.startsWith("sunlight.economy.salary.")) {
                    try {
                        amount = Math.max(amount,
                                Double.parseDouble(perm.substring("sunlight.economy.salary.".length())));
                    } catch (final Exception ignored) {
                    }
                }
            }
            if (amount > 0D)
                depositRaw(p.getUniqueId(), c, amount, TransactionType.OTHER, "salary");
        }
    }

    public synchronized void tryDailyReward(final Player player) {
        if (!settings.isDailyRewardEnabled())
            return;
        final Currency c = resolveCurrency(settings.getDailyRewardCurrency());
        if (c == null || settings.getDailyRewardAmount() <= 0D)
            return;
        final long last = lastDailyReward.getOrDefault(player.getUniqueId(), 0L);
        final long now = System.currentTimeMillis();
        if (now - last < 20L * 60L * 60L * 1000L)
            return;
        lastDailyReward.put(player.getUniqueId(), now);
        depositRaw(player.getUniqueId(), c, settings.getDailyRewardAmount(), TransactionType.OTHER, "daily reward");
        player.sendMessage("§aDaily reward: §f" + c.format(settings.getDailyRewardAmount()));
    }

    public void rebuildBaltop() {
        final Map<String, List<Map.Entry<UUID, Double>>> next = new HashMap<>();
        for (final Currency currency : dataManager.getCurrencies().values()) {
            if (!currency.isLeaderboardEnabled() || !currency.isUsable())
                continue;
            List<Map.Entry<UUID, Double>> list = new ArrayList<>();
            for (final EconomyAccount account : dataManager.getAccounts().values()) {
                if (account.isBaltopHidden())
                    continue;
                if (settings.getBaltopExcluded().contains(account.ownerName().toLowerCase(Locale.ROOT)))
                    continue;
                final double bal = account.getBalance(currency.id());
                if (bal <= 0D)
                    continue;
                list.add(Map.entry(account.ownerId(), bal));
            }
            list.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
            if (list.size() > Math.max(1, settings.getBaltopSize())) {
                list = new ArrayList<>(list.subList(0, Math.max(1, settings.getBaltopSize())));
            }
            next.put(currency.id(), list);
        }
        baltopCache.clear();
        baltopCache.putAll(next);
    }

    public List<Map.Entry<UUID, Double>> getBaltop(final String currencyId) {
        return baltopCache.getOrDefault(currencyId.toLowerCase(Locale.ROOT), Collections.emptyList());
    }

    public Map<String, Object> moneySupplyReport() {
        final Map<String, Double> totals = new LinkedHashMap<>();
        for (final Currency c : dataManager.getCurrencies().values())
            totals.put(c.id(), 0D);
        for (final EconomyAccount a : dataManager.getAccounts().values()) {
            for (final Map.Entry<String, Double> e : a.balances().entrySet())
                totals.merge(e.getKey(), e.getValue() == null ? 0D : e.getValue(), Double::sum);
        }
        for (final BankAccount b : dataManager.getBanks().values()) {
            for (final Map.Entry<String, Double> e : b.balances().entrySet())
                totals.merge(e.getKey(), e.getValue() == null ? 0D : e.getValue(), Double::sum);
        }
        final Map<String, Object> report = new LinkedHashMap<>();
        report.put("accounts", dataManager.getAccounts().size());
        report.put("banks", dataManager.getBanks().size());
        report.put("currencies", totals);
        return report;
    }

    public List<String> integrityCheck() {
        final List<String> issues = new ArrayList<>();
        for (final EconomyAccount a : dataManager.getAccounts().values()) {
            for (final Map.Entry<String, Double> e : a.balances().entrySet()) {
                final Currency c = dataManager.getCurrency(e.getKey());
                if (c == null) {
                    issues.add("Account " + a.ownerName() + " has unknown currency " + e.getKey());
                    continue;
                }
                final double v = e.getValue() == null ? 0D : e.getValue();
                if (v < c.minBalance() || v > c.maxBalance())
                    issues.add("Account " + a.ownerName() + " balance out of bounds for " + c.id() + ": " + v);
                if (Double.isNaN(v) || Double.isInfinite(v))
                    issues.add("Account " + a.ownerName() + " has invalid balance for " + c.id());
            }
        }
        for (final BankAccount b : dataManager.getBanks().values()) {
            if (!b.members().containsKey(b.ownerId()))
                issues.add("Bank " + b.id() + " missing owner member entry");
            for (final Map.Entry<String, Double> e : b.balances().entrySet()) {
                final Currency c = dataManager.getCurrency(e.getKey());
                if (c == null) {
                    issues.add("Bank " + b.id() + " has unknown currency " + e.getKey());
                    continue;
                }
                final double v = e.getValue() == null ? 0D : e.getValue();
                if (v < 0D || Double.isNaN(v) || Double.isInfinite(v))
                    issues.add("Bank " + b.id() + " invalid balance for " + c.id());
            }
        }
        if (issues.isEmpty())
            issues.add("No issues found.");
        return issues;
    }

    public void saveDirty() {
        try {
            CompletableFuture.allOf(
                    dataManager.saveAccounts(true),
                    dataManager.saveBanks(true)).join();
        } catch (final Exception ex) {
            ex.printStackTrace();
        }
        dataManager.saveHistory();
    }

    public void saveAll() {
        try {
            CompletableFuture.allOf(
                    dataManager.saveCurrencies(),
                    dataManager.saveAccounts(false),
                    dataManager.saveBanks(false)).join();
        } catch (final Exception ex) {
            ex.printStackTrace();
        }
        dataManager.saveHistory();
    }
}