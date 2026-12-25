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
    ITEM_WITHDRAW(false),
    ITEM_REDEEM(true),
    INTEREST(false),
    FEE(false),
    TAX(false),
    SALARY(false),
    OTHER(false);

    public final boolean shouldAlert;

    private TransactionType(final boolean shouldAlert) {
        this.shouldAlert = shouldAlert;
    }

}
