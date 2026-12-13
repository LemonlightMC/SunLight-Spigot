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
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationExchangePending;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationPending;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyResult.EconomyResultMessage;
import su.nightexpress.sunlight.utils.Utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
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

public class EconomyService {

    public static class OperationResult {
        public final boolean success;
        public final String messageKey;
        public final double gross;
        public final double fee;
        public final double tax;
        public final double net;
        public final double spread;
        public final double rate;
        public final String txId;
        public final ConfirmationPending confirmation;
        public final String requestId;

        private OperationResult(final boolean success, final String messageKey, final double gross, final double fee,
                final double tax, final double net, final double spread, final double rate,
                final String txId, final ConfirmationPending confirmation, final String requestId) {
            this.success = success;
            this.messageKey = messageKey;
            this.gross = gross;
            this.fee = fee;
            this.tax = tax;
            this.net = net;
            this.spread = spread;
            this.rate = rate;
            this.txId = txId;
            this.confirmation = confirmation;
            this.requestId = requestId;
        }

        public static OperationResult ok(final double gross, final double fee, final double tax, final double net,
                final String txId) {
            return new OperationResult(true, null, gross, fee, tax, net, 0D, 0D, txId, null, null);
        }

        public static OperationResult ok(final double gross, final double fee, final double tax, final double net,
                final double spread, final double rate, final String txId) {
            return new OperationResult(true, null, gross, fee, tax, net, spread, rate, txId, null, null);
        }

        public static OperationResult fail(final String key) {
            return new OperationResult(false, key, 0, 0, 0, 0, 0D, 0D, null, null, null);
        }

        public static OperationResult confirm(final ConfirmationPending p) {
            if (p instanceof final ConfirmationExchangePending p2) {
                return new OperationResult(false, "CONFIRM", p2.gross,
                        p2.fee,
                        p2.tax,
                        p2.net,
                        p2.spread,
                        p2.rate, null,
                        p2,
                        null);
            }
            return new OperationResult(false, "CONFIRM", p.gross, p.fee, p.tax, p.net, 0, 0, null, p, null);
        }

        public static OperationResult pendingApproval(final String requestId, final double gross, final double fee,
                final double tax, final double net) {
            return new OperationResult(true, "APPROVAL_PENDING", gross, fee, tax, net, 0D, 0D, null, null, requestId);
        }
    }

    public record PayRequest(String id, UUID from, UUID to, String currencyId, double amount, long createdAt,
            long expiresAt) {
        public boolean isExpired() {
            return expiresAt > 0 && System.currentTimeMillis() > expiresAt;
        }
    }

    private final EconomyModule module;
    private final EconomySettings settings;
    private final EconomyDataManager dataManager;

    private final Map<String, List<Map.Entry<UUID, Double>>> baltopCache = new ConcurrentHashMap<>();
    private final Map<UUID, Deque<Long>> rapidByActor = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastDailyReward = new ConcurrentHashMap<>();
    private final Map<UUID, List<PayRequest>> payRequests = new ConcurrentHashMap<>();

    public EconomyService(final EconomyModule module) {
        this.module = module;
        this.settings = module.settings();
        this.dataManager = module.dataManager();

        dataManager.setHistoryRetention(module.settings().historyRetention());
    }

    public Currency resolveCurrency(final String id) {
        final Currency c = id == null ? module.dataManager().getPrimaryCurrency()
                : module.dataManager().getCurrency(id);
        return c != null && c.isUsable() ? c : null;
    }

    public synchronized EconomyAccount getAccount(final UUID id) {
        final OfflinePlayer off = Bukkit.getOfflinePlayer(id);
        final String name = off.getName() != null ? off.getName() : "Unknown";
        final EconomyAccount acc = module.dataManager().getOrCreateAccount(id, name);
        if (off.getName() != null && !off.getName().equals(acc.ownerName())) {
            acc.setOwnerName(off.getName());
            acc.markDirty();
        }
        return acc;
    }

