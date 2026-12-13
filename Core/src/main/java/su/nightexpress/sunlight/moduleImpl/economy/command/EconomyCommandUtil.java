package su.nightexpress.sunlight.moduleImpl.economy.command;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;

import java.util.*;

import static su.nightexpress.nightcore.util.Placeholders.GENERIC_INPUT;

public final class EconomyCommandUtil {

    public static final String ARG_CURRENCY = "currency";
    public static final String ARG_AMOUNT = "amount";
    public static final String ARG_FROM = "from";
    public static final String ARG_TO = "to";
    public static final String ARG_PAGE = "page";
    public static final String ARG_BANK = "bank";
    public static final String ARG_ROLE = "role";
    public static final String ARG_NAME = "name";
    public static final String ARG_RATE = "rate";
    public static final String ARG_ID = "id";
    public static final String ARG_MEMBER = "member";
    public static final String ARG_PLAYER = "player";
    public static final String ARG_LIMIT_TYPE = "type";
    public static final String ARG_VALUE = "value";
    public static final String ARG_TYPE = "bankType";
    public static final String ARG_PERM = "perm";
    public static final String ARG_ENABLED = "enabled";
    public static final String ARG_FILTERS = "filters";
    public static final String ARG_NOTE = "note";

    private EconomyCommandUtil() {
    }

    public static List<String> currencyIds(final EconomyModule module) {
        return new ArrayList<>(module.dataManager().getCurrencies().keySet());
    }

    public static List<String> bankIds(final EconomyModule module, final Player player) {
        if (player == null)
            return new ArrayList<>(module.dataManager().getBanks().keySet());
        return module.banksOf(player.getUniqueId()).stream().map(BankAccount::id).toList();
    }

