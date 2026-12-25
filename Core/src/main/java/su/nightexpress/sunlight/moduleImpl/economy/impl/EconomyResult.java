package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Consumer;

import org.bukkit.command.CommandSender;

import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.nightcore.util.placeholder.PlaceholderContext;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationBankPlayerTransferPending;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationExchangePending;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationItemWithdrawPending;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationPending;

public class EconomyResult<T extends EconomyResult<T>> {

    public final boolean success;
    public final MessageLocale messageKey;
    public final UUID actorId;
    public final String actorName;
    public final TransactionType type;
    public final Currency currency;
    public final BigDecimal gross;
    public final BigDecimal fee;
    public final BigDecimal tax;
    public final BigDecimal net;

    public UUID txId;
    public ConfirmationPending confirmation;
    public String requestId;

    public EconomyResult(final boolean success, final MessageLocale messageKey, final TransactionType type,
            final UUID actorId, final String actorName,
            final Currency currency, final BigDecimal gross, final BigDecimal fee,
            final BigDecimal tax, final BigDecimal net) {
        this.success = success;
        this.messageKey = messageKey;
        this.actorId = actorId;
        this.actorName = actorName;
        this.type = type;
        this.currency = currency;
        this.gross = gross == null ? BigDecimal.ZERO : gross;
        this.fee = fee == null ? BigDecimal.ZERO : fee;
        this.tax = tax == null ? BigDecimal.ZERO : tax;
        this.net = net == null ? BigDecimal.ZERO : net;
    }

    public EconomyResult(final boolean success, final MessageLocale messageKey, final String requestId,
            final TransactionType type,
            final UUID actorId, final String actorName,
            final Currency currency, final BigDecimal gross, final BigDecimal fee,
            final BigDecimal tax, final BigDecimal net) {
        this(success, messageKey, type, actorId, actorName, currency, gross, fee, tax, net);
        this.requestId = requestId;
    }

    public EconomyResult(final boolean success, final ConfirmationPending confirmation) {
        this.success = success;
        this.messageKey = EconomyLang.ERROR_CONFIRM_REQUIRED;
        this.actorId = confirmation.actor.id;
        this.actorName = confirmation.actor.name;
        this.type = confirmation.type;
        this.currency = confirmation.currency;
        this.gross = confirmation.gross == null ? BigDecimal.ZERO : confirmation.gross;
        this.fee = confirmation.fee == null ? BigDecimal.ZERO : confirmation.fee;
        this.tax = confirmation.tax == null ? BigDecimal.ZERO : confirmation.tax;
        this.net = confirmation.net == null ? BigDecimal.ZERO : confirmation.net;
        this.confirmation = confirmation;
    }

    public boolean isSuccess() {
        return this.success;
    }

    public boolean isPendingApproval() {
        return this.requestId != null && !this.requestId.isBlank();
    }

    public boolean isConfirmationRequired() {
        return this.confirmation != null;
    }

    public void sendMessage(final EconomyModule module, final CommandSender sender) {
        sendMessage(module, messageKey, sender, null);
    }

    public void sendMessage(final EconomyModule module, final CommandSender sender,
            final Consumer<PlaceholderContext.Builder> placeholders) {
        sendMessage(module, messageKey, sender, placeholders);
    }

    public void sendMessage(final EconomyModule module, final MessageLocale messageKey, final CommandSender sender,
            final Consumer<PlaceholderContext.Builder> placeholders) {
        module.sendPrefixed(
                messageKey,
                sender, b -> {
                    b
                            .with(EconomyPlaceholders.GROSS, () -> currency == null ? "0" : currency.format(gross))
                            .with(EconomyPlaceholders.AMOUNT, () -> currency == null ? "0" : currency.format(gross))
                            .with(EconomyPlaceholders.CURRENCY_ID, () -> currency == null ? "" : currency.id())
                            .with(EconomyPlaceholders.CURRENCY_NAME, () -> currency == null ? "" : currency.name())
                            .with(EconomyPlaceholders.CURRENCY_SYMBOL, () -> currency == null ? "" : currency.symbol())
                            .with(EconomyPlaceholders.NET, () -> currency == null ? "0" : currency.format(net))
                            .with(EconomyPlaceholders.TARGET, sender::getName)
                            .with(EconomyPlaceholders.FEE, () -> currency == null ? "0" : currency.format(fee))
                            .with(EconomyPlaceholders.TAX, () -> currency == null ? "0" : currency.format(tax))
                            .with(EconomyPlaceholders.TYPE, () -> type == null ? "" : type.name())
                            .with(EconomyPlaceholders.OPERATION, () -> type == null ? "" : type.name())
                            .with(EconomyPlaceholders.TRANSACTION_ID, () -> txId != null ? txId.toString() : "")
                            .with(EconomyPlaceholders.REQUEST_ID, () -> requestId != null ? requestId : "")
                            .with("%debit%", () -> currency == null ? "0" : currency.format(gross.add(fee)));
                    withPlaceholders(module, sender, b);
                    if (placeholders != null) {
                        placeholders.accept(b);
                    }
                });
    }

