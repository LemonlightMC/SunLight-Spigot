package su.nightexpress.sunlight.moduleImpl.economy.service;

import su.nightexpress.nightcore.util.NumberUtil;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyBankDepositConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyBankWithdrawConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyExchangeConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyItemWithdrawConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.dialog.EconomyPayConfirmDialog;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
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
        public final UUID actorId;
        public final TransactionType type;
        public final Runnable action;
        public final long expiresAt;
        public final Currency currency;
        public final double gross;
        public final double fee;
        public final double tax;
        public final double net;

        public ConfirmationPending(final String token, final UUID actorId, final TransactionType type,
                final Currency currency, final double gross, final double fee, final double tax, final double net,
                final Runnable action,
                final long expiresAt) {
            this.token = token;
            this.actorId = actorId;
            this.type = type;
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
        public final UUID targetId;

        public ConfirmationTransferPlayerPending(final String token, final UUID actorId, final TransactionType type,
                final UUID targetId, final Currency currency,
                final double gross, final double fee, final double tax, final double net, final Runnable action,
                final long expiresAt) {
            super(token, actorId, type, currency, gross, fee, tax, net, action, expiresAt);
            this.targetId = targetId;
        }
    }

    public static class ConfirmationBankPlayerTransferPending extends ConfirmationPending {
        public final String bank;

        public ConfirmationBankPlayerTransferPending(final String token, final UUID actorId, final TransactionType type,
                final String bank, final Currency currency,
                final double gross, final double fee, final double tax, final double net, final Runnable action,
                final long expiresAt) {
            super(token, actorId, type, currency, gross, fee, tax, net, action, expiresAt);
            this.bank = bank;
        }
    }

    public static class ConfirmationExchangePending extends ConfirmationPending {
        public final Currency targetCurrency;
        public final double spread;
        public final double rate;

        public ConfirmationExchangePending(final String token, final UUID actorId, final TransactionType type,
                final Currency currentCurrency, final Currency targetCurrency,
                final double gross, final double fee, final double tax, final double net, final double spread,
                final double rate, final Runnable action,
                final long expiresAt) {
            super(token, actorId, type, currentCurrency, gross, fee, tax, net, action, expiresAt);
            this.targetCurrency = targetCurrency;
            this.spread = spread;
            this.rate = rate;
        }
    }

    public static class ConfirmationItemWithdrawPending extends ConfirmationPending {

        public ConfirmationItemWithdrawPending(final String token, final UUID actorId, final TransactionType type,
                final Currency currency,
                final double gross, final double fee, final double tax, final double net, final Runnable action,
                final long expiresAt) {
            super(token, actorId, type, currency, gross, fee, tax, net, action, expiresAt);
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

    public ConfirmationBankPlayerTransferPending createBankWithDraw(final UUID actorId,
            final String bank,
            final Currency currency,
            final double gross, final double fee, final double tax, final double net, final Runnable action) {
        final ConfirmationBankPlayerTransferPending p = new ConfirmationBankPlayerTransferPending(generateToken(),
                actorId,
                TransactionType.BANK_WITHDRAW,
                bank, currency,
                gross, fee, tax, net, action,
                System.currentTimeMillis() + timeoutMs);
        this.pendingByActor.put(actorId, p);
        return p;
    }

    public ConfirmationBankPlayerTransferPending createBankDeposit(final UUID actorId,
            final String bank,
            final Currency currency,
            final double gross, final double fee, final double tax, final double net, final Runnable action) {
        final ConfirmationBankPlayerTransferPending p = new ConfirmationBankPlayerTransferPending(generateToken(),
                actorId,
                TransactionType.BANK_DEPOSIT,
                bank, currency,
                gross, fee, tax, net, action,
                System.currentTimeMillis() + timeoutMs);
        this.pendingByActor.put(actorId, p);
        return p;
    }

    public ConfirmationTransferPlayerPending createTransferPlayer(final UUID actorId, final UUID targetId,
            final Currency currency,
            final double gross, final double fee, final double tax, final double net, final Runnable action) {
        final ConfirmationTransferPlayerPending p = new ConfirmationTransferPlayerPending(generateToken(), actorId,
                TransactionType.PAY,
                targetId, currency,
                gross, fee, tax, net, action,
                System.currentTimeMillis() + timeoutMs);
        this.pendingByActor.put(actorId, p);
        return p;
    }

    public ConfirmationExchangePending createExchange(final UUID actorId, final Currency currentCurrency,
            final Currency targetCurrency,
            final double gross, final double fee, final double tax, final double net, final double spread,
            final double rate, final Runnable action) {
        final ConfirmationExchangePending p = new ConfirmationExchangePending(generateToken(), actorId,
                TransactionType.EXCHANGE,
                currentCurrency, targetCurrency,
                gross, fee, tax, net, spread, rate, action,
                System.currentTimeMillis() + timeoutMs);
        this.pendingByActor.put(actorId, p);
        return p;
    }

    public ConfirmationItemWithdrawPending createItemWithdraw(final UUID actorId, final Currency currency,
            final double gross, final double fee, final double tax, final double net, final Runnable action) {
        final ConfirmationItemWithdrawPending p = new ConfirmationItemWithdrawPending(generateToken(), actorId,
                TransactionType.ITEM_WITHDRAW,
                currency,
                gross, fee, tax, net, action,
                System.currentTimeMillis() + timeoutMs);
        this.pendingByActor.put(actorId, p);
        return p;
    }

    private String generateToken() {
        UUID token = UUID.randomUUID();
        if (pendingByActor.containsKey(token)) {
            token = UUID.randomUUID();
        }
        return token.toString();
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

    private void openConfirmDialog(final Player player, final ConfirmationPending pending) {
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
            return;
        }

        final String gross = this.formatConfirmAmount(pending, pending.gross);
        final String net = this.formatConfirmAmount(pending, pending.net);
        player.sendMessage("§eConfirm: §f" + pending.type + " §7gross §e" + gross + " §7fee §c"
                + NumberUtil.format(pending.fee) + " §7tax §c" + NumberUtil.format(pending.tax) + " §7net §a" + net
                + " §8(/eco confirm)");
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
            return;
        }

        final String gross = this.formatConfirmAmount(pending, pending.gross);
        final String net = this.formatConfirmAmount(pending, pending.net);
        player.sendMessage("§eConfirm: §f" + pending.type + " §7gross §e" + gross + " §7fee §c"
                + NumberUtil.format(pending.fee) + " §7tax §c" + NumberUtil.format(pending.tax) + " §7net §a" + net
                + " §8(/eco confirm)");
    }

    private String formatConfirmAmount(final ConfirmationPending pending, final double amount) {
        return pending.currency == null ? NumberUtil.format(amount) : pending.currency.format(amount);
    }
}
