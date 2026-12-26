package su.nightexpress.sunlight.moduleImpl.economy.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
    private final Map<UUID, List<PayRequest>> payRequests = new ConcurrentHashMap<>();

    public static final UUID TREASURY_BANK_ID = new UUID(0, 0);

    public EconomyService(final EconomyModule module) {
        this.module = module;
        this.settings = module.settings();
        this.dataManager = module.dataManager();
    }

    public Currency resolveCurrency(final String id) {
        final Currency c = id == null ? module.dataManager().getPrimaryCurrency()
                : module.dataManager().getCurrency(id);
        return c != null && c.isUsable() ? c : null;
    }

    public PlayerAccount getAccount(final UUID id) {
        if (id == null) {
            return null;
        }
        final OfflinePlayer off = Bukkit.getOfflinePlayer(id);
        final String name = off.getName() != null ? off.getName() : "Unknown";
        final PlayerAccount acc = module.dataManager().getOrCreateAccount(id, name);
        if (off.getName() != null && !off.getName().equals(acc.name())) {
            acc.setName(off.getName());
            acc.markDirty();
        }
        return acc;
    }

    public UUID resolvePlayerId(final String name) {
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
            final Currency currency, final BigDecimal amount) {
        final PayRequest req = new PayRequest(from, fromName, to, toName, currency, amount, 15 * 60 * 1000L);
        payRequests.compute(to, (u, requests) -> {
            List<PayRequest> list = requests;
            if (list == null) {
                list = Collections.synchronizedList(new ArrayList<>());
            }
            synchronized (list) {
                list.removeIf(PayRequest::isExpired);
                list.add(req);
            }
            return list;
        });
        return req;
    }

    public PayRequest getPayRequestFrom(final UUID to, final UUID from) {
        final List<PayRequest> requests = payRequests.getOrDefault(to, null);
        if (requests == null || requests.isEmpty()) {
            return null;
        }
        synchronized (requests) {
            for (final PayRequest req : requests) {
                if (req != null && req.from().equals(from) && !req.isExpired()) {
                    return req;
                }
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

    public BigDecimal fee(final BigDecimal amount, final BigDecimal percent, final BigDecimal fixed) {
        final BigDecimal safePercent = percent == null ? BigDecimal.ZERO : percent;
        final BigDecimal safeFixed = fixed == null ? BigDecimal.ZERO : fixed;
        final BigDecimal base = amount == null ? BigDecimal.ZERO : amount;
        final BigDecimal value = base.multiply(safePercent).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP)
                .add(safeFixed);
        if (value.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return Utils.round2(value);
    }

    public boolean needsConfirm(final UUID actor, final BigDecimal gross, final boolean bypass) {
        if (bypass) {
            return false;
        }
        final BigDecimal th = settings.confirmThresholdAmount();
        return th != null && th.signum() > 0 && gross != null && gross.compareTo(th) >= 0;
    }

    public void routeToTreasury(final Currency currency, final BigDecimal amount, final String reason) {
        if (!settings.isTreasuryEnabled() || amount == null || amount.signum() <= 0) {
            return;
        }
        final BankAccount treasury = getOrCreateTreasury();
        EconomyLocks.withLock(treasury.id(), () -> {
            treasury.setBalance(currency, treasury.getBalance(currency).add(amount).setScale(2, RoundingMode.HALF_UP));
            treasury.addAudit("treasury +" + currency.format(amount) + " reason=" + reason, settings.bankAuditCap());
            treasury.markDirty();
            module.bankService().persistBank(treasury);
        });
    }

    public synchronized BankAccount getOrCreateTreasury() {
        if (this.treasuryBank != null) {
            return this.treasuryBank;
        }
        final BankAccount existing = this.dataManager.getBanks().get(TREASURY_BANK_ID);
        if (existing != null) {
            this.treasuryBank = existing;
            if (existing.name() == null || existing.name().isBlank()) {
                existing.setName(this.settings.treasuryBankName());
                existing.markDirty();
                this.dataManager.saveBank(existing);
            }
            return existing;
        }
        final BankAccount created = new BankAccount(TREASURY_BANK_ID, this.settings.treasuryBankName(), TREASURY_BANK_ID, "Treasury",
                BankAccount.Type.GOVERNMENT);
        created.markDirty();
        this.dataManager.getBanks().put(TREASURY_BANK_ID, created);
        this.dataManager.saveBank(created);
        this.treasuryBank = created;
        return created;
    }

    public EconomyResultTransferPlayer pay(final UUID actor,
            final String actorName, final UUID target, final String targetName,
            final Currency currency,
            final BigDecimal gross,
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
        if (gross.signum() <= 0 || gross.compareTo(currency.minPayAmount()) < 0
                || (currency.maxPayAmount().signum() >= 0 && gross.compareTo(currency.maxPayAmount()) > 0)) {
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
        if (settings.payDailyLimit().signum() >= 0
                && from.dailyTotal(TransactionType.PAY, currency.id()).add(gross)
                        .compareTo(settings.payDailyLimit()) > 0) {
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

        final BigDecimal tax = bypassFees ? BigDecimal.ZERO
                : Utils.round2(gross.multiply(currency.payTaxPercent()).divide(BigDecimal.valueOf(100), 6,
                        RoundingMode.HALF_UP));
        final BigDecimal fees = bypassFees ? BigDecimal.ZERO
                : fee(gross, currency.payFeePercent(), currency.payFeeFixed());
        final BigDecimal totalDebit = gross.add(fees).add(tax).setScale(2, RoundingMode.HALF_UP);
        final BigDecimal net = Utils.round2(gross);
        if (totalDebit.signum() <= 0 || net.signum() < 0) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName, target,
                    targetName, currency,
                    gross, fees, tax, net);
        }
        if (from.getBalance(currency).compareTo(totalDebit) < 0) {
            return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor, actorName, target,
                    targetName, currency,
                    gross, fees, tax, net);
        }
        if (to.getBalance(currency).add(net).compareTo(currency.maxBalance()) > 0) {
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

    private EconomyResultTransferPlayer executePay(final PlayerAccount from,
            final PlayerAccount to,
            final BigDecimal totalDebit, final Currency currency,
            final BigDecimal gross,
            final BigDecimal fees, final BigDecimal tax, final BigDecimal net) {
        final EconomyResultTransferPlayer result = EconomyLocks.withLocks(from.id(), to.id(), () -> {
            if (!callEvent(
                    new EconomyPayEvent(from.id(), from.name(), to.id(), to.name(), currency, gross, fees, tax, net))) {
                return EconomyResultTransferPlayer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED, from, to, currency,
                        gross, fees, tax, net);
            }
            EconomyResult<?> withdrawResult = from.withdraw(currency, totalDebit, true);
            if (!withdrawResult.success) {
                return EconomyResultTransferPlayer.failed(withdrawResult.messageKey, from, to, currency,
                        gross, fees, tax, net);
            }
            final EconomyResult<?> depositResult = to.deposit(currency, net);
            if (!depositResult.success) {
                final EconomyResult<?> rollback = from.deposit(currency, totalDebit);
                if (!rollback.success) {
                    module.plugin().warn("[Economy] Pay rollback failed for " + from.name() + " amount " + totalDebit
                            + " currency " + currency.id() + ": " + rollback.messageKey);
                }
                return EconomyResultTransferPlayer.failed(depositResult.messageKey, from, to, currency,
                        gross, fees, tax, net);
            }
            from.recordDaily(TransactionType.PAY, currency.id(), gross);
            persistAccount(from);
            persistAccount(to);

            final UUID txId = module.transactionLogger().recordSuccess(TransactionType.PAY, from, to, currency, gross,
                    fees, tax, net, "pay");
            return EconomyResultTransferPlayer.success(EconomyLang.PAY_SENT, from, to,
                    currency, gross, fees, tax,
                    net).withTransactionId(txId);
        });
        if (result.success) {
            routeToTreasury(currency, fees.add(tax).setScale(2, RoundingMode.HALF_UP),
                    "pay:" + from.name() + "->" + to.name());
        }
        return result;
    }

    public EconomyResultAdminTransfer adminGive(final UUID target, final String targetName,
            final Currency currency,
            final BigDecimal amount,
            final String reason) {
        if (amount.signum() <= 0) {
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
        return EconomyLocks.withLock(target, () -> {
            if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_GIVE,
                    TREASURY_BANK_ID, "SERVER", to.id(), to.name(), currency, amount, amount, reason))) {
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
                    TREASURY_BANK_ID, "SERVER",
                    to.id(), to.name(),
                    currency, amount, BigDecimal.ZERO, BigDecimal.ZERO, amount, reason);
            return EconomyResultAdminTransfer.success(EconomyLang.ADMIN_GIVE,
                    TransactionType.ADMIN_GIVE,
                    to.id(), to.name(), currency, amount).withTransactionId(txId);
        });
    }

    public EconomyResultAdminTransfer adminTake(final UUID target, final String targetName,
            final Currency currency,
            final BigDecimal amount,
            final String reason) {
        if (amount.signum() <= 0) {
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
        return EconomyLocks.withLock(target, () -> {
            if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_TAKE,
                    TREASURY_BANK_ID, "SERVER", to.id(), to.name(), currency, amount, amount, reason))) {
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
                    TREASURY_BANK_ID, "SERVER",
                    to.id(), to.name(),
                    currency, amount, BigDecimal.ZERO, BigDecimal.ZERO, amount, reason);
            return EconomyResultAdminTransfer.success(EconomyLang.ADMIN_TAKE,
                    TransactionType.ADMIN_TAKE,
                    to.id(), to.name(), currency, amount).withTransactionId(txId);
        });
    }

    public EconomyResultAdminTransfer adminSet(final UUID target, final String targetName,
            final Currency currency,
            final BigDecimal amount,
            final String reason) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.ADMIN_SET,
                    target, targetName,
                    currency,
                    amount);
        }
        if (amount.compareTo(currency.minBalance()) < 0) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_MIN_BALANCE, TransactionType.ADMIN_SET,
                    target, targetName,
                    currency,
                    amount);
        }
        if (amount.compareTo(currency.maxBalance()) > 0) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_MAX_BALANCE, TransactionType.ADMIN_SET,
                    target, targetName,
                    currency,
                    amount);
        }

        final PlayerAccount to = getAccount(target);
        return EconomyLocks.withLock(target, () -> {
            final BigDecimal net = amount.subtract(to.getBalance(currency)).abs();
            if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_SET,
                    TREASURY_BANK_ID, "SERVER", to.id(), to.name(), currency, amount, net, reason))) {
                return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                        TransactionType.ADMIN_SET, target, targetName, currency, amount);
            }
            to.setBalance(currency, currency.normalize(amount));
            persistAccount(to);

            final UUID txId = module.transactionLogger().recordSuccess(TransactionType.ADMIN_SET,
                    TREASURY_BANK_ID, "SERVER",
                    to.id(), to.name(),
                    currency, amount, BigDecimal.ZERO, BigDecimal.ZERO, net, reason);
            return EconomyResultAdminTransfer.success(EconomyLang.ADMIN_SET,
                    TransactionType.ADMIN_SET,
                    to.id(), to.name(), currency, net).withTransactionId(txId);
        });
    }

    public EconomyResultAdminTransfer adminReset(final UUID target, final String targetName,
            final Currency currency,
            final String reason) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.ADMIN_RESET,
                    target, targetName,
                    currency,
                    currency.startBalance());
        }

        final PlayerAccount to = getAccount(target);
        return EconomyLocks.withLock(target, () -> {
            final BigDecimal net = currency.startBalance().subtract(to.getBalance(currency)).abs();
            if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_RESET,
                    TREASURY_BANK_ID, "SERVER", to.id(), to.name(), currency,
                    currency.startBalance(), net, reason))) {
                return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                        TransactionType.ADMIN_RESET, target, targetName, currency, currency.startBalance());
            }
            to.setBalance(currency, currency.startBalance());
            persistAccount(to);

            final UUID txId = module.transactionLogger().recordSuccess(TransactionType.ADMIN_RESET,
                    TREASURY_BANK_ID, "SERVER",
                    to.id(), to.name(),
                    currency, currency.startBalance(), BigDecimal.ZERO, BigDecimal.ZERO, net, reason);
            return EconomyResultAdminTransfer.success(EconomyLang.ECO_RESET,
                    TransactionType.ADMIN_RESET,
                    to.id(), to.name(), currency, net).withTransactionId(txId);
        });
    }

    public EconomyResultAdminTransfer adminResetAll(final UUID target, final String targetName,
            final String reason) {
        final PlayerAccount to = getAccount(target);
        return EconomyLocks.withLock(target, () -> {
            UUID txId = null;
            BigDecimal totalNet = BigDecimal.ZERO;
            for (final Currency currency : module.dataManager().getCurrencies().values()) {
                final BigDecimal net = currency.startBalance().subtract(to.getBalance(currency)).abs();
                if (!callEvent(new EconomyAdminEvent(TransactionType.ADMIN_RESET,
                        TREASURY_BANK_ID, "SERVER", to.id(), to.name(), currency,
                        currency.startBalance(), net, reason))) {
                    continue;
                }
                totalNet = totalNet.add(net);
                to.setBalance(currency, currency.startBalance());

                txId = module.transactionLogger().recordSuccess(TransactionType.ADMIN_RESET,
                        TREASURY_BANK_ID, "SERVER",
                        to.id(), to.name(),
                        currency, currency.startBalance(), BigDecimal.ZERO, BigDecimal.ZERO, net, reason);
            }
            persistAccount(to);

            return EconomyResultAdminTransfer.success(EconomyLang.ECO_RESET_ALL,
                    TransactionType.ADMIN_RESET,
                    to.id(), to.name(), null, totalNet).withTransactionId(txId);
        });
    }

    public EconomyResultExchange exchange(final UUID actor, final String actorName,
            final Currency fromCurrency,
            final Currency toCurrency,
            BigDecimal gross,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (gross.signum() <= 0) {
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

        if (gross.compareTo(fromCurrency.minExchangeAmount()) < 0) {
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

        final BigDecimal feeAmt = bypassFees ? BigDecimal.ZERO
                : fee(gross, fromCurrency.exchangeFeePercent(), BigDecimal.ZERO);
        final BigDecimal debit = gross.add(feeAmt).setScale(2, RoundingMode.HALF_UP);
        final BigDecimal rate = fromCurrency.exchangeRate()
                .divide(toCurrency.exchangeRate().max(new BigDecimal("0.0000001")), 8, RoundingMode.HALF_UP);
        final BigDecimal raw = gross.multiply(rate);
        final BigDecimal spreadAmount = bypassFees ? BigDecimal.ZERO
                : Utils.round2(raw.multiply(toCurrency.exchangeSpreadPercent().max(BigDecimal.ZERO))
                        .divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
        final BigDecimal netTo = toCurrency.normalize(raw.subtract(spreadAmount).max(BigDecimal.ZERO));
        if (netTo.signum() <= 0) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_INVALID_AMOUNT, account,
                    fromCurrency, toCurrency, gross, feeAmt, BigDecimal.ZERO, netTo, spreadAmount, rate);
        }

        if (settings.exchangeDailyLimit().signum() >= 0
                && account.dailyTotal(TransactionType.EXCHANGE, fromCurrency.id()).add(gross)
                        .compareTo(settings.exchangeDailyLimit()) > 0) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_DAILY_LIMIT, account,
                    fromCurrency, toCurrency, gross, feeAmt, BigDecimal.ZERO, netTo, spreadAmount, rate);
        }
        if (account.getBalance(fromCurrency).compareTo(debit) < 0) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_INSUFFICIENT_FUNDS, account,
                    fromCurrency, toCurrency, gross, feeAmt, BigDecimal.ZERO, netTo, spreadAmount, rate);
        }
        if (account.getBalance(toCurrency).add(netTo).compareTo(toCurrency.maxBalance()) > 0) {
            return EconomyResultExchange.failed(EconomyLang.ERROR_MAX_BALANCE, account,
                    fromCurrency, toCurrency, gross, feeAmt, BigDecimal.ZERO, netTo, spreadAmount, rate);
        }
        if (needsConfirm(actor, gross, bypassConfirm)) {
            final BigDecimal fgross = gross;
            final ConfirmationExchangePending p = module.confirmationService().createExchange(account,
                    fromCurrency, toCurrency,
                    gross,
                    feeAmt, BigDecimal.ZERO, netTo, spreadAmount, rate, () -> {
                        executeExchange(account, fromCurrency, toCurrency,
                                fgross, feeAmt, spreadAmount, netTo,
                                rate);
                    });
            return EconomyResultExchange.confirmation(p);
        }
        return executeExchange(account, fromCurrency, toCurrency, gross, feeAmt, spreadAmount, netTo, rate);
    }

    private EconomyResultExchange executeExchange(final PlayerAccount account,
            final Currency fromCurrency,
            final Currency toCurrency,
            final BigDecimal gross,
            final BigDecimal feeAmt, final BigDecimal spreadAmount, final BigDecimal netTo, final BigDecimal rate) {
        final EconomyResultExchange result = EconomyLocks.withLock(account.id(), () -> {
            final BigDecimal debit = gross.add(feeAmt).setScale(2, RoundingMode.HALF_UP);

            if (!callEvent(new EconomyExchangeEvent(account.id(), account.name(),
                    fromCurrency, toCurrency, gross, feeAmt, spreadAmount, netTo, rate))) {
                return EconomyResultExchange.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                        account,
                        fromCurrency, toCurrency, gross, feeAmt, BigDecimal.ZERO, netTo, spreadAmount, rate);
            }
            EconomyResult<?> withdrawResult = account.withdraw(fromCurrency, debit, true);
            if (!withdrawResult.success) {
                return EconomyResultExchange.failed(EconomyLang.ERROR_INSUFFICIENT_FUNDS,
                        account,
                        fromCurrency, toCurrency, gross, feeAmt, BigDecimal.ZERO, netTo, spreadAmount, rate);
            }
            final EconomyResult<?> depositResult = account.deposit(toCurrency, netTo);
            if (!depositResult.success) {
                final var failureKey = depositResult.messageKey;
                final EconomyResult<?> rollback = account.deposit(fromCurrency, debit);
                if (!rollback.success) {
                    module.plugin().warn("[Economy] Exchange rollback failed for " + account.name()
                            + " debit " + debit + " currency " + fromCurrency.id() + ": " + rollback.messageKey);
                }
                return EconomyResultExchange.failed(failureKey,
                        account,
                        fromCurrency,
                        toCurrency,
                        gross, feeAmt, BigDecimal.ZERO, netTo, spreadAmount, rate);
            }
            persistAccount(account);

            account.recordDaily(TransactionType.EXCHANGE, fromCurrency.id(), gross);
            final String details = "to=" + toCurrency.id() + ";rate=" + String.format(Locale.US, "%.6f", rate)
                    + ";spread=" + spreadAmount + ";net=" + netTo + ";debit=" + debit;
            final UUID txId = module.transactionLogger().recordSuccess(TransactionType.EXCHANGE, account,
                    account, fromCurrency, gross, feeAmt, BigDecimal.ZERO, netTo, details);
            return EconomyResultExchange.success(EconomyLang.EXCHANGE_DONE,
                    account,
                    fromCurrency, toCurrency, gross, feeAmt, BigDecimal.ZERO, netTo, spreadAmount, rate)
                    .withTransactionId(txId);
        });
        if (result.success) {
            routeToTreasury(fromCurrency, feeAmt, "exchange_fee:" + account.name());
            if (spreadAmount != null && spreadAmount.signum() > 0) {
                routeToTreasury(toCurrency, spreadAmount, "exchange_spread:" + account.name());
            }
        }
        return result;
    }

    public EconomyResultItemWithdraw withdrawToItem(final UUID actor, final String actorName,
            final Currency currency,
            final BigDecimal amount,
            final boolean bypassConfirm, final boolean bypassFees) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, actor, actorName,
                    currency, amount);
        }
        if (!currency.isItemWithdrawAllowed()) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_EXCHANGE_DISABLED, actor, actorName,
                    currency, amount);
        }
        if (amount.signum() <= 0) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName,
                    currency, amount);
        }
        final BigDecimal settingsMin = settings.withdrawMinAmount();
        final BigDecimal currencyMin = currency.minWithdrawAmount();
        BigDecimal min = settingsMin == null ? BigDecimal.ZERO : settingsMin;
        if (currencyMin != null && currencyMin.signum() >= 0 && currencyMin.compareTo(min) > 0) {
            min = currencyMin;
        }
        if (amount.compareTo(min) < 0) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_INVALID_AMOUNT, actor, actorName,
                    currency, amount);
        }
        BigDecimal max = settings.withdrawMaxAmount();
        final BigDecimal currencyMax = currency.maxWithdrawAmount();
        if (currencyMax != null && currencyMax.signum() >= 0) {
            max = (max == null || max.signum() < 0) ? currencyMax : max.min(currencyMax);
        }
        if (max != null && max.signum() >= 0 && amount.compareTo(max) > 0) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_LIMIT_EXCEEDED, actor, actorName,
                    currency, amount);
        }
        final PlayerAccount account = getAccount(actor);
        if (account.isFrozen()) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_FROZEN, actor, actorName,
                    currency, amount);
        }
        final BigDecimal feeAmt = bypassFees ? BigDecimal.ZERO
                : fee(amount, currency.withdrawItemFeePercent(), BigDecimal.ZERO);
        final BigDecimal total = amount.add(feeAmt).setScale(2, RoundingMode.HALF_UP);
        if (account.getBalance(currency).compareTo(total) < 0) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor, actorName,
                    currency, amount, feeAmt, BigDecimal.ZERO, amount);
        }
        if (needsConfirm(actor, amount, bypassConfirm)) {
            final ConfirmationItemWithdrawPending p = module.confirmationService().createItemWithdraw(account, currency,
                    amount, feeAmt, BigDecimal.ZERO, amount, () -> executeWithdrawToItem(actor,
                            actorName, currency, amount, feeAmt));
            return EconomyResultItemWithdraw.confirmation(p);
        }
        return executeWithdrawToItem(actor, actorName, currency, amount, feeAmt);
    }

    private EconomyResultItemWithdraw executeWithdrawToItem(final UUID actor, final String actorName,
            final Currency currency,
            final BigDecimal amount,
            final BigDecimal feeAmt) {
        final Player player = Bukkit.getPlayer(actor);
        if (player == null) {
            return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_TARGET_NOT_FOUND, actor, actorName,
                    currency, amount, feeAmt, BigDecimal.ZERO, amount);
        }
        final PlayerAccount account = getAccount(actor);
        final EconomyResultItemWithdraw result = EconomyLocks.withLock(actor, () -> {
            if (currency == null || !currency.isUsable()) {
                return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, actor, actorName,
                        currency, amount, feeAmt, BigDecimal.ZERO, amount);
            }
            if (account.isFrozen()) {
                return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_FROZEN, actor, actorName,
                        currency, amount, feeAmt, BigDecimal.ZERO, amount);
            }
            final BigDecimal total = amount.add(feeAmt).setScale(2, RoundingMode.HALF_UP);

            if (!callEvent(
                    new EconomyItemWithdrawEvent(actor, actorName, currency, amount, feeAmt))) {
                return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED, actor, actorName,
                        currency, amount, feeAmt, BigDecimal.ZERO, amount);
            }
            final EconomyResult<?> withdrawResult = account.withdraw(currency, total, true);
            if (!withdrawResult.success) {
                return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_INSUFFICIENT_FUNDS, actor, actorName,
                        currency, amount, feeAmt, BigDecimal.ZERO, amount);
            }
            final org.bukkit.inventory.ItemStack item = currency.toItemStack(amount);
            final java.util.Map<Integer, org.bukkit.inventory.ItemStack> leftover = player.getInventory().addItem(item);
            if (!leftover.isEmpty()) {
                account.deposit(currency, total);
                persistAccount(account);
                return EconomyResultItemWithdraw.failed(EconomyLang.ERROR_OPERATION_FAILED, actor, actorName,
                        currency, amount, feeAmt, BigDecimal.ZERO, amount);
            }
            persistAccount(account);

            final UUID txId = module.transactionLogger().recordSuccess(TransactionType.ITEM_WITHDRAW, account,
                    (PlayerAccount) null,
                    currency, amount, feeAmt, BigDecimal.ZERO,
                    amount, "item withdraw");
            return EconomyResultItemWithdraw.success(EconomyLang.ITEM_WITHDRAW, actor,
                    actorName,
                    currency, amount,
                    feeAmt, BigDecimal.ZERO, amount).withTransactionId(txId);
        });
        if (result.success && feeAmt != null && feeAmt.signum() > 0) {
            routeToTreasury(currency, feeAmt, "item_withdraw:" + account.name());
        }
        return result;
    }

    /**
     * External (e.g. Vault) deposit into a player wallet. Unlike {@link #adminGive}
     * this
     * honours frozen accounts, fires {@link EconomyDepositEvent}, and logs as the
     * given type.
     */
    public EconomyResultAdminTransfer externalDeposit(final UUID target, final String targetName,
            final Currency currency, final BigDecimal amount, final TransactionType type, final String reason) {
        final TransactionType txType = type == null ? TransactionType.DEPOSIT : type;
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, txType,
                    target, targetName, currency, amount);
        }
        if (amount == null || amount.signum() <= 0) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_INVALID_AMOUNT, txType,
                    target, targetName, currency, amount);
        }
        final PlayerAccount to = getAccount(target);
        if (to == null) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TARGET_NOT_FOUND, txType,
                    target, targetName, currency, amount);
        }
        return EconomyLocks.withLock(target, () -> {
            if (to.isFrozen()) {
                return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_FROZEN, txType,
                        target, targetName, currency, amount);
            }
            if (!callEvent(new EconomyDepositEvent(txType,
                    TREASURY_BANK_ID, "SERVER", to.id(), to.name(), currency, amount, reason))) {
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
                    TREASURY_BANK_ID, "SERVER",
                    to.id(), to.name(),
                    currency, amount, BigDecimal.ZERO, BigDecimal.ZERO, amount, reason);
            return EconomyResultAdminTransfer.success(EconomyLang.DEPOSIT_SENT, txType,
                    to.id(), to.name(), currency, amount).withTransactionId(txId);
        });
    }

    /**
     * External (e.g. Vault) withdrawal from a player wallet. Honours frozen
     * accounts,
     * fires {@link EconomyWithdrawEvent}, and logs as a {@code WITHDRAW}
     * transaction.
     */
    public EconomyResultAdminTransfer externalWithdraw(final UUID target, final String targetName,
            final Currency currency, final BigDecimal amount, final String reason) {
        if (currency == null || !currency.isUsable()) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_UNKNOWN_CURRENCY, TransactionType.WITHDRAW,
                    target, targetName, currency, amount);
        }
        if (amount == null || amount.signum() <= 0) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_INVALID_AMOUNT, TransactionType.WITHDRAW,
                    target, targetName, currency, amount);
        }
        final PlayerAccount from = getAccount(target);
        if (from == null) {
            return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TARGET_NOT_FOUND, TransactionType.WITHDRAW,
                    target, targetName, currency, amount);
        }
        return EconomyLocks.withLock(target, () -> {
            if (from.isFrozen()) {
                return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_FROZEN, TransactionType.WITHDRAW,
                        target, targetName, currency, amount);
            }
            if (!callEvent(new EconomyWithdrawEvent(
                    from.id(), from.name(), TREASURY_BANK_ID, "SERVER", currency, amount, reason))) {
                return EconomyResultAdminTransfer.failed(EconomyLang.ERROR_TRANSACTION_CANCELLED,
                        TransactionType.WITHDRAW,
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
                    TREASURY_BANK_ID, "SERVER",
                    currency, amount, BigDecimal.ZERO, BigDecimal.ZERO, amount, reason);
            return EconomyResultAdminTransfer.success(EconomyLang.WITHDRAW_SENT, TransactionType.WITHDRAW,
                    from.id(), from.name(), currency, amount).withTransactionId(txId);
        });
    }

    public void tryDailyReward(final Player player) {
        if (player == null || !settings.isDailyRewardEnabled() || settings.dailyRewardAmount().signum() <= 0) {
            return;
        }
        final Currency c = resolveCurrency(settings.dailyRewardCurrency());
        if (c == null) {
            return;
        }
        final PlayerAccount account = getAccount(player.getUniqueId());
        if (account == null) {
            return;
        }
        final long now = System.currentTimeMillis();
        if (now - account.lastDailyRewardAt() < Utils.FULL_DAY_MS) {
            return;
        }
        if (now - account.lastDailyRewardAt() < Utils.FULL_DAY_MS) {
            return;
        }
        final EconomyResultAdminTransfer result = this.adminGive(player.getUniqueId(), player.getName(), c,
                settings.dailyRewardAmount(), "Daily Reward");
        if (!result.success) {
            result.sendMessage(module, player);
            return;
        }
        account.setLastDailyRewardAt(now);
        persistAccount(account);
        result.sendMessage(module, EconomyLang.DAILY_REWARD, player, null);
    }

    public void rebuildBaltop() {
        // Warm the SQL-backed/Caffeine-cached baltop in DataManager.
        for (final Currency currency : dataManager.getCurrencies().values()) {
            if (currency == null || !currency.isLeaderboardEnabled() || !currency.isUsable()) {
                continue;
            }
            dataManager.topBalances(currency, Math.max(1, settings.baltopSize()));
        }
    }

    public List<Map.Entry<UUID, BigDecimal>> getBaltop(final String currencyId) {
        if (currencyId == null) {
            return Collections.emptyList();
        }
        final Currency currency = dataManager.getCurrency(currencyId);
        if (currency == null || !currency.isLeaderboardEnabled() || !currency.isUsable()) {
            return Collections.emptyList();
        }
        return dataManager.topBalances(currency, Math.max(1, settings.baltopSize()));
    }

    public Map<String, Object> moneySupplyReport() {
        final Map<Currency, BigDecimal> totals = new LinkedHashMap<>();
        for (final Currency c : dataManager.getCurrencies().values()) {
            totals.put(c, BigDecimal.ZERO);
        }
        for (final PlayerAccount a : dataManager.getAccounts().values()) {
            for (final Map.Entry<Currency, BigDecimal> e : a.balances().entrySet()) {
                if (e.getKey() == null) {
                    continue;
                }
                totals.merge(e.getKey(), e.getValue() == null ? BigDecimal.ZERO : e.getValue(), BigDecimal::add);
            }
        }
        for (final BankAccount b : dataManager.getBanks().values()) {
            for (final Map.Entry<Currency, BigDecimal> e : b.balances().entrySet()) {
                if (e.getKey() == null) {
                    continue;
                }
                totals.merge(e.getKey(), e.getValue() == null ? BigDecimal.ZERO : e.getValue(), BigDecimal::add);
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
            for (final Map.Entry<Currency, BigDecimal> e : a.balances().entrySet()) {
                final Currency c = e.getKey();
                if (c == null) {
                    issues.add("Account " + a.name() + " has unknown currency entry");
                    continue;
                }
                final BigDecimal v = e.getValue() == null ? BigDecimal.ZERO : e.getValue();
                if (v.compareTo(c.minBalance()) < 0 || v.compareTo(c.maxBalance()) > 0) {
                    issues.add("Account " + a.name() + " balance out of bounds for " + c.id() + ": " + v);
                }
            }
        }
        for (final BankAccount b : dataManager.getBanks().values()) {
            if (!b.members().containsKey(b.id())) {
                issues.add("Bank " + b.id() + " missing owner member entry");
            }
            for (final Map.Entry<Currency, BigDecimal> e : b.balances().entrySet()) {
                final Currency c = e.getKey();
                if (c == null) {
                    issues.add("Bank " + b.id() + " has unknown currency entry");
                    continue;
                }
                final BigDecimal v = e.getValue() == null ? BigDecimal.ZERO : e.getValue();
                if (v.signum() < 0) {
                    issues.add("Bank " + b.id() + " invalid balance for " + c.id());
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
        CompletableFuture.allOf(
                dataManager.saveAccounts(true),
                dataManager.saveBanks(true))
                .exceptionally(ex -> {
                    module.plugin().warn("[Economy] Failed to save dirty data: " + ex.getMessage());
                    return null;
                });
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
