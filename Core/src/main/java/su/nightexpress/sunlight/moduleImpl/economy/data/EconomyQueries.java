package su.nightexpress.sunlight.moduleImpl.economy.data;

import com.google.gson.reflect.TypeToken;
import su.nightexpress.nightcore.db.statement.RowMapper;
import su.nightexpress.nightcore.db.statement.template.InsertStatement;
import su.nightexpress.nightcore.db.statement.template.SelectStatement;
import su.nightexpress.nightcore.db.statement.template.UpdateStatement;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankInvite;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankWithdrawalRequest;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.lang.reflect.Type;
import java.util.*;

import static su.nightexpress.sunlight.moduleImpl.economy.data.EconomyColumns.*;

public class EconomyQueries {

    private static final Type MAP_SD = new TypeToken<Map<String, Double>>(){}.getType();
    private static final Type MAP_SS = new TypeToken<Map<String, String>>(){}.getType();
    private static final Type MAP_SO = new TypeToken<Map<String, Object>>(){}.getType();
    private static final Type LIST_INVITES = new TypeToken<List<BankInvite>>(){}.getType();
    private static final Type LIST_REQUESTS = new TypeToken<List<BankWithdrawalRequest>>(){}.getType();
    private static final Type MAP_MEMBER_PERMS = new TypeToken<Map<String, List<String>>>(){}.getType();

    private static Map<String, Object> meta(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try { Map<String, Object> m = DataHandler.GSON.fromJson(json, MAP_SO); return m == null ? new LinkedHashMap<>() : m; } catch (Exception e) { return new LinkedHashMap<>(); }
    }
    private static double d(Object o, double def) { try { return o == null ? def : Double.parseDouble(String.valueOf(o)); } catch (Exception e) { return def; } }
    private static long l(Object o, long def) { try { return o == null ? def : Long.parseLong(String.valueOf(o)); } catch (Exception e) { return def; } }
    private static String s(Object o, String def) { return o == null ? def : String.valueOf(o); }

    public static final RowMapper<Currency> CURRENCY_LOADER = rs -> {
        try {
            String id = rs.getString(CURRENCY_ID.getName());
            if (id == null) return null;
            Currency c = new Currency(id,
                    rs.getString(CURRENCY_NAME.getName()),
                    rs.getString(CURRENCY_NAME_PLURAL.getName()),
                    rs.getString(CURRENCY_SYMBOL.getName()),
                    rs.getString(CURRENCY_FORMAT.getName()),
                    rs.getBoolean(CURRENCY_DECIMALS.getName()),
                    rs.getBoolean(CURRENCY_PRIMARY.getName()),
                    rs.getBoolean(CURRENCY_ENABLED.getName()),
                    rs.getBoolean(CURRENCY_EXCHANGE.getName()),
                    rs.getBoolean(CURRENCY_LEADERBOARD.getName()),
                    rs.getDouble(CURRENCY_START.getName()),
                    rs.getDouble(CURRENCY_MIN.getName()),
                    rs.getDouble(CURRENCY_MAX.getName()));
            Map<String, Object> m = meta(rs.getString(CURRENCY_META.getName()));
            c.setExchangeRate(d(m.get("exchangeRate"), 1D));
            c.setExchangeSpreadPercent(d(m.get("exchangeSpreadPercent"), 0D));
            c.setPayFeePercent(d(m.get("payFeePercent"), -1D));
            c.setPayFeeFixed(d(m.get("payFeeFixed"), -1D));
            c.setPayTaxPercent(d(m.get("payTaxPercent"), -1D));
            c.setExchangeFeePercent(d(m.get("exchangeFeePercent"), -1D));
            c.setDepositFeePercent(d(m.get("depositFeePercent"), -1D));
            c.setWithdrawFeePercent(d(m.get("withdrawFeePercent"), -1D));
            c.setMinPayAmount(d(m.get("minPayAmount"), -1D));
            c.setMaxPayAmount(d(m.get("maxPayAmount"), -1D));
            c.setMinExchangeAmount(d(m.get("minExchangeAmount"), -1D));
            c.setMaxExchangeAmount(d(m.get("maxExchangeAmount"), -1D));
            c.setMinWithdrawAmount(d(m.get("minWithdrawAmount"), -1D));
            c.setMaxWithdrawAmount(d(m.get("maxWithdrawAmount"), -1D));
            c.setTransferPermission(s(m.get("transferPermission"), ""));
            c.setReceivePermission(s(m.get("receivePermission"), ""));
            c.setOwnPermission(s(m.get("ownPermission"), ""));
            c.setExpiresAt(l(m.get("expiresAt"), 0L));
            return c;
        } catch (Exception e) { return null; }
    };