    public synchronized Optional<UUID> resolvePlayerId(final String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        final Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return Optional.of(online.getUniqueId());
        }
        for (final EconomyAccount acc : dataManager.getAccounts().values()) {
            final String ownerName = acc.ownerName();
            if (ownerName != null && ownerName.equalsIgnoreCase(name)) {
                return Optional.of(acc.ownerId());
            }
        }
        final OfflinePlayer off = Bukkit.getOfflinePlayer(name);
        if (off != null && (off.hasPlayedBefore() || off.isOnline()) && off.getUniqueId() != null) {
            return Optional.of(off.getUniqueId());
        }
        return Optional.empty();
    }

    public PayRequest createPayRequest(final UUID from, final UUID to, final String currencyId, final double amount) {
        final PayRequest req = new PayRequest(UUID.randomUUID().toString().substring(0, 8), from, to, currencyId,
                amount, System.currentTimeMillis(),
                System.currentTimeMillis() + 15 * 60 * 1000L);
        payRequests.computeIfAbsent(to, k -> Collections.synchronizedList(new ArrayList<>()))
                .removeIf(PayRequest::isExpired);
        payRequests.computeIfAbsent(to, k -> Collections.synchronizedList(new ArrayList<>())).add(req);
        return req;
    }

    public Optional<PayRequest> getPayRequest(final UUID to, final String id) {
        if (id == null) {
            return Optional.empty();
        }
        for (final PayRequest req : getPayRequests(to)) {
            if (req.id().equalsIgnoreCase(id)) {
                return Optional.of(req);
            }
        }
        return Optional.empty();
    }

    public boolean denyPayRequest(final UUID to, final String id) {
        final List<PayRequest> list = payRequests.getOrDefault(to, Collections.emptyList());
        synchronized (list) {
            list.removeIf(PayRequest::isExpired);
            return list.removeIf(r -> r.id().equalsIgnoreCase(id));
        }
    }

    public List<PayRequest> getPayRequests(final UUID to) {
        final List<PayRequest> list = payRequests.getOrDefault(to, List.of());
        synchronized (list) {
            list.removeIf(PayRequest::isExpired);
            return new ArrayList<>(list);
        }
    }

    public double fee(final double amount, final double percent, final double fixed) {
        final double safePercent = Double.isFinite(percent) ? percent : 0D;
        final double safeFixed = Double.isFinite(fixed) ? fixed : 0D;
        final double value = amount * safePercent / 100D + safeFixed;
        if (!Double.isFinite(value)) {
            return 0D;
        }
        return Utils.round2(Math.max(0D, value));
    }

    public boolean needsConfirm(final UUID actor, final double gross, final boolean bypass) {
        if (bypass) {
            return false;
        }
        final double th = settings.confirmThresholdAmount();
        return th > 0D && gross >= th;
    }

    public synchronized String record(final TransactionType type, final String actorId, final String actorName,
            final String src,
            final String tgt,
            final Currency currency,
            final double gross, final double feeAmt, final double tax, final double net, final String status,
            final String reason) {
        final TransactionRecord record = TransactionRecord.of(settings.serverId(), type, actorId, actorName, src,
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
                if (actorId != null && !actorId.isBlank()) {
                    actor = UUID.fromString(actorId);
                }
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
        final double large = settings.alertLargeAmount();
        if (large > 0D && rec.gross() >= large) {
            module.plugin().warn("[Economy][Alert] Large transaction " + rec.id() + " type=" + rec.type() + " actor="
                    + rec.actorName() + " gross=" + rec.gross() + " " + rec.currencyId());
        }
        if (rec.actorId() != null) {
            try {
                final UUID actor = UUID.fromString(rec.actorId());
                final int n = settings.alertRapidCount();
                final int win = settings.alertRapidWindowSeconds();
                if (n > 0 && win > 0 && (rec.type() == TransactionType.PAY || rec.type() == TransactionType.EXCHANGE
                        || rec.type() == TransactionType.BANK_WITHDRAW)) {
                    final Deque<Long> dq = rapidByActor.computeIfAbsent(actor, k -> new ArrayDeque<>());
                    final long now = System.currentTimeMillis();
                    dq.addLast(now);
                    while (!dq.isEmpty() && now - dq.peekFirst() > win * 1000L) {
                        dq.removeFirst();
                    }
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
        return c.payFeePercent() >= 0D ? c.payFeePercent() : settings.paymentFeePercent();
    }

    private double payFeeFixed(final Currency c) {
        return c.payFeeFixed() >= 0D ? c.payFeeFixed() : settings.paymentFeeFixed();
    }

    private double payTaxPercent(final Currency c) {
        return c.payTaxPercent() >= 0D ? c.payTaxPercent() : settings.paymentTaxPercent();
    }

    private double exFeePercent(final Currency c) {
        return c.exchangeFeePercent() >= 0D ? c.exchangeFeePercent() : settings.exchangeFeePercent();
    }

    private double withdrawItemFeePercent(final Currency c) {
        return c.withdrawItemFeePercent() >= 0D ? c.withdrawItemFeePercent() : settings.withdrawItemFeePercent();
    }

    public void routeToTreasury(final Currency currency, final double amount, final String reason) {
        if (!settings.isTreasuryEnabled() || amount <= 0D) {
            return;
        }
        final BankAccount treasury = getOrCreateTreasury();
        treasury.setBalance(currency.id(), Utils.round2(treasury.getBalance(currency.id()) + amount));
        treasury.addAudit("treasury +" + currency.format(amount) + " reason=" + reason, settings.bankAuditCap());
        treasury.markDirty();
        module.bankService().persistBank(treasury);
    }

    public BankAccount getOrCreateTreasury() {
        final String id = settings.treasuryBankId().toLowerCase(Locale.ROOT);
        BankAccount treasuryBank = dataManager.getBanks().get(id);
        if (treasuryBank != null) {
            return treasuryBank;
        }
        final UUID owner = new UUID(0, 0);
        treasuryBank = new BankAccount(id, settings.treasuryBankName(), owner);
        treasuryBank.setType(BankAccount.Type.GOVERNMENT);
        dataManager.getBanks().put(id, treasuryBank);
        treasuryBank.markDirty();
        dataManager.saveBank(treasuryBank);
        return treasuryBank;
    }

    public synchronized EconomyResult pay(final UUID actor, final UUID target, final Currency currency,
            final double gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResult.fail(EconomyResultMessage.INVALID_CURRENCY);
        }
        if (!currency.isPayAllowed()) {
            return EconomyResult.fail(EconomyResultMessage.EXCHANGE_DISABLED);
        }
        if (actor.equals(target) && !settings.isAllowSelfPay()) {
            return EconomyResult.fail(EconomyResultMessage.SELF_PAY);
        }
        if (gross <= 0D) {
            return EconomyResult.fail(EconomyResultMessage.INVALID_AMOUNT);
        }
        if (gross < currency.minPayAmount()) {
            return EconomyResult.fail(EconomyResultMessage.INVALID_AMOUNT);
        }
        if (gross > currency.maxPayAmount()) {
            return EconomyResult.fail(EconomyResultMessage.INVALID_AMOUNT);
        }
        final EconomyAccount to = getAccount(target);
        if (!to.isPayEnabled()) {
            return EconomyResult.fail(EconomyResultMessage.PAY_DISABLED);
        }
        if (to.isFrozen()) {
            return EconomyResult.fail(EconomyResultMessage.TARGET_FROZEN);
        }
        if (settings.isTrustedModeEnabled() && to.isTrustedOnly() && !to.isTrusted(actor)) {
            return EconomyResult.fail(EconomyResultMessage.NOT_TRUSTED);
        }
        if (!settings.isOfflinePayments() && Bukkit.getPlayer(target) == null) {
            return EconomyResult.fail(EconomyResultMessage.NOT_ONLINE);
        }
        final EconomyAccount from = getAccount(actor);
        if (from.isFrozen()) {
            return EconomyResult.fail(EconomyResultMessage.FROZEN);
        }

        final Player ap = Bukkit.getPlayer(actor);
        final boolean isAdmin = ap.hasPermission(EconomyPerms.COMMAND_ECO_ADMIN);
        if (isAdmin || currency.hasPermission(ap, currency.transferPermission())) {
            return EconomyResult.fail(EconomyResultMessage.NO_PERMISSION);
        }
        final Player tp = Bukkit.getPlayer(target);
        if (isAdmin || currency.hasPermission(tp, currency.receivePermission())) {
            return EconomyResult.fail(EconomyResultMessage.NO_PERMISSION);
        }
        if (settings.payDailyLimit() >= 0D
                && from.dailyTotal("PAY", currency.id()) + gross > settings.payDailyLimit()) {
            return EconomyResult.fail(EconomyResultMessage.DAILY_LIMIT_EXCEEDED);
        }
        if (settings.payDailyCount() >= 0
                && from.dailyCount("PAY", currency.id()) + 1 > settings.payDailyCount()) {
            return EconomyResult.fail(EconomyResultMessage.DAILY_LIMIT_EXCEEDED);
        }

        final double tax = bypassFees ? 0D : Utils.round2(gross * payTaxPercent(currency) / 100D);
        final double fees = bypassFees ? 0D : fee(gross, payFeePercent(currency), payFeeFixed(currency));
        final double totalDebit = Utils.round2(gross + fees + tax);
        final double net = Utils.round2(gross);
        if (totalDebit <= 0D || net < 0D) {
            return EconomyResult.fail(EconomyResultMessage.INVALID_AMOUNT);
        }
        if (from.getBalance(currency.id()) + 1e-9 < totalDebit) {
            return EconomyResult.fail(EconomyResultMessage.INSUFFICIENT_FUNDS);
        }
        if (to.getBalance(currency.id()) + net > currency.maxBalance()) {
            return EconomyResult.fail(EconomyResultMessage.LIMIT_EXCEEDED);
        }

        if (needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationPending p = module.confirmationService().createTransferPlayer(actor, to.ownerId(),
                    currency,
                    gross,
                    fees,
                    tax, net, () -> {
                        executePay(actor, target, from, to, totalDebit, currency, gross, fees, tax, net);
                    });
            return EconomyResult.confirm(EconomyResultMessage.APPROVAL_PENDING, p);
        }
        return executePay(actor, target, from, to, totalDebit, currency, gross, fees, tax, net);
    }

    private synchronized EconomyResult executePay(final UUID actor, final UUID target, final EconomyAccount from,
            final EconomyAccount to,
            final double totalDebit, final Currency currency,
            final double gross,
            final double fees, final double tax, final double net) {
        if (!from.withdraw(currency.id(), totalDebit, currency).success) {
            return EconomyResult.fail(EconomyResultMessage.INSUFFICIENT_FUNDS);
        }
        if (!to.deposit(currency.id(), net, currency).success) {
            from.deposit(currency.id(), totalDebit, currency);
            return EconomyResult.fail(EconomyResultMessage.LIMIT_EXCEEDED);
        }
        from.recordDaily(TransactionType.PAY, currency.id(), gross);
        routeToTreasury(currency, Utils.round2(fees + tax), "pay:" + from.ownerName() + "->" + to.ownerName());
        final String txId = record(TransactionType.PAY, actor.toString(), from.ownerName(), actor.toString(),
                target.toString(), currency, gross, fees, tax, net, "OK", "pay");
        persistAccount(from);
        persistAccount(to);
        return EconomyResult.ok(gross, fees, tax, net, txId);
    }

    public synchronized OperationResult adminGive(final UUID actor, final UUID target, final Currency currency,
            final double amount,
            final String reason) {
        if (amount <= 0D) {
            return OperationResult.fail("AMOUNT");
        }
        final EconomyAccount to = getAccount(target);
        if (!to.deposit(currency.id(), amount, currency).success) {
            return OperationResult.fail("LIMIT");
        }
        final String actorId = actor == null ? "CONSOLE" : actor.toString();
        final String actorName = actor == null ? "CONSOLE" : Utils.nameOf(actor);
        final String txId = record(TransactionType.ADMIN_GIVE, actorId, actorName, "SERVER", target.toString(),
                currency, amount, 0, 0, amount, "OK", reason);
        persistAccount(to);
        return OperationResult.ok(amount, 0, 0, amount, txId);
    }

    public synchronized OperationResult adminTake(final UUID actor, final UUID target, final Currency currency,
            final double amount,
            final String reason) {
        if (amount <= 0D) {
            return OperationResult.fail("AMOUNT");
        }
        final EconomyAccount to = getAccount(target);
        if (!to.withdraw(currency.id(), amount, currency).success) {
            return OperationResult.fail("FUNDS");
        }
        final String actorId = actor == null ? "CONSOLE" : actor.toString();
        final String actorName = actor == null ? "CONSOLE" : Utils.nameOf(actor);
        final String txId = record(TransactionType.ADMIN_TAKE, actorId, actorName, target.toString(), "SERVER",
                currency, amount, 0, 0, amount, "OK", reason);
        persistAccount(to);
        return OperationResult.ok(amount, 0, 0, amount, txId);
    }

    public synchronized OperationResult adminSet(final UUID actor, final UUID target, final Currency currency,
            final double amount,
            final String reason) {
        if (amount < currency.minBalance() || amount > currency.maxBalance()) {
            return OperationResult.fail("LIMIT");
        }
        final EconomyAccount to = getAccount(target);
        final double old = to.getBalance(currency.id());
        to.setBalance(currency.id(), currency.normalize(amount));
        final String actorId = actor == null ? "CONSOLE" : actor.toString();
        final String actorName = actor == null ? "CONSOLE" : Utils.nameOf(actor);
        final String txId = record(TransactionType.ADMIN_SET, actorId, actorName, target.toString(),
                target.toString(), currency, Math.abs(amount - old), 0, 0, amount, "OK", reason);
        persistAccount(to);
        return OperationResult.ok(Math.abs(amount - old), 0, 0, amount, txId);
    }

    public synchronized OperationResult exchange(final UUID actor, final Currency fromCur, final Currency toCur,
            final double gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (fromCur.id().equals(toCur.id())) {
            return OperationResult.fail("SAME");
        }
        if (gross <= 0D) {
            return OperationResult.fail("AMOUNT");
        }
        if (!fromCur.isUsable() || !toCur.isUsable()) {
            return OperationResult.fail("EXCHANGE_DISABLED");
        }
        if (!fromCur.isExchangeAllowed() || !toCur.isExchangeAllowed()) {
            return OperationResult.fail("EXCHANGE_DISABLED");
        }
        final double min = Math.max(settings.exchangeMinAmount(), Math.max(fromCur.minExchangeAmount(), 0D));
        if (gross < min) {
            return OperationResult.fail("AMOUNT");
        }
        double max = settings.exchangeMaxAmount();
        if (fromCur.maxExchangeAmount() >= 0D) {
            max = max < 0D ? fromCur.maxExchangeAmount() : Math.min(max, fromCur.maxExchangeAmount());
        }
        if (max >= 0D && gross > max) {
            return OperationResult.fail("LIMIT");
        }
        final EconomyAccount acc = getAccount(actor);
        if (acc.isFrozen()) {
            return OperationResult.fail("FROZEN");
        }
        final double feeAmt = bypassFees ? 0D : fee(gross, exFeePercent(fromCur), 0D);
        final double debit = Utils.round2(gross + feeAmt);
        final double rate = fromCur.exchangeRate() / Math.max(0.0000001D, toCur.exchangeRate());
        final double raw = gross * rate;
        final double spreadAmount = bypassFees ? 0D
                : Utils.round2(raw * Math.max(0D, toCur.exchangeSpreadPercent()) / 100D);
        final double netTo = toCur.normalize(Math.max(0D, raw - spreadAmount));
        if (netTo <= 0D) {
            return OperationResult.fail("AMOUNT");
        }
        if (settings.exchangeDailyLimit() >= 0D
                && acc.dailyTotal("EXCHANGE", fromCur.id()) + gross > settings.exchangeDailyLimit()) {
            return OperationResult.fail("DAILY_LIMIT");
        }
        if (acc.getBalance(fromCur.id()) + 1e-9 < debit) {
            return OperationResult.fail("FUNDS");
        }
        if (acc.getBalance(toCur.id()) + netTo > toCur.maxBalance()) {
            return OperationResult.fail("LIMIT");
        }
        if (needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationPending p = module.confirmationService().createExchange(actor,
                    toCur, fromCur,
                    gross,
                    feeAmt, 0, netTo, spreadAmount, rate, () -> {
                        executeExchange(actor, fromCur, toCur, gross, feeAmt, spreadAmount, netTo, rate);
                    });
            return OperationResult.confirm(p);
        }
        return executeExchange(actor, fromCur, toCur, gross, feeAmt, spreadAmount, netTo, rate);
    }

    private synchronized OperationResult executeExchange(final UUID actor, final Currency fromCur, final Currency toCur,
            final double gross,
            final double feeAmt, final double spreadAmount, final double netTo, final double rate) {
        final EconomyAccount acc = getAccount(actor);
        final double debit = Utils.round2(gross + feeAmt);
        if (!acc.withdraw(fromCur.id(), debit, fromCur).success) {
            return OperationResult.fail("FUNDS");
        }
        if (!acc.deposit(toCur.id(), netTo, toCur).success) {
            acc.deposit(fromCur.id(), debit, fromCur);
            return OperationResult.fail("LIMIT");
        }
        acc.recordDaily("EXCHANGE", fromCur.id(), gross);
        routeToTreasury(fromCur, feeAmt, "exchange_fee:" + acc.ownerName());
        if (spreadAmount > 0D) {
            routeToTreasury(toCur, spreadAmount, "exchange_spread:" + acc.ownerName());
        }
        final String details = "to=" + toCur.id() + ";rate=" + String.format(java.util.Locale.US, "%.6f", rate)
                + ";spread=" + spreadAmount + ";net=" + netTo + ";debit=" + debit;
        final String txId = record(TransactionType.EXCHANGE, actor.toString(), acc.ownerName(), actor.toString(),
                actor.toString(), fromCur, gross, feeAmt, 0, netTo, "OK", details);
        persistAccount(acc);
        return OperationResult.ok(gross, feeAmt, 0, netTo, spreadAmount, rate, txId);
    }

    public synchronized OperationResult withdrawToItem(final UUID actor, final Currency currency, final double amount,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (currency == null || !currency.isUsable()) {
            return OperationResult.fail("UNKNOWN_CURRENCY");
        }
        if (!currency.isItemWithdrawAllowed()) {
            return OperationResult.fail("EXCHANGE_DISABLED");
        }
        if (amount <= 0D) {
            return OperationResult.fail("AMOUNT");
        }
        final double min = Math.max(settings.withdrawMinAmount(),
                currency.minWithdrawAmount() < 0 ? Double.NEGATIVE_INFINITY : currency.minWithdrawAmount());
        if (amount < min) {
            return OperationResult.fail("AMOUNT");
        }
        double max = settings.withdrawMaxAmount();
        if (currency.maxWithdrawAmount() >= 0D) {
            max = max < 0D ? currency.maxWithdrawAmount() : Math.min(max, currency.maxWithdrawAmount());
        }
        if (max >= 0D && amount > max) {
            return OperationResult.fail("LIMIT");
        }
        final EconomyAccount acc = getAccount(actor);
        if (acc.isFrozen()) {
            return OperationResult.fail("FROZEN");
        }
        final double feeAmt = bypassFees ? 0D : fee(amount, withdrawItemFeePercent(currency), 0D);
        final double total = Utils.round2(amount + feeAmt);
        if (acc.getBalance(currency.id()) + 1e-9 < total) {
            return OperationResult.fail("FUNDS");
        }
        if (needsConfirm(actor, amount, bypassConfirm)) {
            final ConfirmationPending p = module.confirmationService().createItemWithdraw(actor, currency,
                    amount, feeAmt, 0d, amount, () -> executeWithdrawToItem(actor, currency, amount, feeAmt));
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
        final double total = Utils.round2(amount + feeAmt);
        if (!acc.withdraw(currency.id(), total, currency).success) {
            return OperationResult.fail("FUNDS");
        }
        player.getInventory().addItem(new ItemCurrency(currency, amount).toItem());

        routeToTreasury(currency, feeAmt, "item_withdraw:" + acc.ownerName());
        final String txId = record(TransactionType.ITEM_WITHDRAW, actor.toString(), acc.ownerName(),
                actor.toString(),
                "ITEM", currency, amount, feeAmt, 0, amount, "OK", "item withdraw");
        persistAccount(acc);
        return OperationResult.ok(amount, feeAmt, 0, amount, txId);
    }

    public synchronized void depositRaw(final UUID target, final Currency currency, final double amount,
            final TransactionType type,
            final String reason) {
        if (amount <= 0D || currency == null || target == null) {
            return;
        }
        final EconomyAccount acc = getAccount(target);
        if (acc.deposit(currency.id(), amount, currency).success) {
            record(type, "SYSTEM", "SYSTEM", "SYSTEM", target.toString(), currency, amount, 0, 0, amount, "OK", reason);
            persistAccount(acc);
        }
    }

    public synchronized boolean withdrawRaw(final UUID target, final Currency currency, final double amount,
            final TransactionType type,
            final String reason) {
        if (amount <= 0D || currency == null || target == null) {
            return false;
        }
        final EconomyAccount acc = getAccount(target);
        if (!acc.withdraw(currency.id(), amount, currency).success) {
            return false;
        }
        record(type, target.toString(), acc.ownerName(), target.toString(), "SYSTEM", currency, amount, 0, 0, amount,
                "OK", reason);
        persistAccount(acc);
        return true;
    }

    public synchronized void processSalaries() {
        if (!settings.isSalaryEnabled()) {
            return;
        }
        final Currency c = resolveCurrency(settings.salaryCurrency());
        if (c == null) {
            return;
        }
        for (final Player p : Bukkit.getOnlinePlayers()) {
            double amount = 0D;
            for (final org.bukkit.permissions.PermissionAttachmentInfo pai : p.getEffectivePermissions()) {
                if (!pai.getValue()) {
                    continue;
                }
                final String perm = pai.getPermission();
                if (perm.startsWith("sunlight.economy.salary.")) {
                    try {
                        amount = Math.max(amount,
                                Double.parseDouble(perm.substring("sunlight.economy.salary.".length())));
                    } catch (final Exception ignored) {
                    }
                }
            }
            if (amount > 0D) {
                depositRaw(p.getUniqueId(), c, amount, TransactionType.OTHER, "salary");
            }
        }
    }

    public synchronized void tryDailyReward(final Player player) {
        if (!settings.isDailyRewardEnabled()) {
            return;
        }
        final Currency c = resolveCurrency(settings.dailyRewardCurrency());
        if (c == null || settings.dailyRewardAmount() <= 0D) {
            return;
        }
        final long last = lastDailyReward.getOrDefault(player.getUniqueId(), 0L);
        final long now = System.currentTimeMillis();
        if (now - last < 20L * 60L * 60L * 1000L) {
            return;
        }
        lastDailyReward.put(player.getUniqueId(), now);
        depositRaw(player.getUniqueId(), c, settings.dailyRewardAmount(), TransactionType.OTHER, "daily reward");
        player.sendMessage("§aDaily reward: §f" + c.format(settings.dailyRewardAmount()));
    }

    public void rebuildBaltop() {
        final Map<String, List<Map.Entry<UUID, Double>>> next = new HashMap<>();
        for (final Currency currency : dataManager.getCurrencies().values()) {
            if (!currency.isLeaderboardEnabled() || !currency.isUsable()) {
                continue;
            }
            List<Map.Entry<UUID, Double>> list = new ArrayList<>();
            for (final EconomyAccount account : dataManager.getAccounts().values()) {
                if (account.isBaltopHidden()) {
                    continue;
                }
                if (settings.baltopExcluded().contains(account.ownerName().toLowerCase(Locale.ROOT))) {
                    continue;
                }
                final double bal = account.getBalance(currency.id());
                if (bal <= 0D) {
                    continue;
                }
                list.add(Map.entry(account.ownerId(), bal));
            }
            list.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
            if (list.size() > Math.max(1, settings.baltopSize())) {
                list = new ArrayList<>(list.subList(0, Math.max(1, settings.baltopSize())));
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
        for (final Currency c : dataManager.getCurrencies().values()) {
            totals.put(c.id(), 0D);
        }
        for (final EconomyAccount a : dataManager.getAccounts().values()) {
            for (final Map.Entry<String, Double> e : a.balances().entrySet()) {
                totals.merge(e.getKey(), e.getValue() == null ? 0D : e.getValue(), Double::sum);
            }
        }
        for (final BankAccount b : dataManager.getBanks().values()) {
            for (final Map.Entry<String, Double> e : b.balances().entrySet()) {
                totals.merge(e.getKey(), e.getValue() == null ? 0D : e.getValue(), Double::sum);
            }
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
                if (v < c.minBalance() || v > c.maxBalance()) {
                    issues.add("Account " + a.ownerName() + " balance out of bounds for " + c.id() + ": " + v);
                }
                if (Double.isNaN(v) || Double.isInfinite(v)) {
                    issues.add("Account " + a.ownerName() + " has invalid balance for " + c.id());
                }
            }
        }
        for (final BankAccount b : dataManager.getBanks().values()) {
            if (!b.members().containsKey(b.ownerId())) {
                issues.add("Bank " + b.id() + " missing owner member entry");
            }
            for (final Map.Entry<String, Double> e : b.balances().entrySet()) {
                final Currency c = dataManager.getCurrency(e.getKey());
                if (c == null) {
                    issues.add("Bank " + b.id() + " has unknown currency " + e.getKey());
                    continue;
                }
                final double v = e.getValue() == null ? 0D : e.getValue();
                if (v < 0D || Double.isNaN(v) || Double.isInfinite(v)) {
                    issues.add("Bank " + b.id() + " invalid balance for " + c.id());
                }
            }
        }
        if (issues.isEmpty()) {
            issues.add("No issues found.");
        }
        return issues;
    }

    public void persistAccount(final EconomyAccount account) {
        if (account != null) {
            dataManager.saveAccount(account);
        }
    }

    public void saveDirty() {
        try {
            CompletableFuture.allOf(
                    dataManager.saveAccounts(true),
                    dataManager.saveBanks(true)).join();
        } catch (final Exception ex) {
            module.plugin().warn("[Economy] Failed to save dirty data: " + ex.getMessage());
        }
    }

    public void saveAll() {
        try {
            CompletableFuture.allOf(
                    dataManager.saveCurrencies(),
                    dataManager.saveAccounts(false),
                    dataManager.saveBanks(false)).join();
        } catch (final Exception ex) {
            module.plugin().warn("[Economy] Failed to save all data: " + ex.getMessage());
        }
    }
}
