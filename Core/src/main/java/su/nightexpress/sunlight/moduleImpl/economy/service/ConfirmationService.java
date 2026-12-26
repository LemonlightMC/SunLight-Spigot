package su.nightexpress.sunlight.moduleImpl.economy.service;

import java.math.BigDecimal;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyBankDepositConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyBankWithdrawConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyExchangeConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyItemWithdrawConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyPayConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;
import su.nightexpress.sunlight.moduleImpl.economy.menu.confirm.EconomyBankDepositConfirmMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.confirm.EconomyBankWithdrawConfirmMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.confirm.EconomyExchangeConfirmMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.confirm.EconomyItemWithdrawConfirmMenu;
import su.nightexpress.sunlight.moduleImpl.economy.menu.confirm.EconomyPayConfirmMenu;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.entity.Player;

public class ConfirmationService {
    public static class ConfirmationPending {
        public final String token;
        public final EconomyAccount actor;
        public final TransactionType type;
        public final Runnable action;
        public final long expiresAt;
        public final Currency currency;
        public final BigDecimal gross;
        public final BigDecimal fee;
        public final BigDecimal tax;
        public final BigDecimal net;

        public ConfirmationPending(final TransactionType type, final EconomyAccount actor,
                final Currency currency, final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net,
                final Runnable action,
                final long expiresAt) {
            this.token = UUID.randomUUID().toString();
            this.type = type;
            this.actor = actor;
            this.currency = currency;
            this.gross = gross;
            this.fee = fee;
            this.tax = tax;
            this.net = net;
            this.action = action;
            this.expiresAt = expiresAt;
        }

        public boolean isExpired() {
            return System.currentTimeMillis() > this.expiresAt;
        }
    }

    public static class ConfirmationTransferPlayerPending extends ConfirmationPending {
        public final EconomyAccount target;

        public ConfirmationTransferPlayerPending(final TransactionType type, final EconomyAccount actor,
                final EconomyAccount target, final Currency currency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net, final Runnable action,
                final long expiresAt) {
            super(type, actor, currency, gross, fee, tax, net, action, expiresAt);
            this.target = target;
        }
    }

    public static class ConfirmationBankPlayerTransferPending extends ConfirmationPending {
        public final BankAccount bank;

        public ConfirmationBankPlayerTransferPending(final TransactionType type, final EconomyAccount actor,
                final BankAccount bank, final Currency currency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net, final Runnable action,
                final long expiresAt) {
            super(type, actor, currency, gross, fee, tax, net, action, expiresAt);
            this.bank = bank;
        }
    }

    public static class ConfirmationExchangePending extends ConfirmationPending {
        public final Currency targetCurrency;
        public final BigDecimal spread;
        public final BigDecimal rate;

        public ConfirmationExchangePending(final TransactionType type, final EconomyAccount actor,
                final Currency currentCurrency, final Currency targetCurrency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net, final BigDecimal spread,
                final BigDecimal rate, final Runnable action,
                final long expiresAt) {
            super(type, actor, currentCurrency, gross, fee, tax, net, action, expiresAt);
            this.targetCurrency = targetCurrency;
            this.spread = spread;
            this.rate = rate;
        }
    }

    public static class ConfirmationItemWithdrawPending extends ConfirmationPending {

        public ConfirmationItemWithdrawPending(final TransactionType type, final EconomyAccount actor,
                final Currency currency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net, final Runnable action,
                final long expiresAt) {
            super(type, actor, currency, gross, fee, tax, net, action, expiresAt);
        }
    }

    private final Map<UUID, ConfirmationPending> pendingByActor = new ConcurrentHashMap<>();
    private final EconomyModule module;
    private final long timeoutMs;

    private final EconomyPayConfirmMenu payConfirmMenu;
    private final EconomyBankDepositConfirmMenu bankDepositConfirmMenu;
    private final EconomyBankWithdrawConfirmMenu bankWithdrawConfirmMenu;
    private final EconomyExchangeConfirmMenu exchangeConfirmMenu;
    private final EconomyItemWithdrawConfirmMenu itemWithdrawConfirmMenu;

    public ConfirmationService(final EconomyModule module) {
        this.module = module;
        this.timeoutMs = Math.max(1, module.settings().confirmTimeoutSeconds()) * 1000L;

        this.payConfirmMenu = new EconomyPayConfirmMenu(module);
        this.bankDepositConfirmMenu = new EconomyBankDepositConfirmMenu(module);
        this.bankWithdrawConfirmMenu = new EconomyBankWithdrawConfirmMenu(module);
        this.exchangeConfirmMenu = new EconomyExchangeConfirmMenu(module);
        this.itemWithdrawConfirmMenu = new EconomyItemWithdrawConfirmMenu(module);
    }

