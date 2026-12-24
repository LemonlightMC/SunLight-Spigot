package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

public enum BankPerm {

    VIEW_BALANCE("View Balance"),
    DEPOSIT("Deposit"),
    WITHDRAW("Withdraw"),
    INVITE("Invite"),
    MANAGE_MEMBERS("Manage Members"),
    MANAGE_ROLES("Manage Roles"),
    MANAGE_SETTINGS("Manage Settings"),
    VIEW_AUDIT("View Audit"),
    APPROVE_REQUESTS("Approve Requests"),
    TRANSFER("Transfer");

    private final String displayName;

    private BankPerm(final String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public static List<String> displayNames;

    public static List<String> displayNames() {
        if (displayNames == null) {
            List<String> list = new ArrayList<>();
            for (BankPerm role : BankPerm.values()) {
                list.add(role.displayName);
            }
            displayNames = list;
        }
        return displayNames;
    }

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
        OWNER("Owner", EnumSet.allOf(BankPerm.class)),
        MANAGER("Manager", EnumSet.of(VIEW_BALANCE, DEPOSIT, WITHDRAW, INVITE, MANAGE_MEMBERS, VIEW_AUDIT,
                APPROVE_REQUESTS, TRANSFER)),
        MEMBER("Member", EnumSet.of(VIEW_BALANCE, DEPOSIT));

        public static EnumSet<BankPerm> defaults(final Role role) {
            return role == null ? EnumSet.noneOf(BankPerm.class) : role.defaults();
        }

        public static boolean hasPerm(final Role role, final BankPerm perm) {
            return role == null ? false : perm != null && role.defaults().contains(perm);
        }

        public static List<String> displayNames() {
            if (displayNames == null) {
                List<String> list = new ArrayList<>();
                for (Role role : Role.values()) {
                    list.add(role.displayName);
                }
                displayNames = list;
            }
            return displayNames;
        }

        public static Role from(final String name) {
            if (name == null || name.isEmpty()) {
                return Role.MEMBER;
            }
            try {
                return valueOf(name.toUpperCase(Locale.ROOT));
            } catch (Exception e) {
                return null;
            }
        }

        public static List<String> displayNames;

        private final EnumSet<BankPerm> perms;
        private final String displayName;

        private Role(final String displayName, final EnumSet<BankPerm> perms) {
            this.perms = perms;
            this.displayName = displayName;
        }

        public String displayName() {
            return displayName;
        }

        public EnumSet<BankPerm> defaults() {
            return perms;
        }

        public boolean hasPerm(final BankPerm perm) {
            return perm != null && perms.contains(perm);
        }
    }
}
