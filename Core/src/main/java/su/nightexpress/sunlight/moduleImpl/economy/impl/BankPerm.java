package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.util.EnumSet;
import java.util.Locale;

public enum BankPerm {

    VIEW_BALANCE,
    DEPOSIT,
    WITHDRAW,
    INVITE,
    MANAGE_MEMBERS,
    MANAGE_ROLES,
    MANAGE_SETTINGS,
    VIEW_AUDIT,
    APPROVE_REQUESTS,
    TRANSFER;

    public static EnumSet<BankPerm> defaults(BankAccount.Role role) {
        return switch (role) {
            case OWNER -> EnumSet.allOf(BankPerm.class);
            case MANAGER -> EnumSet.of(VIEW_BALANCE, DEPOSIT, WITHDRAW, INVITE, MANAGE_MEMBERS, VIEW_AUDIT, APPROVE_REQUESTS, TRANSFER);
            case MEMBER -> EnumSet.of(VIEW_BALANCE, DEPOSIT);
        };
    }

    public static BankPerm fromInput(String input) {
        if (input == null) return null;
        String n = input.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        try { return BankPerm.valueOf(n); }
        catch (IllegalArgumentException ex) { return null; }
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