    private static String currencyMeta(Currency c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("exchangeRate", c.getExchangeRate());
        m.put("exchangeSpreadPercent", c.getExchangeSpreadPercent());
        m.put("payFeePercent", c.getPayFeePercent());
        m.put("payFeeFixed", c.getPayFeeFixed());
        m.put("payTaxPercent", c.getPayTaxPercent());
        m.put("exchangeFeePercent", c.getExchangeFeePercent());
        m.put("depositFeePercent", c.getDepositFeePercent());
        m.put("withdrawFeePercent", c.getWithdrawFeePercent());
        m.put("minPayAmount", c.getMinPayAmount());
        m.put("maxPayAmount", c.getMaxPayAmount());
        m.put("minExchangeAmount", c.getMinExchangeAmount());
        m.put("maxExchangeAmount", c.getMaxExchangeAmount());
        m.put("minWithdrawAmount", c.getMinWithdrawAmount());
        m.put("maxWithdrawAmount", c.getMaxWithdrawAmount());
        m.put("transferPermission", c.getTransferPermission());
        m.put("receivePermission", c.getReceivePermission());
        m.put("ownPermission", c.getOwnPermission());
        m.put("expiresAt", c.getExpiresAt());
        return DataHandler.GSON.toJson(m);
    }

    public static final InsertStatement<Currency> INSERT_CURRENCY = InsertStatement.builder(Currency.class)
            .setString(CURRENCY_ID, Currency::getId)
            .setString(CURRENCY_NAME, Currency::getName)
            .setString(CURRENCY_NAME_PLURAL, Currency::getNamePlural)
            .setString(CURRENCY_SYMBOL, Currency::getSymbol)
            .setString(CURRENCY_FORMAT, Currency::getFormat)
            .setBoolean(CURRENCY_DECIMALS, Currency::isDecimals)
            .setBoolean(CURRENCY_PRIMARY, Currency::isPrimary)
            .setBoolean(CURRENCY_ENABLED, Currency::isEnabled)
            .setBoolean(CURRENCY_EXCHANGE, Currency::isExchangeAllowed)
            .setBoolean(CURRENCY_LEADERBOARD, Currency::isLeaderboardEnabled)
            .setDouble(CURRENCY_START, Currency::getStartBalance)
            .setDouble(CURRENCY_MIN, Currency::getMinBalance)
            .setDouble(CURRENCY_MAX, Currency::getMaxBalance)
            .setString(CURRENCY_META, EconomyQueries::currencyMeta)
            .build();

    public static final UpdateStatement<Currency> UPDATE_CURRENCY = InsertStatement.builder(Currency.class) // not used directly
            .build() == null ? null : null; // placeholder not needed

    public static final SelectStatement<Currency> SELECT_CURRENCY = SelectStatement.builder(CURRENCY_LOADER).build();