    public static Currency currencyOrDefault(final EconomyModule module, final EconomyService service,
            final CommandSender sender, final String id) {
        final Currency currency = service.resolveCurrency(id == null ? null : id);
        if (currency == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender,
                    b -> b.with(GENERIC_INPUT, () -> id == null ? "default" : id));
        }
        return currency;
    }

    public static Optional<BankAccount> primaryBank(final EconomyModule module, final Player player) {
        return Optional.ofNullable(module.primaryBank(player));
    }

    public static Optional<BankAccount> primaryBankOrOpen(final EconomyModule module, final Player player) {
        Optional<BankAccount> bankOpt = primaryBank(module, player);
        if (bankOpt.isEmpty()) {
            module.openBank(player);
            bankOpt = primaryBank(module, player);
        }
        return bankOpt;
    }

    public static BankAccount resolveBankArg(final EconomyModule module, final Player player, final String bankArg) {
        if (bankArg == null || bankArg.isBlank())
            return module.primaryBank(player);
        final BankAccount bank = module.resolveBank(player, bankArg);
        if (bank == null) {
            module.sendPrefixed(EconomyLang.ERROR_BANK_NOT_FOUND, player, b -> b.with(GENERIC_INPUT, () -> bankArg));
        }
        return bank;
    }

    public static BankAccount resolveBankArgOrOpen(final EconomyModule module, final Player player,
            final String bankArg) {
        if (bankArg == null || bankArg.isBlank()) {
            final Optional<BankAccount> bankOpt = primaryBankOrOpen(module, player);
            return bankOpt.orElse(null);
        }
        return resolveBankArg(module, player, bankArg);
    }

    public static Map<String, String> parseFlags(final String raw) {
        final Map<String, String> map = new LinkedHashMap<>();
        if (raw == null || raw.isBlank())
            return map;
        final List<String> tokens = tokenize(raw);
        for (int i = 0; i < tokens.size(); i++) {
            final String t = tokens.get(i);
            if (!t.startsWith("--"))
                continue;
            final String body = t.substring(2);
            String key;
            String value;
            final int eq = body.indexOf('=');
            if (eq >= 0) {
                key = body.substring(0, eq).toLowerCase(Locale.ROOT);
                value = body.substring(eq + 1);
            } else {
                key = body.toLowerCase(Locale.ROOT);
                if (i + 1 < tokens.size() && !tokens.get(i + 1).startsWith("--")) {
                    value = tokens.get(++i);
                } else {
                    value = "true";
                }
            }
            map.put(key, value);
        }
        return map;
    }

    private static List<String> tokenize(final String raw) {
        final List<String> out = new ArrayList<>();
        final StringBuilder cur = new StringBuilder();
        boolean quote = false;
        char quoteChar = 0;
        for (int i = 0; i < raw.length(); i++) {
            final char c = raw.charAt(i);
            if (quote) {
                if (c == quoteChar) {
                    quote = false;
                } else
                    cur.append(c);
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = true;
                quoteChar = c;
                continue;
            }
            if (Character.isWhitespace(c)) {
                if (cur.length() > 0) {
                    out.add(cur.toString());
                    cur.setLength(0);
                }
                continue;
            }
            cur.append(c);
        }
        if (cur.length() > 0)
            out.add(cur.toString());
        return out;
    }

    public static int parseIntFlag(final Map<String, String> flags, final String key, final int def) {
        final String v = flags.get(key);
        if (v == null)
            return def;
        try {
            return Integer.parseInt(v);
        } catch (final Exception e) {
            return def;
        }
    }

    public static String flag(final Map<String, String> flags, final String... keys) {
        for (final String k : keys) {
            final String v = flags.get(k);
            if (v != null && !v.isBlank())
                return v;
        }
        return null;
    }

    public static void sendConfirm(final EconomyModule module, final Player player, final Currency currency,
            final String operation, final EconomyService.OperationResult result) {
        module.confirmationService().openConfirm(player, result.confirmation);
        module.sendPrefixed(EconomyLang.ERROR_CONFIRM_REQUIRED, player, b -> b
                .with(EconomyPlaceholders.OPERATION, () -> operation)
                .with(EconomyPlaceholders.CURRENCY_NAME, () -> currency.name())
                .with(EconomyPlaceholders.GROSS, () -> currency.format(result.gross))
                .with(EconomyPlaceholders.FEE, () -> currency.format(result.fee))
                .with(EconomyPlaceholders.TAX, () -> currency.format(result.tax))
                .with(EconomyPlaceholders.NET, () -> currency.format(result.net)));
    }

    public static void handleFail(final EconomyModule module, final EconomyService service, final Player player,
            final Currency currency, final EconomyService.OperationResult result, final String targetName) {
        final String key = result.messageKey == null ? "FAIL" : result.messageKey;
        switch (key) {
            case "SELF" -> module.sendPrefixed(EconomyLang.ERROR_SELF_PAY, player);
            case "FUNDS" -> module.sendPrefixed(EconomyLang.ERROR_INSUFFICIENT_FUNDS, player, b -> b
                    .with(EconomyPlaceholders.AMOUNT, () -> currency.format(0))
                    .with(EconomyPlaceholders.CURRENCY_NAME, () -> currency.name())
                    .with(EconomyPlaceholders.BALANCE,
                            () -> currency.format(service.getAccount(player.getUniqueId())
                                    .getBalance(currency.id()))));
            case "PAY_DISABLED" -> module.sendPrefixed(EconomyLang.ERROR_PAY_DISABLED, player,
                    b -> b.with(EconomyPlaceholders.TARGET,
                            () -> targetName == null ? "target" : targetName));
            case "AMOUNT" -> module.sendPrefixed(EconomyLang.ERROR_INVALID_AMOUNT, player,
                    b -> b.with(GENERIC_INPUT, () -> "amount"));
            case "LIMIT" -> module.sendPrefixed(EconomyLang.ERROR_LIMIT_EXCEEDED, player);
            case "DAILY_LIMIT" -> module.sendPrefixed(EconomyLang.ERROR_DAILY_LIMIT, player);
            case "COOLDOWN" -> module.sendPrefixed(EconomyLang.ERROR_COOLDOWN, player);
            case "FROZEN", "TARGET_FROZEN" -> module.sendPrefixed(EconomyLang.ERROR_FROZEN, player);
            case "BANK_FROZEN" -> module.sendPrefixed(EconomyLang.ERROR_BANK_FROZEN, player);
            case "NOT_TRUSTED" -> module.sendPrefixed(EconomyLang.ERROR_NOT_TRUSTED, player,
                    b -> b.with(EconomyPlaceholders.TARGET,
                            () -> targetName == null ? "target" : targetName));
            case "APPROVAL_REQUIRED", "APPROVAL_PENDING" -> module.sendPrefixed(EconomyLang.ERROR_APPROVAL, player);
            case "EXCHANGE_DISABLED" -> module.sendPrefixed(EconomyLang.ERROR_EXCHANGE_DISABLED, player);
            case "OFFLINE" -> module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, player,
                    b -> b.with(GENERIC_INPUT, () -> targetName == null ? "offline" : targetName));
            case "NO_PERMISSION" -> module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, player);
            case "NOT_FOUND" -> module.sendPrefixed(EconomyLang.ERROR_NOT_FOUND, player);
            case "NOT_PENDING" -> module.sendPrefixed(EconomyLang.ERROR_NOT_PENDING, player);
            default -> module.sendPrefixed(EconomyLang.ERROR_OPERATION_FAILED, player);
        }
    }

    public static void handleFail(final EconomyModule module, final EconomyService service, final CommandSender sender,
            final Currency currency, final EconomyService.OperationResult result, final String targetName) {
        if (sender instanceof final Player player) {
            handleFail(module, service, player, currency, result, targetName);
            return;
        }
        sender.sendMessage("§cFailed: " + result.messageKey);
    }

    public static UUID resolvePlayerOrNotify(final EconomyModule module, final EconomyService service,
            final CommandSender sender, final String targetName) {
        final Optional<UUID> opt = service.resolvePlayerId(targetName);
        if (opt.isEmpty()) {
            module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                    b -> b.with(GENERIC_INPUT, () -> targetName));
            return null;
        }
        return opt.get();
    }
}
