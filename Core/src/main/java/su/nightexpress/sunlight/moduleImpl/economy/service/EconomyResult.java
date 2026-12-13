package su.nightexpress.sunlight.moduleImpl.economy.service;

import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.service.ConfirmationService.ConfirmationPending;

public class EconomyResult {

    public static enum EconomyResultMessage {
        ERROR(EconomyLang.ERROR_OPERATION_FAILED),
        NO_PERMISSION(EconomyLang.ERROR_NO_PERMISSION),
        INSUFFICIENT_FUNDS(EconomyLang.ERROR_INSUFFICIENT_FUNDS),
        SELF_PAY(EconomyLang.ERROR_SELF_PAY),
        PAY_DISABLED(EconomyLang.ERROR_PAY_DISABLED),
        FROZEN(EconomyLang.ERROR_FROZEN),
        TARGET_FROZEN(EconomyLang.ERROR_FROZEN),
        MAX_BALANCE(EconomyLang.ERROR_MAX_BALANCE),
        MIN_BALANCE(EconomyLang.ERROR_MIN_BALANCE),
        LIMIT_EXCEEDED(EconomyLang.ERROR_LIMIT_EXCEEDED),
        DAILY_LIMIT_EXCEEDED(EconomyLang.ERROR_DAILY_LIMIT),
        COOLDOWN_ACTIVE(EconomyLang.ERROR_COOLDOWN),
        TRUSTED(EconomyLang.ERROR_ALREADY_EXISTS),
        NOT_TRUSTED(EconomyLang.ERROR_NOT_TRUSTED),
        APPROVAL_REQUIRED(EconomyLang.ERROR_APPROVAL),
        APPROVAL_PENDING(EconomyLang.BANK_APPROVAL_PENDING),
        EXCHANGE_DISABLED(EconomyLang.ERROR_EXCHANGE_DISABLED),
        NOT_ONLINE(EconomyLang.ERROR_TARGET_NOT_FOUND),
        NOT_FOUND(EconomyLang.ERROR_NOT_FOUND),
        NOT_PENDING(EconomyLang.ERROR_NOT_PENDING),
        NOT_MEMBER(EconomyLang.ERROR_NO_PERMISSION),
        NOT_OWNER(EconomyLang.ERROR_NO_PERMISSION),
        INVALID_CURRENCY(EconomyLang.ERROR_UNKNOWN_CURRENCY),
        INVALID_ACCOUNT(EconomyLang.ERROR_NOT_FOUND),
        INVALID_AMOUNT(EconomyLang.ERROR_INVALID_AMOUNT),
        INVALID_BANK(EconomyLang.ERROR_BANK_NOT_FOUND),
        BANK_FROZEN(EconomyLang.ERROR_BANK_FROZEN),
        BANK_LIMIT(EconomyLang.ERROR_BANK_LIMIT),
        BANK_ALREADY_EXISTS(EconomyLang.ERROR_ALREADY_EXISTS),
        BANK_ALREADY_MEMBER(EconomyLang.ERROR_ALREADY_EXISTS),
        BANK_ALREADY_TRUSTED(EconomyLang.ERROR_ALREADY_EXISTS),
        BANK_NOT_EXISTS(EconomyLang.ERROR_BANK_NOT_FOUND),
        BANK_NOT_SELECTED(EconomyLang.ERROR_BANK_NOT_FOUND);

        private final MessageLocale message;

        EconomyResultMessage(final MessageLocale message) {
            this.message = message;
        }

        public MessageLocale message() {
            return this.message;
        }

    }

    public final boolean success;
    public final EconomyResultMessage message;
    public final Double amount;
    public final Double beforeBalance;
    public final Double currentBalance;
    public final ConfirmationPending pending;

    private EconomyResult(final boolean success, final EconomyResultMessage message, final double amount,
            final double beforeBalance, final double currentBalance) {
        this.success = success;
        this.message = message;
        this.amount = amount;
        this.beforeBalance = beforeBalance;
        this.currentBalance = currentBalance;
        this.pending = null;
    }

    private EconomyResult(final boolean success, final EconomyResultMessage message, final ConfirmationPending pending) {
        this.success = success;
        this.message = message;
        this.amount = 0d;
        this.beforeBalance = 0d;
        this.currentBalance = 0d;
        this.pending = pending;
    }

    public static EconomyResult ok() {
        return new EconomyResult(true, null, 0, 0, 0);
    }

    public static EconomyResult ok(final double amount, final double beforeBalance, final double currentBalance) {
        return new EconomyResult(true, null, amount, beforeBalance, currentBalance);
    }

    public static EconomyResult ok(final EconomyResultMessage message) {
        return new EconomyResult(true, message, 0, 0, 0);
    }

    public static EconomyResult ok(final EconomyResultMessage message, final double amount, final double beforeBalance,
            final double currentBalance) {
        return new EconomyResult(true, message, amount, beforeBalance, currentBalance);
    }

    public static EconomyResult confirm(final EconomyResultMessage message, final ConfirmationPending pending) {
        return new EconomyResult(true, message, pending);
    }

    public static EconomyResult warn(final EconomyResultMessage message) {
        return new EconomyResult(false, message, 0, 0, 0);
    }

    public static EconomyResult warn(final EconomyResultMessage message, final double amount,
            final double beforeBalance,
            final double currentBalance) {
        return new EconomyResult(false, message, amount, beforeBalance, currentBalance);
    }

    public static EconomyResult fail(final EconomyResultMessage message) {
        return new EconomyResult(false, message, 0, 0, 0);
    }

    public static EconomyResult fail(final EconomyResultMessage message, final double amount,
            final double beforeBalance,
            final double currentBalance) {
        return new EconomyResult(false, message, amount, beforeBalance, currentBalance);
    }
}