    public ConfirmationBankPlayerTransferPending createBankWithdraw(final EconomyAccount actor,
            final BankAccount bank,
            final Currency currency,
            final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net, final Runnable action) {
        final ConfirmationBankPlayerTransferPending p = new ConfirmationBankPlayerTransferPending(
                TransactionType.BANK_WITHDRAW, actor,
                bank, currency,
                gross, fee, tax, net, action,
                System.currentTimeMillis() + timeoutMs);
        this.pendingByActor.put(actor.id(), p);
        return p;
    }

    public ConfirmationBankPlayerTransferPending createBankDeposit(final EconomyAccount actor,
            final BankAccount bank,
            final Currency currency,
            final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net, final Runnable action) {
        final ConfirmationBankPlayerTransferPending p = new ConfirmationBankPlayerTransferPending(
                TransactionType.BANK_DEPOSIT, actor,
                bank, currency,
                gross, fee, tax, net, action,
                System.currentTimeMillis() + timeoutMs);
        this.pendingByActor.put(actor.id(), p);
        return p;
    }

    public ConfirmationTransferPlayerPending createTransferPlayer(final EconomyAccount from, final EconomyAccount to,
            final Currency currency,
            final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net, final Runnable action) {
        final ConfirmationTransferPlayerPending p = new ConfirmationTransferPlayerPending(TransactionType.PAY,
                from, to, currency,
                gross, fee, tax, net, action,
                System.currentTimeMillis() + timeoutMs);
        this.pendingByActor.put(from.id(), p);
        return p;
    }

    public ConfirmationExchangePending createExchange(final EconomyAccount actor, final Currency currentCurrency,
            final Currency targetCurrency,
            final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net, final BigDecimal spread,
            final BigDecimal rate, final Runnable action) {
        final ConfirmationExchangePending p = new ConfirmationExchangePending(TransactionType.EXCHANGE, actor,
                currentCurrency, targetCurrency,
                gross, fee, tax, net, spread, rate, action,
                System.currentTimeMillis() + timeoutMs);
        this.pendingByActor.put(actor.id(), p);
        return p;
    }

    public ConfirmationItemWithdrawPending createItemWithdraw(final EconomyAccount actor, final Currency currency,
            final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net, final Runnable action) {
        final ConfirmationItemWithdrawPending p = new ConfirmationItemWithdrawPending(
                TransactionType.ITEM_WITHDRAW, actor,
                currency,
                gross, fee, tax, net, action,
                System.currentTimeMillis() + timeoutMs);
        this.pendingByActor.put(actor.id(), p);
        return p;
    }

    public boolean hasPending(final UUID actorId) {
        if (actorId == null) {
            return false;
        }
        final ConfirmationPending p = pendingByActor.get(actorId);
        if (p == null) {
            return false;
        }
        if (p.isExpired()) {
            pendingByActor.remove(actorId, p);
            return false;
        }
        return true;
    }

    public void clear() {
        pendingByActor.clear();
    }

    public ConfirmationPending get(final UUID actorId) {
        if (actorId == null) {
            return null;
        }
        final ConfirmationPending p = pendingByActor.get(actorId);
        if (p == null) {
            return null;
        }
        if (p.isExpired()) {
            pendingByActor.remove(actorId, p);
            return null;
        }
        return p;
    }

    public ConfirmationPending createGeneric(final TransactionType type, final EconomyAccount actor,
            final Currency currency,
            final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net,
            final Runnable action) {
        final ConfirmationPending pending = new ConfirmationPending(type, actor, currency, gross, fee, tax, net,
                action, System.currentTimeMillis() + timeoutMs);
        this.pendingByActor.put(actor.id(), pending);
        return pending;
    }

    public boolean confirm(final UUID actorId) {
        if (actorId == null) {
            return false;
        }
        final ConfirmationPending p = pendingByActor.get(actorId);
        if (p == null) {
            return false;
        }
        pendingByActor.remove(actorId, p);
        if (p.isExpired()) {
            return false;
        }
        try {
            p.action.run();
            return true;
        } catch (final Throwable t) {
            module.warn("[Economy] Confirmation action failed for " + actorId + " (Type: " + p.type + ")", t);
            return false;
        }
    }

