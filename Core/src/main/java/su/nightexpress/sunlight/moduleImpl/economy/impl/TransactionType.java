package su.nightexpress.sunlight.moduleImpl.economy.impl;

public enum TransactionType {

    PAY(true),
    ADMIN_GIVE(false),
    ADMIN_TAKE(false),
    ADMIN_SET(false),
    ADMIN_RESET(false),
    EXCHANGE(true),
    DEPOSIT(true),
    WITHDRAW(true),
    BANK_DEPOSIT(true),
    BANK_WITHDRAW(true),
    BANK_TRANSFER(true),
    ITEM_WITHDRAW(false),
    ITEM_REDEEM(true),
    INTEREST(false),
    FEE(false),
    TAX(false),
    SALARY(false),
    OTHER(false);

    private final boolean alertable;

    TransactionType(final boolean alertable) {
        this.alertable = alertable;
    }

    public boolean isAlertable() {
        return this.alertable;
    }

    public boolean isBank() {
        return this == BANK_DEPOSIT || this == BANK_WITHDRAW || this == BANK_TRANSFER;
    }
}