    public static final RowMapper<EconomyAccount> ACCOUNT_LOADER = rs -> {
        try {
            String uuidRaw = rs.getString(ACCOUNT_ID.getName());
            if (uuidRaw == null) return null;
            UUID id = UUID.fromString(uuidRaw);
            EconomyAccount acc = new EconomyAccount(id, rs.getString(ACCOUNT_NAME.getName()));
            acc.setPayEnabled(rs.getBoolean(ACCOUNT_PAY.getName()));
            acc.setBaltopHidden(rs.getBoolean(ACCOUNT_BALTOP_HIDDEN.getName()));
            String json = rs.getString(ACCOUNT_BALANCES.getName());
            if (json != null && !json.isBlank()) {
                Map<String, Double> bals = DataHandler.GSON.fromJson(json, MAP_SD);
                if (bals != null) bals.forEach((k,v) -> acc.setBalance(k, v == null ? 0D : v));
            }
            Map<String, Object> m = meta(rs.getString(ACCOUNT_META.getName()));
            acc.setFrozen(Boolean.parseBoolean(String.valueOf(m.getOrDefault("frozen", false))));
            acc.setTrustedOnly(Boolean.parseBoolean(String.valueOf(m.getOrDefault("trustedOnly", false))));
            Object tr = m.get("trusted");
            if (tr instanceof Collection<?> col) {
                for (Object o : col) { try { acc.addTrusted(UUID.fromString(String.valueOf(o))); } catch (Exception ignored) {} }
            }
            Object dt = m.get("dailyTotals");
            if (dt instanceof Map<?,?> map) {
                Map<String, Double> mm = new LinkedHashMap<>();
                for (Map.Entry<?,?> e : map.entrySet()) mm.put(String.valueOf(e.getKey()), d(e.getValue(), 0D));
                acc.setDailyTotals(mm);
            }
            Object dc = m.get("dailyCounts");
            if (dc instanceof Map<?,?> map) {
                Map<String, Integer> mm = new LinkedHashMap<>();
                for (Map.Entry<?,?> e : map.entrySet()) { try { mm.put(String.valueOf(e.getKey()), Integer.parseInt(String.valueOf(e.getValue()))); } catch (Exception ignored) {} }
                acc.setDailyCounts(mm);
            }
            Object cd = m.get("cooldowns");
            if (cd instanceof Map<?,?> map) {
                Map<String, Long> mm = new LinkedHashMap<>();
                for (Map.Entry<?,?> e : map.entrySet()) mm.put(String.valueOf(e.getKey()), l(e.getValue(), 0L));
                acc.setCooldowns(mm);
            }
            acc.setSelectedBankId(s(m.get("selectedBankId"), ""));
            acc.pruneOldDaily();
            acc.markClean();
            return acc;
        } catch (Exception e) { return null; }
    };

    private static String accountMeta(EconomyAccount a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("frozen", a.isFrozen());
        m.put("trustedOnly", a.isTrustedOnly());
        m.put("trusted", a.getTrusted().stream().map(UUID::toString).toList());
        a.pruneOldDaily();
        m.put("dailyTotals", a.getDailyTotals());
        m.put("dailyCounts", a.getDailyCounts());
        m.put("cooldowns", a.getCooldowns());
        m.put("selectedBankId", a.getSelectedBankId() == null ? "" : a.getSelectedBankId());
        return DataHandler.GSON.toJson(m);
    }

    public static final InsertStatement<EconomyAccount> INSERT_ACCOUNT = InsertStatement.builder(EconomyAccount.class)
            .setUUID(ACCOUNT_ID, EconomyAccount::getOwnerId)
            .setString(ACCOUNT_NAME, EconomyAccount::getOwnerName)
            .setBoolean(ACCOUNT_PAY, EconomyAccount::isPayEnabled)
            .setBoolean(ACCOUNT_BALTOP_HIDDEN, EconomyAccount::isBaltopHidden)
            .setString(ACCOUNT_BALANCES, a -> DataHandler.GSON.toJson(a.getBalances()))
            .setString(ACCOUNT_META, EconomyQueries::accountMeta)
            .build();

    public static final SelectStatement<EconomyAccount> SELECT_ACCOUNT = SelectStatement.builder(ACCOUNT_LOADER).build();