    public void cancel(final UUID actorId) {
        if (actorId != null) {
            pendingByActor.remove(actorId);
        }
    }

    public boolean shouldUseDialog(final Player player) {
        return module.settings().isConfirmUseDialog() && !su.nightexpress.nightcore.util.Players.isBedrock(player);
    }

    public void openConfirm(final Player player, final ConfirmationPending pending) {
        if (shouldUseDialog(player)) {
            openConfirmDialog(player, pending);
        } else {
            openConfirmGui(player, pending);
        }
    }

    public void openConfirmDialog(final Player player, final ConfirmationPending pending) {
        if (pending instanceof final ConfirmationExchangePending exchange) {
            module.dialogRegistry().show(player, EconomyExchangeConfirmDialog.KEY, exchange, null);
        } else if (pending instanceof final ConfirmationItemWithdrawPending itemWithdraw) {
            module.dialogRegistry().show(player, EconomyItemWithdrawConfirmDialog.KEY, itemWithdraw, null);
        } else if (pending instanceof final ConfirmationBankPlayerTransferPending bankTransfer) {
            if (pending.type == TransactionType.BANK_DEPOSIT) {
                module.dialogRegistry().show(player, EconomyBankDepositConfirmDialog.KEY, bankTransfer, null);
            } else {
                module.dialogRegistry().show(player, EconomyBankWithdrawConfirmDialog.KEY, bankTransfer, null);
            }
        } else if (pending instanceof final ConfirmationTransferPlayerPending transfer) {
            module.dialogRegistry().show(player, EconomyPayConfirmDialog.KEY, transfer, null);
        } else {
            // Generic fallback (e.g. bank-to-bank transfer): chat confirmation only.
            this.module.sendPrefixed(EconomyLang.CONFIRM_SUMMARY, player, b -> b
                    .with("%operation%", () -> String.valueOf(pending.type))
                    .with("%gross%", () -> this.formatConfirmAmount(pending, pending.gross))
                    .with("%fee%", () -> this.formatConfirmAmount(pending, pending.fee))
                    .with("%tax%", () -> this.formatConfirmAmount(pending, pending.tax))
                    .with("%net%", () -> this.formatConfirmAmount(pending, pending.net)));
            return;
        }

        this.module.sendPrefixed(EconomyLang.CONFIRM_SUMMARY, player, b -> b
                .with("%operation%", () -> String.valueOf(pending.type))
                .with("%gross%", () -> this.formatConfirmAmount(pending, pending.gross))
                .with("%fee%", () -> this.formatConfirmAmount(pending, pending.fee))
                .with("%tax%", () -> this.formatConfirmAmount(pending, pending.tax))
                .with("%net%", () -> this.formatConfirmAmount(pending, pending.net)));
    }

    public void openConfirmGui(final Player player, final ConfirmationPending pending) {
        if (pending instanceof ConfirmationExchangePending) {
            this.exchangeConfirmMenu.open(player);
        } else if (pending instanceof ConfirmationItemWithdrawPending) {
            this.itemWithdrawConfirmMenu.open(player);
        } else if (pending instanceof ConfirmationBankPlayerTransferPending) {
            if (pending.type == TransactionType.BANK_DEPOSIT) {
                this.bankDepositConfirmMenu.open(player);
            } else {
                this.bankWithdrawConfirmMenu.open(player);
            }
        } else if (pending instanceof ConfirmationTransferPlayerPending) {
            this.payConfirmMenu.open(player);
        } else {
            // Generic fallback.
        }

        this.module.sendPrefixed(EconomyLang.CONFIRM_SUMMARY, player, b -> b
                .with("%operation%", () -> String.valueOf(pending.type))
                .with("%gross%", () -> this.formatConfirmAmount(pending, pending.gross))
                .with("%fee%", () -> this.formatConfirmAmount(pending, pending.fee))
                .with("%tax%", () -> this.formatConfirmAmount(pending, pending.tax))
                .with("%net%", () -> this.formatConfirmAmount(pending, pending.net)));
    }

    private String formatConfirmAmount(final ConfirmationPending pending, final BigDecimal amount) {
        if (pending.currency != null) {
            return pending.currency.format(amount);
        }
        if (amount == null) {
            return "0";
        }
        final BigDecimal v = amount.stripTrailingZeros();
        return (v.scale() < 0 ? v.setScale(0) : v).toPlainString();
    }
}
