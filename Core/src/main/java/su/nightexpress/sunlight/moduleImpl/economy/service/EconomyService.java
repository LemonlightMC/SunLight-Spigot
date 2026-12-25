package su.nightexpress.sunlight.moduleImpl.economy.service;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomySettings;
import su.nightexpress.sunlight.moduleImpl.economy.data.EconomyDataManager;
import su.nightexpress.sunlight.moduleImpl.economy.event.AbstractEconomyTransactionEvent;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyAdminEvent;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyDepositEvent;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyExchangeEvent;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyItemWithdrawEvent;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyPayEvent;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyWithdrawEvent;
import su.nightexpress.sunlight.moduleImpl.economy.impl.*;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultAdminTransfer;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultExchange;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultItemWithdraw;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultTransferPlayer;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationExchangePending;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationItemWithdrawPending;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationPending;
import su.nightexpress.sunlight.utils.Utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class EconomyService {

    private final EconomyModule module;
    private final EconomySettings settings;
    private final EconomyDataManager dataManager;

    private BankAccount treasuryBank;
    private final Map<String, List<Map.Entry<UUID, Double>>> baltopCache = new ConcurrentHashMap<>();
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

    public synchronized PlayerAccount getAccount(final UUID id) {
        final OfflinePlayer off = Bukkit.getOfflinePlayer(id);
        final String name = off.getName() != null ? off.getName() : "Unknown";
        final PlayerAccount acc = module.dataManager().getOrCreateAccount(id, name);
        if (off.getName() != null && !off.getName().equals(acc.name())) {
            acc.setName(off.getName());
            acc.markDirty();
        }
        return acc;
    }

    public synchronized UUID resolvePlayerId(final String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        final Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online.getUniqueId();
        }
        for (final PlayerAccount acc : dataManager.getAccounts().values()) {
            final String ownerName = acc.name();
            if (ownerName != null && ownerName.equalsIgnoreCase(name)) {
                return acc.id();
            }
        }
        final OfflinePlayer off = Bukkit.getOfflinePlayer(name);
        if (off != null && (off.hasPlayedBefore() || off.isOnline()) && off.getUniqueId() != null) {
            return off.getUniqueId();
        }
        return null;
    }

    public PayRequest createPayRequest(final UUID from, final String fromName, final UUID to, final String toName,
            final Currency currency, final double amount) {
        final PayRequest req = new PayRequest(from, fromName, to, toName, currency, amount, 15 * 60 * 1000L);
        payRequests.compute(to, (u, requests) -> {
            if (requests == null) {
                requests = Collections.synchronizedList(new ArrayList<>());
            } else if (requests.isEmpty()) {
                return null;
            } else {
                requests.removeIf(PayRequest::isExpired);
            }
            requests.add(req);
            return requests;
        });
        return req;
    }

    public PayRequest getPayRequestFrom(final UUID to, final UUID from) {
        final List<PayRequest> requests = payRequests.getOrDefault(to, null);
        if (requests == null || requests.isEmpty()) {
            return null;
        }
        for (final PayRequest req : requests) {
            if (req.from().equals(from)) {
                return req;
            }
        }
        return null;
    }

    public boolean removePayRequest(final UUID to, final PayRequest request) {
        final List<PayRequest> requests = payRequests.getOrDefault(to, null);
        if (requests == null || requests.isEmpty()) {
            return false;
        }
        synchronized (requests) {
            return requests.remove(request);
        }
    }

    public List<PayRequest> getPayRequests(final UUID to) {
        return payRequests.getOrDefault(to, null);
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

    public void routeToTreasury(final Currency currency, final double amount, final String reason) {
        if (!settings.isTreasuryEnabled() || amount <= 0D) {
            return;
        }
        final BankAccount treasury = getOrCreateTreasury();
        treasury.setBalance(currency, Utils.round2(treasury.getBalance(currency) + amount));
        treasury.addAudit("treasury +" + currency.format(amount) + " reason=" + reason, settings.bankAuditCap());
        treasury.markDirty();
        module.bankService().persistBank(treasury);
    }

    public BankAccount getOrCreateTreasury() {
        if (treasuryBank != null) {
            return treasuryBank;
        }
        treasuryBank = new BankAccount(EconomyModule.TREASURY_BANK, settings.treasuryBankName(),
                EconomyModule.TREASURY_BANK, "Treasury", BankAccount.Type.GOVERNMENT);
        treasuryBank.markDirty();
        dataManager.getBanks().put(EconomyModule.TREASURY_BANK, treasuryBank);
        dataManager.saveBank(treasuryBank);
        return treasuryBank;
    }

    public synchronized EconomyResultTransferPlayer pay(final UUID actor,
            final String actorName, final UUID target, final String targetName,
            final Currency currency,
            final double gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, actor,
                    actorName,
                    target,
                    targetName,
                    currency,
                    gross);
        }
        if (!currency.isPayAllowed()) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_PAY_DISABLED, actor, actorName, target,
                    targetName,
                    currency, gross);
        }
        if (actor.equals(target) && !settings.isAllowSelfPay()) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_SELF_PAY, actor, actorName, target,
                    targetName, currency, gross);
        }
        if (gross <= 0D || gross < currency.minPayAmount() || gross > currency.maxPayAmount()) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName, target,
                    targetName,
                    currency,
                    gross);
        }
        final PlayerAccount to = getAccount(target);
        if (!to.isPayEnabled()) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_PAY_DISABLED, actor, actorName, target,
                    targetName, currency, gross);
        }
        if (to.isFrozen()) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_FROZEN, actor, actorName, target,
                    targetName, currency, gross);
        }
        if (settings.isTrustedModeEnabled() && to.isTrustedOnly() && !to.isTrusted(actor)) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_NOT_TRUSTED, actor, actorName, target,
                    targetName, currency, gross);
        }
        if (!settings.isOfflinePayments() && Bukkit.getPlayer(target) == null) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_TARGET_NOT_FOUND, actor, actorName, target,
                    targetName,
                    currency,
                    gross);
        }
        final PlayerAccount from = getAccount(actor);
        if (from.isFrozen()) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_FROZEN, actor, actorName, target,
                    targetName, currency, gross);
        }

        final Player ap = Bukkit.getPlayer(actor);
        final boolean isAdmin = ap != null && ap.hasPermission(EconomyPerms.COMMAND_ECO_ADMIN);
        if (!isAdmin && ap != null && !currency.hasPermission(ap, currency.transferPermission())) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_NO_PERMISSION, actor, actorName, target,
                    targetName,
                    currency,
                    gross);
        }
        final Player tp = Bukkit.getPlayer(target);
        if (!isAdmin && tp != null && !currency.hasPermission(tp, currency.receivePermission())) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_NO_PERMISSION, actor, actorName, target,
                    targetName,
                    currency,
                    gross);
        }
        if (settings.payDailyLimit() >= 0D
                && from.dailyTotal(TransactionType.PAY, currency.id()) + gross > settings.payDailyLimit()) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_DAILY_LIMIT, actor, actorName, target,
                    targetName,
                    currency,
                    gross);
        }
        if (settings.payDailyCount() >= 0
                && from.dailyCount(TransactionType.PAY, currency.id()) + 1 > settings.payDailyCount()) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_DAILY_LIMIT, actor, actorName, target,
                    targetName,
                    currency,
                    gross);
        }

        final double tax = bypassFees ? 0D : Utils.round2(gross * currency.payTaxPercent() / 100D);
        final double fees = bypassFees ? 0D : fee(gross, currency.payFeePercent(), currency.payFeeFixed());
        final double totalDebit = Utils.round2(gross + fees + tax);
        final double net = Utils.round2(gross);
        if (totalDebit <= 0D || net < 0D) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName, target,
                    targetName, currency,
                    gross, fees, tax, net);
        }
        if (from.getBalance(currency) + 1e-9 < totalDebit) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor, actorName, target,
                    targetName, currency,
                    gross, fees, tax, net);
        }
        if (to.getBalance(currency) + net > currency.maxBalance()) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_MAX_BALANCE, actor, actorName, target,
                    targetName, currency,
                    gross, fees, tax, net);
        }

        if (needsConfirm(actor, gross, bypassConfirm)) {
            final ConfirmationPending p = module.confirmationService().createTransferPlayer(from, to,
                    currency,
                    gross,
                    fees,
                    tax, net, () -> {
                        executePay(from, to, totalDebit, currency, gross, fees, tax, net);
                    });
            return EconomyResultTransferPlayer.confirmation(p, to);
        }
        return executePay(from, to, totalDebit, currency, gross, fees, tax, net);
    }

    private synchronized EconomyResultTransferPlayer executePay(final PlayerAccount from,
            final PlayerAccount to,
            final double totalDebit, final Currency currency,
            final double gross,
            final double fees, final double tax, final double net) {
        if (!callEvent(
                new EconomyPayEvent(from.id(), from.name(), to.id(), to.name(), currency, gross, fees, tax, net))) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED, from, to, currency,
                    gross, fees, tax, net);
        }
        EconomyResult<?> result = from.withdraw(currency, totalDebit, true);
        if (!result.success) {
            return EconomyResultTransferPlayer.failed(result.messageKey, from, to, currency,
                    gross, fees, tax, net);
        }
        result = to.deposit(currency, net);
        if (!result.success) {
            final EconomyResult<?> rollback = from.deposit(currency, totalDebit);
            if (!rollback.success) {
                module.plugin().warn("[Economy] Pay rollback failed for " + from.name() + " amount " + totalDebit
                        + " currency " + currency.id() + ": " + rollback.messageKey);
            }
            return EconomyResultTransferPlayer.failed(result.messageKey, from, to, currency,
                    gross, fees, tax, net);
        }
        from.recordDaily(TransactionType.PAY, currency.id(), gross);
        persistAccount(from);
        persistAccount(to);

        routeToTreasury(currency, Utils.round2(fees + tax), "pay:" + from.name() + "->" + to.name());
        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.PAY, from, to, currency, gross,
                fees, tax, net, "pay");
        return EconomyResultTransferPlayer.success(EconomyLang.PAY_SENT, from, to,
                currency, gross, fees, tax,
                net).withTransactionId(txId);
    }

    public synchronized EconomyResultAdminTransfer adminGive(final UUID target, final String targetName,
            final Currency currency,
            final double amount,
            final String reason) {
        if (amount <= 0D) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_INVALID_AMOUNT, TransactionType.ADMIN_GIVE,
                    target, targetName,
                    currency,
                    amount);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.ADMIN_GIVE,
                    target, targetName,
                    currency,
                    amount);
        }

        final PlayerAccount to = getAccount(target);
        if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_GIVE,
                EconomyModule.TREASURY_BANK, "SERVER", to.id(), to.name(), currency, amount, amount, reason))) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                    TransactionType.ADMIN_GIVE, target, targetName, currency, amount);
        }
        final EconomyResult<?> result = to.deposit(currency, amount);
        if (!result.success) {
            return EconomyResultAdminTransfer.failed(result.messageKey,
                    TransactionType.ADMIN_GIVE, target, targetName, currency, amount);
        }
        persistAccount(to);

        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.ADMIN_GIVE,
                EconomyModule.TREASURY_BANK, "SERVER",
                to.id(), to.name(),
                currency, amount, 0d, 0d, amount, reason);
        return EconomyResultAdminTransfer.success(EconomyLang.ADMIN_GIVE,
                TransactionType.ADMIN_GIVE,
                to.id(), to.name(), currency, amount).withTransactionId(txId);
    }

    public synchronized EconomyResultAdminTransfer adminTake(final UUID target, final String targetName,
            final Currency currency,
            final double amount,
            final String reason) {
        if (amount <= 0D) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_INVALID_AMOUNT, TransactionType.ADMIN_TAKE,
                    target, targetName,
                    currency,
                    amount);
        }
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.ADMIN_TAKE,
                    target, targetName,
                    currency,
                    amount);
        }

        final PlayerAccount to = getAccount(target);
        if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_TAKE,
                EconomyModule.TREASURY_BANK, "SERVER", to.id(), to.name(), currency, amount, amount, reason))) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                    TransactionType.ADMIN_TAKE, target, targetName, currency, amount);
        }
        final EconomyResult<?> result = to.withdraw(currency, amount, false);
        if (!result.success) {
            return EconomyResultAdminTransfer.failed(result.messageKey,
                    TransactionType.ADMIN_TAKE, target, targetName, currency, amount);
        }
        persistAccount(to);

        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.ADMIN_TAKE,
                EconomyModule.TREASURY_BANK, "SERVER",
                to.id(), to.name(),
                currency, amount, 0d, 0d, amount, reason);
        return EconomyResultAdminTransfer.success(EconomyLang.ADMIN_TAKE,
                TransactionType.ADMIN_TAKE,
                to.id(), to.name(), currency, amount).withTransactionId(txId);
    }

    public synchronized EconomyResultAdminTransfer adminSet(final UUID target, final String targetName,
            final Currency currency,
            final double amount,
            final String reason) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.ADMIN_SET,
                    target, targetName,
                    currency,
                    amount);
        }
        if (amount < currency.minBalance()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_MIN_BALANCE, TransactionType.ADMIN_SET,
                    target, targetName,
                    currency,
                    amount);
        }
        if (amount > currency.maxBalance()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_MAX_BALANCE, TransactionType.ADMIN_SET,
                    target, targetName,
                    currency,
                    amount);
        }

        final PlayerAccount to = getAccount(target);
        final double net = Math.abs(amount - to.getBalance(currency));
        if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_SET,
                EconomyModule.TREASURY_BANK, "SERVER", to.id(), to.name(), currency, amount, net, reason))) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                    TransactionType.ADMIN_SET, target, targetName, currency, amount);
        }
        to.setBalance(currency, currency.normalize(amount));
        persistAccount(to);

        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.ADMIN_SET,
                EconomyModule.TREASURY_BANK, "SERVER",
                to.id(), to.name(),
                currency, amount, 0d, 0d, net, reason);
        return EconomyResultAdminTransfer.success(EconomyLang.ADMIN_SET,
                TransactionType.ADMIN_SET,
                to.id(), to.name(), currency, net).withTransactionId(txId);
    }

    public synchronized EconomyResultAdminTransfer adminReset(final UUID target, final String targetName,
            final Currency currency,
            final String reason) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.ADMIN_RESET,
                    target, targetName,
                    currency,
                    currency.startBalance());
        }

        final PlayerAccount to = getAccount(target);
        final double net = Math.abs(currency.startBalance() - to.getBalance(currency));
        if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_RESET,
                EconomyModule.TREASURY_BANK, "SERVER", to.id(), to.name(), currency,
                currency.startBalance(), net, reason))) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                    TransactionType.ADMIN_RESET, target, targetName, currency, currency.startBalance());
        }
        to.setBalance(currency, currency.startBalance());
        persistAccount(to);

        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.ADMIN_RESET,
                EconomyModule.TREASURY_BANK, "SERVER",
                to.id(), to.name(),
                currency, currency.startBalance(), 0d, 0d, net, reason);
        return EconomyResultAdminTransfer.success(EconomyLang.ECO_RESET,
                TransactionType.ADMIN_RESET,
                to.id(), to.name(), currency, net).withTransactionId(txId);
    }

    public synchronized EconomyResultAdminTransfer adminResetAll(final UUID target, final String targetName,
            final String reason) {
        final PlayerAccount to = getAccount(target);
        UUID txId = null;
        double totalNet = 0;
        for (final Currency currency : module.dataManager().getCurrencies().values()) {
            final double net = Math.abs(currency.startBalance() - to.getBalance(currency));
            if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_RESET,
                    EconomyModule.TREASURY_BANK, "SERVER", to.id(), to.name(), currency,
                    currency.startBalance(), net, reason))) {
                continue;
            }
            totalNet += net;
            to.setBalance(currency, currency.startBalance());

            txId = module.transactionLogger().recordSuccess(TransactionType.ADMIN_RESET,
                    EconomyModule.TREASURY_BANK, "SERVER",
                    to.id(), to.name(),
                    currency, currency.startBalance(), 0d, 0d, net, reason);
        }
        persistAccount(to);

        return EconomyResultAdminTransfer.success(EconomyLang.ECO_RESET_ALL,
                TransactionType.ADMIN_RESET,
                to.id(), to.name(), null, totalNet).withTransactionId(txId);
    }

    public synchronized EconomyResultExchange exchange(final UUID actor, final String actorName,
            final Currency fromCurrency,
            final Currency toCurrency,
            double gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (gross <= 0D) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_INVALID_AMOUNT, actor,
                    actorName,
                    fromCurrency, toCurrency, gross);
        }
        if (fromCurrency == null || toCurrency == null || !fromCurrency.isUsable() || !toCurrency.isUsable()) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, actor,
                    actorName,
                    fromCurrency, toCurrency, gross);
        }
        if (fromCurrency.id().equals(toCurrency.id())) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_SAME_CURRENCY, actor,
                    actorName,
                    fromCurrency, toCurrency, gross);
        }

        if (!fromCurrency.isExchangeAllowed() || !toCurrency.isExchangeAllowed()) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_EXCHANGE_DISABLED, actor,
                    actorName,
                    fromCurrency, toCurrency, gross);
        }

        if (gross < fromCurrency.minExchangeAmount()) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_INVALID_AMOUNT, actor,
                    actorName,
                    fromCurrency, toCurrency, gross);
        }
        gross = toCurrency.normalizeMaxExchangeAmount(gross);

        final PlayerAccount account = getAccount(actor);
        if (account.isFrozen()) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_FROZEN, actor,
                    actorName,
                    fromCurrency, toCurrency, gross);
        }

        final double feeAmt = bypassFees ? 0D : fee(gross, fromCurrency.exchangeFeePercent(), 0D);
        final double debit = Utils.round2(gross + feeAmt);
        final double rate = fromCurrency.exchangeRate() / Math.max(0.0000001D, toCurrency.exchangeRate());
        final double raw = gross * rate;
        final double spreadAmount = bypassFees ? 0D
                : Utils.round2(raw * Math.max(0D, toCurrency.exchangeSpreadPercent()) / 100D);
        final double netTo = toCurrency.normalize(Math.max(0D, raw - spreadAmount));
        if (netTo <= 0D) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_INVALID_AMOUNT, account,
                    fromCurrency, toCurrency, gross, feeAmt, 0D, netTo, spreadAmount, rate);
        }

        if (settings.exchangeDailyLimit() >= 0D
                && account.dailyTotal(TransactionType.EXCHANGE, fromCurrency.id()) + gross > settings
                        .exchangeDailyLimit()) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_DAILY_LIMIT, account,
                    fromCurrency, toCurrency, gross, feeAmt, 0D, netTo, spreadAmount, rate);
        }
        if (account.getBalance(fromCurrency) + 1e-9 < debit) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_INSUFFICIENT_FUNDS, account,
                    fromCurrency, toCurrency, gross, feeAmt, 0D, netTo, spreadAmount, rate);
        }
        if (account.getBalance(toCurrency) + netTo > toCurrency.maxBalance()) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_MAX_BALANCE, account,
                    fromCurrency, toCurrency, gross, feeAmt, 0D, netTo, spreadAmount, rate);
        }
        if (needsConfirm(actor, gross, bypassConfirm)) {
            final double fgross = gross;
            final ConfirmationExchangePending p = module.confirmationService().createExchange(account,
                    fromCurrency, toCurrency,
                    gross,
                    feeAmt, 0, netTo, spreadAmount, rate, () -> {
                        executeExchange(account, fromCurrency, toCurrency,
                                fgross, feeAmt, spreadAmount, netTo,
                                rate);
                    });
            return EconomyResultExchange.confirmation(p);
        }
        return executeExchange(account, fromCurrency, toCurrency, gross, feeAmt, spreadAmount, netTo, rate);
    }

    private synchronized EconomyResultExchange executeExchange(final PlayerAccount account,
            final Currency fromCurrency,
            final Currency toCurrency,
            final double gross,
            final double feeAmt, final double spreadAmount, final double netTo, final double rate) {
        final double debit = Utils.round2(gross + feeAmt);

        if (!callEvent(new EconomyExchangeEvent(account.id(), account.name(),
                fromCurrency, toCurrency, gross, feeAmt, spreadAmount, netTo, rate))) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                    account,
                    fromCurrency, toCurrency, gross, feeAmt, 0D, netTo, spreadAmount, rate);
        }
        EconomyResult<?> result = account.withdraw(fromCurrency, debit, true);
        if (!result.success) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_INSUFFICIENT_FUNDS,
                    account,
                    fromCurrency, toCurrency, gross, feeAmt, 0D, netTo, spreadAmount, rate);
        }
        result = account.deposit(toCurrency, netTo);
        if (!result.success) {
            final var failureKey = result.messageKey;
            final EconomyResult<?> rollback = account.deposit(fromCurrency, debit);
            if (!rollback.success) {
                module.plugin().warn("[Economy] Exchange rollback failed for " + account.name()
                        + " debit " + debit + " currency " + fromCurrency.id() + ": " + rollback.messageKey);
            }
            return EconomyResultExchange.failed(failureKey,
                    account,
                    fromCurrency,
                    toCurrency,
                    gross, feeAmt, 0D, netTo, spreadAmount, rate);
        }
        persistAccount(account);

        account.recordDaily(TransactionType.EXCHANGE, fromCurrency.id(), gross);
        routeToTreasury(fromCurrency, feeAmt, "exchange_fee:" + account.name());
        if (spreadAmount > 0D) {
            routeToTreasury(toCurrency, spreadAmount, "exchange_spread:" + account.name());
        }
        final String details = "to=" + toCurrency.id() + ";rate=" + String.format(java.util.Locale.US, "%.6f", rate)
                + ";spread=" + spreadAmount + ";net=" + netTo + ";debit=" + debit;
        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.EXCHANGE, account,
                account, fromCurrency, gross, feeAmt, 0d, netTo, details);
        return EconomyResultExchange.success(EconomyLang.EXCHANGE_DONE,
                account,
                fromCurrency, toCurrency, gross, feeAmt, 0D, netTo, spreadAmount, rate).withTransactionId(txId);
    }

    public synchronized EconomyResultItemWithdraw withdrawToItem(final UUID actor, final String actorName,
            final Currency currency,
            final double amount,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, actor, actorName,
                    currency, amount);
        }
        if (!currency.isItemWithdrawAllowed()) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_EXCHANGE_DISABLED, actor, actorName,
                    currency, amount);
        }
        if (amount <= 0D) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName,
                    currency, amount);
        }
        final double min = Math.max(settings.withdrawMinAmount(),
                currency.minWithdrawAmount() < 0 ? Double.NEGATIVE_INFINITY : currency.minWithdrawAmount());
        if (amount < min) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName,
                    currency, amount);
        }
        double max = settings.withdrawMaxAmount();
        if (currency.maxWithdrawAmount() >= 0D) {
            max = max < 0D ? currency.maxWithdrawAmount() : Math.min(max, currency.maxWithdrawAmount());
        }
        if (max >= 0D && amount > max) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_LIMIT_EXCEEDED, actor, actorName,
                    currency, amount);
        }
        final PlayerAccount account = getAccount(actor);
        if (account.isFrozen()) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_FROZEN, actor, actorName,
                    currency, amount);
        }
        final double feeAmt = bypassFees ? 0D : fee(amount, currency.withdrawItemFeePercent(), 0D);
        final double total = Utils.round2(amount + feeAmt);
        if (account.getBalance(currency) + 1e-9 < total) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor, actorName,
                    currency, amount, feeAmt, 0D, amount);
        }
        if (needsConfirm(actor, amount, bypassConfirm)) {
            final ConfirmationItemWithdrawPending p = module.confirmationService().createItemWithdraw(account, currency,
                    amount, feeAmt, 0d, amount, () -> executeWithdrawToItem(actor,
                            actorName, currency, amount, feeAmt));
            return EconomyResultItemWithdraw.confirmation(p);
        }
        return executeWithdrawToItem(actor, actorName, currency, amount, feeAmt);
    }

    private synchronized EconomyResultItemWithdraw executeWithdrawToItem(final UUID actor, final String actorName,
            final Currency currency,
            final double amount,
            final double feeAmt) {
        final Player player = Bukkit.getPlayer(actor);
        if (player == null) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_TARGET_NOT_FOUND, actor, actorName,
                    currency, amount, feeAmt, 0D, amount);
        }
        final double total = Utils.round2(amount + feeAmt);
        final PlayerAccount account = getAccount(actor);

        if (!callEvent(
                new EconomyItemWithdrawEvent(actor, actorName, currency, amount, feeAmt))) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED, actor, actorName,
                    currency, amount, feeAmt, 0D, amount);
        }
        final EconomyResult<?> result = account.withdraw(currency, total, true);
        if (!result.success) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor, actorName,
                    currency, amount, feeAmt, 0D, amount);
        }
        player.getInventory().addItem(currency.toItemStack(amount));
        persistAccount(account);

        routeToTreasury(currency, feeAmt, "item_withdraw:" + account.name());
        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.ITEM_WITHDRAW, account,
                (PlayerAccount) null,
                currency, amount, feeAmt, 0d,
                amount, "item withdraw");
        return EconomyResultItemWithdraw.success(EconomyLang.ITEM_WITHDRAW, actor,
                actorName,
                currency, amount,
                feeAmt, 0D, amount).withTransactionId(txId);
    }

    /**
     * External (e.g. Vault) deposit into a player wallet. Unlike {@link #adminGive}
     * this
     * honours frozen accounts, fires {@link EconomyDepositEvent}, and logs as the
     * given type.
     */
    public synchronized EconomyResultAdminTransfer externalDeposit(final UUID target, final String targetName,
            final Currency currency, final double amount, final TransactionType type, final String reason) {
        final TransactionType txType = type == null ? TransactionType.DEPOSIT : type;
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, txType,
                    target, targetName, currency, amount);
        }
        if (amount <= 0D || !Double.isFinite(amount)) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_INVALID_AMOUNT, txType,
                    target, targetName, currency, amount);
        }
        final PlayerAccount to = getAccount(target);
        if (to.isFrozen()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_FROZEN, txType,
                    target, targetName, currency, amount);
        }
        if (!callEvent(new EconomyDepositEvent(txType,
                EconomyModule.TREASURY_BANK, "SERVER", to.id(), to.name(), currency, amount, reason))) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED, txType,
                    target, targetName, currency, amount);
        }
        final EconomyResult<?> result = to.deposit(currency, amount);
        if (!result.success) {
            return EconomyResultAdminTransfer.failed(result.messageKey, txType,
                    target, targetName, currency, amount);
        }
        persistAccount(to);
        final UUID txId = module.transactionLogger().recordSuccess(txType,
                EconomyModule.TREASURY_BANK, "SERVER",
                to.id(), to.name(),
                currency, amount, 0D, 0D, amount, reason);
        return EconomyResultAdminTransfer.success(EconomyLang.DEPOSIT_SENT, txType,
                to.id(), to.name(), currency, amount).withTransactionId(txId);
    }

    /**
     * External (e.g. Vault) withdrawal from a player wallet. Honours frozen
     * accounts,
     * fires {@link EconomyWithdrawEvent}, and logs as a {@code WITHDRAW}
     * transaction.
     */
    public synchronized EconomyResultAdminTransfer externalWithdraw(final UUID target, final String targetName,
            final Currency currency, final double amount, final String reason) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.WITHDRAW,
                    target, targetName, currency, amount);
        }
        if (amount <= 0D || !Double.isFinite(amount)) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_INVALID_AMOUNT, TransactionType.WITHDRAW,
                    target, targetName, currency, amount);
        }
        final PlayerAccount from = getAccount(target);
        if (from.isFrozen()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_FROZEN, TransactionType.WITHDRAW,
                    target, targetName, currency, amount);
        }
        if (!callEvent(new EconomyWithdrawEvent(
                from.id(), from.name(), EconomyModule.TREASURY_BANK, "SERVER", currency, amount, reason))) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED, TransactionType.WITHDRAW,
                    target, targetName, currency, amount);
        }
        final EconomyResult<?> result = from.withdraw(currency, amount, false);
        if (!result.success) {
            return EconomyResultAdminTransfer.failed(result.messageKey, TransactionType.WITHDRAW,
                    target, targetName, currency, amount);
        }
        persistAccount(from);
        final UUID txId = module.transactionLogger().recordSuccess(TransactionType.WITHDRAW,
                from.id(), from.name(),
                EconomyModule.TREASURY_BANK, "SERVER",
                currency, amount, 0D, 0D, amount, reason);
        return EconomyResultAdminTransfer.success(EconomyLang.WITHDRAW_SENT, TransactionType.WITHDRAW,
                from.id(), from.name(), currency, amount).withTransactionId(txId);
    }

    public synchronized void tryDailyReward(final Player player) {
        if (!settings.isDailyRewardEnabled() || settings.dailyRewardAmount() <= 0D) {
            return;
        }
        final Currency c = resolveCurrency(settings.dailyRewardCurrency());
        if (c == null) {
            return;
        }
        final PlayerAccount account = getAccount(player.getUniqueId());
        final long now = System.currentTimeMillis();
        if (now - account.lastDailyRewardAt() < Utils.FULL_DAY_MS) {
            return;
        }
        final EconomyResult<?> result = adminGive(player.getUniqueId(), player.getName(), c,
                settings.dailyRewardAmount(),
                "Daily Reward");
        if (!result.success) {
            result.sendMessage(module, player);
            return;
        }
        account.setLastDailyRewardAt(now);
        persistAccount(account);
        result.sendMessage(module, EconomyLang.DAILY_REWARD, player, null);
    }

    public void rebuildBaltop() {
        final Map<String, List<Map.Entry<UUID, Double>>> next = new HashMap<>();
        for (final Currency currency : dataManager.getCurrencies().values()) {
            if (!currency.isLeaderboardEnabled() || !currency.isUsable()) {
                continue;
            }
            List<Map.Entry<UUID, Double>> list = new ArrayList<>();
            for (final PlayerAccount account : dataManager.getAccounts().values()) {
                if (account.isBaltopHidden()) {
                    continue;
                }
                if (settings.baltopExcluded().contains(account.name().toLowerCase(Locale.ROOT))) {
                    continue;
                }
                final double bal = account.getBalance(currency);
                if (bal <= 0D) {
                    continue;
                }
                list.add(Map.entry(account.id(), bal));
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
        final Map<Currency, Double> totals = new LinkedHashMap<>();
        for (final Currency c : dataManager.getCurrencies().values()) {
            totals.put(c, 0D);
        }
        for (final PlayerAccount a : dataManager.getAccounts().values()) {
            for (final Map.Entry<Currency, Double> e : a.balances().entrySet()) {
                totals.merge(e.getKey(), e.getValue() == null ? 0D : e.getValue(), Double::sum);
            }
        }
        for (final BankAccount b : dataManager.getBanks().values()) {
            for (final Map.Entry<Currency, Double> e : b.balances().entrySet()) {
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
        for (final PlayerAccount a : dataManager.getAccounts().values()) {
            for (final Map.Entry<Currency, Double> e : a.balances().entrySet()) {
                final Currency c = e.getKey();
                if (c == null) {
                    issues.add("Account " + a.name() + " has unknown currency " + e.getKey());
                    continue;
                }
                final double v = e.getValue() == null ? 0D : e.getValue();
                if (v < c.minBalance() || v > c.maxBalance()) {
                    issues.add("Account " + a.name() + " balance out of bounds for " + c.id() + ": " + v);
                }
                if (Double.isNaN(v) || Double.isInfinite(v)) {
                    issues.add("Account " + a.name() + " has invalid balance for " + c.id());
                }
            }
        }
        for (final BankAccount b : dataManager.getBanks().values()) {
            if (!b.members().containsKey(b.id())) {
                issues.add("Bank " + b.id() + " missing owner member entry");
            }
            for (final Map.Entry<Currency, Double> e : b.balances().entrySet()) {
                if (e.getKey() == null) {
                    issues.add("Bank " + b.id() + " has unknown currency " + e.getKey());
                    continue;
                }
                final double v = e.getValue() == null ? 0D : e.getValue();
                if (v < 0D || Double.isNaN(v) || Double.isInfinite(v)) {
                    issues.add("Bank " + b.id() + " invalid balance for " + e.getKey().id());
                }
            }
        }
        if (issues.isEmpty()) {
            issues.add("No issues found.");
        }
        return issues;
    }

    public void persistAccount(final PlayerAccount account) {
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

    /**
     * Fires a pre-transaction event.
     *
     * @return {@code true} if the transaction may proceed, {@code false} if a
     *         listener cancelled it
     */
    public static boolean callEvent(final AbstractEconomyTransactionEvent event) {
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }
}