    public void withPlaceholders(final EconomyModule module, final CommandSender sender,
            final PlaceholderContext.Builder b) {
    }

    @SuppressWarnings("unchecked")
    public T withConfirmation(final ConfirmationPending confirmation) {
        this.confirmation = confirmation;
        return (T) this;
    }

    @SuppressWarnings("unchecked")
    public T withRequestId(final String requestId) {
        this.requestId = requestId;
        return (T) this;
    }

    @SuppressWarnings("unchecked")
    public T withTransactionId(final UUID txId) {
        this.txId = txId;
        return (T) this;
    }

    public static <T extends EconomyResult<T>> EconomyResult<T> fail(final MessageLocale message) {
        return new EconomyResult<T>(false, message, null, null, null, null, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public static <T extends EconomyResult<T>> EconomyResult<T> fail(final MessageLocale message,
            final TransactionType type,
            final UUID actorId, final String actorName,
            final Currency currency, final BigDecimal gross) {
        return new EconomyResult<>(false, message, type, actorId, actorName, currency, gross, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public static <T extends EconomyResult<T>> EconomyResult<T> fail(final MessageLocale message,
            final TransactionType type,
            final UUID actorId,
            final String actorName,
            final Currency currency, final BigDecimal gross, final BigDecimal fee, final BigDecimal tax,
            final BigDecimal net) {
        return new EconomyResult<>(false, message, type, actorId, actorName, currency, gross, fee, tax, net);
    }

    public static <T extends EconomyResult<T>> EconomyResult<T> fail(final MessageLocale message,
            final TransactionType type,
            final UUID actorId,
            final String actorName,
            final Currency currency, final BigDecimal gross, final BigDecimal net) {
        return new EconomyResult<>(false, message, type, actorId, actorName, currency, gross, BigDecimal.ZERO,
                BigDecimal.ZERO, net);
    }

    public static <T extends EconomyResult<T>> EconomyResult<T> ok(final TransactionType type, final UUID actorId,
            final String actorName, final Currency currency,
            final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net) {
        return new EconomyResult<>(true, null, type, actorId, actorName, currency, gross, fee, tax, net);
    }

    public static <T extends EconomyResult<T>> EconomyResult<T> ok(final TransactionType type, final UUID actorId,
            final String actorName, final Currency currency,
            final BigDecimal gross, final BigDecimal net) {
        return new EconomyResult<>(true, null, type, actorId, actorName, currency, gross, BigDecimal.ZERO,
                BigDecimal.ZERO, net);
    }

    public static <T extends EconomyResult<T>> EconomyResult<T> confirmation(final ConfirmationPending confirmation) {
        return new EconomyResult<>(false, confirmation);
    }

    public static <T extends EconomyResult<T>> EconomyResult<T> pendingApproval(final String requestId, final UUID from,
            final String fromName,
            final Currency currency, final BigDecimal gross, final BigDecimal fee, final BigDecimal tax,
            final BigDecimal net) {
        return new EconomyResult<>(true, EconomyLang.BANK_APPROVAL_PENDING,
                requestId, TransactionType.BANK_WITHDRAW,
                from,
                fromName,
                currency, gross, fee, tax, net);
    }

    public static class EconomyResultTransferPlayer extends EconomyResult<EconomyResultTransferPlayer> {
        public final UUID to;
        public final String toName;

        public EconomyResultTransferPlayer(final boolean success, final MessageLocale message,
                final TransactionType type, final UUID fromId, final String fromName, final UUID to,
                final String toName,
                final Currency currency, final BigDecimal gross, final BigDecimal fee, final BigDecimal tax,
                final BigDecimal net) {
            super(success, message, type, fromId, fromName, currency, gross, fee, tax, net);
            this.to = to;
            this.toName = toName;
        }

        public EconomyResultTransferPlayer(final boolean success, final ConfirmationPending confirmation, final UUID to,
                final String toName) {
            super(success, confirmation);
            this.to = to;
            this.toName = toName;
        }

        public void withPlaceholders(final EconomyModule module, final CommandSender sender,
                final PlaceholderContext.Builder b) {
            b.with(EconomyPlaceholders.TARGET, () -> toName);
        }

        public static EconomyResultTransferPlayer failed(final MessageLocale message,
                final UUID fromId, final String fromName, final UUID to, final String toName,
                final Currency currency, final BigDecimal gross, final BigDecimal fee, final BigDecimal tax,
                final BigDecimal net) {
            return new EconomyResultTransferPlayer(false, message, TransactionType.PAY,
                    fromId, fromName, to, toName,
                    currency, gross, fee, tax, net);
        }

        public static EconomyResultTransferPlayer failed(final MessageLocale message,
                final UUID fromId, final String fromName, final UUID to, final String toName,
                final Currency currency, final BigDecimal gross) {
            return new EconomyResultTransferPlayer(false, message, TransactionType.PAY,
                    fromId, fromName, to, toName,
                    currency, gross, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        public static EconomyResultTransferPlayer failed(final MessageLocale message,
                final PlayerAccount from, final PlayerAccount to,
                final Currency currency, final BigDecimal gross, final BigDecimal fee, final BigDecimal tax,
                final BigDecimal net) {
            return new EconomyResultTransferPlayer(false, message, TransactionType.PAY,
                    from.id(), from.name(), to.id(), to.name(),
                    currency, gross, fee, tax, net);
        }

        public static EconomyResultTransferPlayer failed(final MessageLocale message,
                final PlayerAccount from, final PlayerAccount to,
                final Currency currency, final BigDecimal gross) {
            return new EconomyResultTransferPlayer(false, message, TransactionType.PAY,
                    from.id(), from.name(), to.id(), to.name(),
                    currency, gross, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        public static EconomyResultTransferPlayer success(final MessageLocale message,
                final PlayerAccount from, final PlayerAccount to,
                final Currency currency, final BigDecimal gross, final BigDecimal fee, final BigDecimal tax,
                final BigDecimal net) {
            return new EconomyResultTransferPlayer(true, message, TransactionType.PAY,
                    from.id(), from.name(), to.id(), to.name(), currency, gross, fee, tax, net);
        }

        public static EconomyResultTransferPlayer confirmation(
                final ConfirmationPending confirmation, final PlayerAccount to) {
            return new EconomyResultTransferPlayer(false, confirmation, to.id(), to.name());
        }
    }

    public static class EconomyResultAdminTransfer extends EconomyResult<EconomyResultAdminTransfer> {

        public EconomyResultAdminTransfer(final boolean success, final MessageLocale message,
                final TransactionType type,
                final UUID actor, final String actorName, final Currency currency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net) {
            super(success, message, type, actor, actorName, currency, gross, fee, tax, net);
        }

        public static EconomyResultAdminTransfer failed(final MessageLocale message, final TransactionType type,
                final UUID actor, final String actorName,
                final Currency currency,
                final BigDecimal gross) {
            return new EconomyResultAdminTransfer(false, message,
                    type,
                    actor, actorName, currency, gross, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        public static EconomyResultAdminTransfer success(final MessageLocale message, final TransactionType type,
                final UUID actor, final String actorName, final Currency currency,
                final BigDecimal gross) {
            return new EconomyResultAdminTransfer(true, message,
                    type,
                    actor, actorName, currency, gross, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

    }

    public static class EconomyResultBankPlayerTransfer extends EconomyResult<EconomyResultBankPlayerTransfer> {
        public final BankAccount bank;

        public EconomyResultBankPlayerTransfer(final boolean success, final MessageLocale message,
                final TransactionType type,
                final UUID from, final String fromName,
                final BankAccount bank, final Currency currency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net) {
            super(success, message, type, from, fromName, currency, gross, fee, tax, net);
            this.bank = bank;
        }

        public EconomyResultBankPlayerTransfer(final boolean success, final MessageLocale message,
                final TransactionType type,
                final BankAccount bank,
                final BankWithdrawalRequest request) {
            super(success, message, type, request.account().id(), request.account().name(),
                    request.currency(), request.gross(), request.fee(), request.tax(), request.net());
            this.requestId = request.id();
            this.bank = bank;
        }

        public EconomyResultBankPlayerTransfer(final boolean success,
                final ConfirmationBankPlayerTransferPending confirmation) {
            super(success, confirmation);
            this.bank = confirmation.bank;
        }

        public void withPlaceholders(final EconomyModule module, final CommandSender sender,
                final PlaceholderContext.Builder b) {
            b.with(EconomyPlaceholders.BANK, () -> bank.name);
        }

        public static EconomyResultBankPlayerTransfer failedWithdraw(final MessageLocale message,
                final UUID from, final String fromName,
                final BankAccount bank, final Currency currency,
                final BigDecimal gross) {
            return new EconomyResultBankPlayerTransfer(false, message,
                    TransactionType.BANK_WITHDRAW,
                    from, fromName,
                    bank, currency, gross, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        public static EconomyResultBankPlayerTransfer failedWithdraw(final MessageLocale message,
                final UUID from, final String fromName,
                final BankAccount bank, final Currency currency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net) {
            return new EconomyResultBankPlayerTransfer(false, message,
                    TransactionType.BANK_WITHDRAW,
                    from, fromName,
                    bank, currency, gross, fee, tax, net);
        }

        public static EconomyResultBankPlayerTransfer successWithdraw(final MessageLocale message,
                final PlayerAccount from,
                final BankAccount bank, final Currency currency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net) {
            return new EconomyResultBankPlayerTransfer(true, message,
                    TransactionType.BANK_WITHDRAW,
                    from.id(), from.name(), bank, currency, gross, fee, tax, net);
        }

        public static EconomyResultBankPlayerTransfer failedDeposit(final MessageLocale message,
                final UUID fromId, final String fromName,
                final BankAccount bank, final Currency currency,
                final BigDecimal gross) {
            return new EconomyResultBankPlayerTransfer(false, message,
                    TransactionType.BANK_DEPOSIT,
                    fromId, fromName,
                    bank, currency, gross, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        public static EconomyResultBankPlayerTransfer failedDeposit(final MessageLocale message,
                final UUID fromId, final String fromName,
                final BankAccount bank, final Currency currency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net) {
            return new EconomyResultBankPlayerTransfer(false, message,
                    TransactionType.BANK_DEPOSIT,
                    fromId, fromName,
                    bank, currency, gross, fee, tax, net);
        }

        public static EconomyResultBankPlayerTransfer successDeposit(final MessageLocale message,
                final PlayerAccount from,
                final BankAccount bank, final Currency currency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net) {
            return new EconomyResultBankPlayerTransfer(true, message,
                    TransactionType.BANK_DEPOSIT,
                    from.id(), from.name(), bank, currency, gross, fee, tax, net);
        }

        public static EconomyResultBankPlayerTransfer failedRequest(final MessageLocale message,
                final BankAccount bank, final BankWithdrawalRequest request) {
            return new EconomyResultBankPlayerTransfer(false, message,
                    TransactionType.BANK_WITHDRAW,
                    bank, request);
        }

        public static EconomyResultBankPlayerTransfer successRequest(final MessageLocale message,
                final BankAccount bank, final BankWithdrawalRequest request) {
            return new EconomyResultBankPlayerTransfer(true, message,
                    TransactionType.BANK_WITHDRAW,
                    bank, request);
        }

        public static EconomyResultBankPlayerTransfer confirmation(
                final ConfirmationBankPlayerTransferPending confirmation) {
            return new EconomyResultBankPlayerTransfer(false, confirmation);
        }

        public static EconomyResultBankPlayerTransfer pendingApproval(final String requestId,
                final PlayerAccount account, final BankAccount bank,
                final Currency currency, final BigDecimal gross, final BigDecimal fee, final BigDecimal tax,
                final BigDecimal net) {
            return new EconomyResultBankPlayerTransfer(true, EconomyLang.BANK_APPROVAL_PENDING,
                    TransactionType.BANK_WITHDRAW,
                    account.id(),
                    account.name(),
                    bank,
                    currency, gross, fee, tax, net).withRequestId(requestId);
        }
    }

    public static class EconomyResultExchange extends EconomyResult<EconomyResultExchange> {
        public final Currency targetCurrency;
        public final BigDecimal spread;
        public final BigDecimal rate;

        public EconomyResultExchange(final boolean success, final MessageLocale message, final TransactionType type,
                final UUID actorId, final String actorName,
                final Currency currentCurrency, final Currency targetCurrency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net,
                final BigDecimal spread,
                final BigDecimal rate) {
            super(success, message, type, actorId, actorName, currentCurrency, gross, fee, tax, net);
            this.targetCurrency = targetCurrency;
            this.spread = spread == null ? BigDecimal.ZERO : spread;
            this.rate = rate == null ? BigDecimal.ZERO : rate;
        }

        public EconomyResultExchange(final boolean success, final ConfirmationExchangePending confirmation) {
            super(success, confirmation);
            this.targetCurrency = confirmation.targetCurrency;
            this.spread = confirmation.spread == null ? BigDecimal.ZERO : confirmation.spread;
            this.rate = confirmation.rate == null ? BigDecimal.ZERO : confirmation.rate;
        }

        public void withPlaceholders(final EconomyModule module, final CommandSender sender,
                final PlaceholderContext.Builder b) {
            b.with(EconomyPlaceholders.TARGET, () -> targetCurrency.name())
                    .with(EconomyPlaceholders.RATE, () -> rate.toPlainString())
                    .with(EconomyPlaceholders.SPREAD, () -> spread.toPlainString());
        }

        public static EconomyResultExchange failed(final MessageLocale message, final UUID actorId,
                final String actorName,
                final Currency currentCurrency, final Currency targetCurrency,
                final BigDecimal gross) {
            return new EconomyResultExchange(false, message,
                    TransactionType.EXCHANGE, actorId, actorName,
                    currentCurrency, targetCurrency, gross, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO);
        }

        public static EconomyResultExchange failed(final MessageLocale message, final PlayerAccount account,
                final Currency currentCurrency, final Currency targetCurrency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net,
                final BigDecimal spread,
                final BigDecimal rate) {
            return new EconomyResultExchange(false, message,
                    TransactionType.EXCHANGE, account.id(), account.name(),
                    currentCurrency, targetCurrency, gross, fee, tax, net, spread, rate);
        }

        public static EconomyResultExchange failed(final MessageLocale message, final PlayerAccount account,
                final Currency currentCurrency, final Currency targetCurrency,
                final BigDecimal gross) {
            return new EconomyResultExchange(false, message,
                    TransactionType.EXCHANGE,
                    account.id(), account.name(),
                    currentCurrency, targetCurrency, gross, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO);
        }

        public static EconomyResultExchange success(final MessageLocale message, final PlayerAccount account,
                final Currency currentCurrency, final Currency targetCurrency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net,
                final BigDecimal spread,
                final BigDecimal rate) {
            return new EconomyResultExchange(true, message,
                    TransactionType.EXCHANGE, account.id(), account.name(),
                    currentCurrency, targetCurrency, gross, fee, tax, net, spread, rate);
        }

        public static EconomyResultExchange confirmation(final ConfirmationExchangePending confirmation) {
            return new EconomyResultExchange(false, confirmation);
        }
    }

    public static class EconomyResultItemWithdraw extends EconomyResult<EconomyResultItemWithdraw> {

        public EconomyResultItemWithdraw(final boolean success, final MessageLocale message,
                final TransactionType type,
                final UUID actorId, final String actorName,
                final Currency currency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net) {
            super(success, message, type, actorId, actorName, currency, gross, fee, tax, net);
        }

        public EconomyResultItemWithdraw(final boolean success,
                final ConfirmationItemWithdrawPending confirmation) {
            super(success, confirmation);
        }

        public static EconomyResultItemWithdraw failed(final MessageLocale message, final UUID actorId,
                final String actorName,
                final Currency currency,
                final BigDecimal gross) {
            return new EconomyResultItemWithdraw(false, message,
                    TransactionType.ITEM_WITHDRAW, actorId, actorName,
                    currency, gross, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        public static EconomyResultItemWithdraw failed(final MessageLocale message, final UUID actorId,
                final String actorName,
                final Currency currency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net) {
            return new EconomyResultItemWithdraw(false, message,
                    TransactionType.ITEM_WITHDRAW, actorId, actorName,
                    currency, gross, fee, tax, net);
        }

        public static EconomyResultItemWithdraw confirmation(final ConfirmationItemWithdrawPending confirmation) {
            return new EconomyResultItemWithdraw(false, confirmation);
        }

        public static EconomyResultItemWithdraw success(final MessageLocale message, final UUID actorId,
                final String actorName,
                final Currency currency,
                final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net) {
            return new EconomyResultItemWithdraw(true, message,
                    TransactionType.ITEM_WITHDRAW, actorId, actorName,
                    currency, gross, fee, tax, net);
        }
    }
}
