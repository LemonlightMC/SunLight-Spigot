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

    public static BankPerm fromInput(final String input) {
        if (input == null) {
            return null;
        }
        final String n = input.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        try {
            return BankPerm.valueOf(n);
        } catch (final IllegalArgumentException ex) {
            return null;
        }
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public enum Role {
        OWNER(EnumSet.allOf(BankPerm.class)),
        MANAGER(EnumSet.of(VIEW_BALANCE, DEPOSIT, WITHDRAW, INVITE, MANAGE_MEMBERS, VIEW_AUDIT,
                APPROVE_REQUESTS, TRANSFER)),
        MEMBER(EnumSet.of(VIEW_BALANCE, DEPOSIT));

        public static EnumSet<BankPerm> defaults(final Role role) {
            return role == null ? EnumSet.noneOf(BankPerm.class) : role.defaults();
        }

        public static boolean hasPerm(final Role role, final BankPerm perm) {
            return role == null ? false : perm != null && role.defaults().contains(perm);
        }

        private final EnumSet<BankPerm> perms;

        private Role(final EnumSet<BankPerm> perms) {
            this.perms = perms;
        }

        public EnumSet<BankPerm> defaults() {
            return perms;
        }

        public boolean hasPerm(final BankPerm perm) {
            return perm != null && perms.contains(perm);
        }
    }
}