    public static final RowMapper<BankAccount> BANK_LOADER = rs -> {
        try {
            String id = rs.getString(BANK_ID.getName());
            String ownerRaw = rs.getString(BANK_OWNER.getName());
            if (id == null || ownerRaw == null) return null;
            BankAccount bank = new BankAccount(id, rs.getString(BANK_NAME.getName()), UUID.fromString(ownerRaw));
            String memJson = rs.getString(BANK_MEMBERS.getName());
            if (memJson != null && !memJson.isBlank()) {
                Map<String, String> mem = DataHandler.GSON.fromJson(memJson, MAP_SS);
                if (mem != null) {
                    for (Map.Entry<String, String> e : mem.entrySet()) {
                        try { bank.setMember(UUID.fromString(e.getKey()), BankAccount.Role.valueOf(e.getValue())); } catch (Exception ignored) {}
                    }
                }
            }
            String balJson = rs.getString(BANK_BALANCES.getName());
            if (balJson != null && !balJson.isBlank()) {
                Map<String, Double> bals = DataHandler.GSON.fromJson(balJson, MAP_SD);
                if (bals != null) bals.forEach((k,v) -> bank.setBalance(k, v == null ? 0D : v));
            }
            Map<String, Object> m = meta(rs.getString(BANK_META.getName()));
            try { bank.setType(BankAccount.Type.valueOf(s(m.get("type"), "PERSONAL"))); } catch (Exception ignored) {}
            bank.setFrozen(Boolean.parseBoolean(String.valueOf(m.getOrDefault("frozen", false))));
            bank.setDailyWithdrawLimit(d(m.get("dailyWithdrawLimit"), -1D));
            bank.setDailyDepositLimit(d(m.get("dailyDepositLimit"), -1D));
            bank.setApprovalThreshold(d(m.get("approvalThreshold"), -1D));
            Object mlim = m.get("memberDailyWithdrawLimit");
            if (mlim instanceof Map<?,?> map) {
                for (Map.Entry<?,?> e : map.entrySet()) {
                    try { bank.setMemberDailyWithdrawLimit(UUID.fromString(String.valueOf(e.getKey())), d(e.getValue(), -1D)); } catch (Exception ignored) {}
                }
            }
            Object mperms = m.get("memberPerms");
            if (mperms instanceof Map<?,?> map) {
                for (Map.Entry<?,?> e : map.entrySet()) {
                    try {
                        UUID uid = UUID.fromString(String.valueOf(e.getKey()));
                        if (e.getValue() instanceof List<?> list) {
                            java.util.EnumSet<BankPerm> set = java.util.EnumSet.noneOf(BankPerm.class);
                            for (Object o : list) {
                                BankPerm p = BankPerm.fromInput(String.valueOf(o));
                                if (p != null) set.add(p);
                            }
                            if (!set.isEmpty()) bank.setPerms(uid, set);
                        }
                    } catch (Exception ignored) {}
                }
            }
            Object invitesObj = m.get("invites");
            if (invitesObj != null) {
                try {
                    List<BankInvite> invites = DataHandler.GSON.fromJson(DataHandler.GSON.toJson(invitesObj), LIST_INVITES);
                    bank.setInvites(invites);
                } catch (Exception ignored) {}
            }
            Object reqObj = m.get("withdrawalRequests");
            if (reqObj != null) {
                try {
                    List<BankWithdrawalRequest> reqs = DataHandler.GSON.fromJson(DataHandler.GSON.toJson(reqObj), LIST_REQUESTS);
                    bank.setWithdrawalRequests(reqs);
                } catch (Exception ignored) {}
            }
            Object audit = m.get("auditLog");
            if (audit instanceof List<?> list) {
                List<String> entries = new ArrayList<>();
                for (Object o : list) entries.add(String.valueOf(o));
                bank.setAuditLog(entries);
            }
            Object dwt = m.get("dailyWithdrawTotals");
            if (dwt instanceof Map<?,?> map) {
                Map<String, Double> mm = new LinkedHashMap<>();
                for (Map.Entry<?,?> e : map.entrySet()) mm.put(String.valueOf(e.getKey()), d(e.getValue(), 0D));
                bank.setDailyWithdrawTotals(mm);
            }
            Object ddt = m.get("dailyDepositTotals");
            if (ddt instanceof Map<?,?> map) {
                Map<String, Double> mm = new LinkedHashMap<>();
                for (Map.Entry<?,?> e : map.entrySet()) mm.put(String.valueOf(e.getKey()), d(e.getValue(), 0D));
                bank.setDailyDepositTotals(mm);
            }
            Object mdwt = m.get("memberDailyWithdrawTotals");
            if (mdwt instanceof Map<?,?> map) {
                Map<String, Double> mm = new LinkedHashMap<>();
                for (Map.Entry<?,?> e : map.entrySet()) mm.put(String.valueOf(e.getKey()), d(e.getValue(), 0D));
                bank.setMemberDailyWithdrawTotals(mm);
            }
            bank.pruneOldDaily();
            bank.pruneExpired();
            bank.markClean();
            return bank;
        } catch (Exception e) { return null; }
    };

    private static String bankMeta(BankAccount b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", b.getType().name());
        m.put("frozen", b.isFrozen());
        m.put("dailyWithdrawLimit", b.getDailyWithdrawLimit());
        m.put("dailyDepositLimit", b.getDailyDepositLimit());
        m.put("approvalThreshold", b.getApprovalThreshold());
        Map<String, Double> mlim = new LinkedHashMap<>();
        b.getMemberDailyWithdrawLimit().forEach((u,v)->mlim.put(u.toString(), v));
        m.put("memberDailyWithdrawLimit", mlim);
        Map<String, List<String>> perms = new LinkedHashMap<>();
        for (UUID memberId : b.getMembers().keySet()) {
            java.util.EnumSet<BankPerm> set = b.getPerms(memberId);
            perms.put(memberId.toString(), set.stream().map(BankPerm::name).toList());
        }
        m.put("memberPerms", perms);
        b.pruneOldDaily();
        b.pruneExpired();
        m.put("auditLog", b.getAuditLog());
        m.put("dailyWithdrawTotals", b.getDailyWithdrawTotals());
        m.put("dailyDepositTotals", b.getDailyDepositTotals());
        m.put("memberDailyWithdrawTotals", b.getMemberDailyWithdrawTotals());
        m.put("invites", b.getInvites());
        m.put("withdrawalRequests", b.getWithdrawalRequests());
        return DataHandler.GSON.toJson(m);
    }

    public static final InsertStatement<BankAccount> INSERT_BANK = InsertStatement.builder(BankAccount.class)
            .setString(BANK_ID, BankAccount::getId)
            .setString(BANK_NAME, BankAccount::getName)
            .setUUID(BANK_OWNER, BankAccount::getOwnerId)
            .setString(BANK_MEMBERS, b -> {
                Map<String,String> m = new LinkedHashMap<>();
                b.getMembers().forEach((u,r)->m.put(u.toString(), r.name()));
                return DataHandler.GSON.toJson(m);
            })
            .setString(BANK_BALANCES, b -> DataHandler.GSON.toJson(b.getBalances()))
            .setString(BANK_META, EconomyQueries::bankMeta)
            .build();

    public static final SelectStatement<BankAccount> SELECT_BANK = SelectStatement.builder(BANK_LOADER).build();

    public static final RowMapper<TransactionRecord> TX_LOADER = rs -> {
        try {
            String id = rs.getString(TX_ID.getName());
            if (id == null) return null;
            TransactionType type;
            try { type = TransactionType.valueOf(rs.getString(TX_TYPE.getName())); } catch (Exception e) { type = TransactionType.OTHER; }
            return new TransactionRecord(id,
                    rs.getLong(TX_TIME.getName()),
                    rs.getString(TX_SERVER.getName()),
                    type,
                    rs.getString(TX_ACTOR_ID.getName()),
                    rs.getString(TX_ACTOR_NAME.getName()),
                    rs.getString(TX_SOURCE.getName()),
                    rs.getString(TX_TARGET.getName()),
                    rs.getString(TX_CURRENCY.getName()),
                    rs.getDouble(TX_GROSS.getName()),
                    rs.getDouble(TX_FEE.getName()),
                    rs.getDouble(TX_TAX.getName()),
                    rs.getDouble(TX_NET.getName()),
                    rs.getString(TX_STATUS.getName()),
                    rs.getString(TX_REASON.getName()));
        } catch (Exception e) { return null; }
    };

    public static final InsertStatement<TransactionRecord> INSERT_TX = InsertStatement.builder(TransactionRecord.class)
            .setString(TX_ID, TransactionRecord::id)
            .setLong(TX_TIME, TransactionRecord::timestamp)
            .setString(TX_SERVER, TransactionRecord::serverId)
            .setString(TX_TYPE, r -> r.type().name())
            .setString(TX_ACTOR_ID, TransactionRecord::actorId)
            .setString(TX_ACTOR_NAME, TransactionRecord::actorName)
            .setString(TX_SOURCE, TransactionRecord::sourceId)
            .setString(TX_TARGET, TransactionRecord::targetId)
            .setString(TX_CURRENCY, TransactionRecord::currencyId)
            .setDouble(TX_GROSS, TransactionRecord::gross)
            .setDouble(TX_FEE, TransactionRecord::fee)
            .setDouble(TX_TAX, TransactionRecord::tax)
            .setDouble(TX_NET, TransactionRecord::net)
            .setString(TX_STATUS, TransactionRecord::status)
            .setString(TX_REASON, TransactionRecord::reason)
            .build();

    public static final SelectStatement<TransactionRecord> SELECT_TX = SelectStatement.builder(TX_LOADER).build();
}
