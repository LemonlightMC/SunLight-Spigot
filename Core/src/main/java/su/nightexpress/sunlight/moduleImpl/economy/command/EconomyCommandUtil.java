package su.nightexpress.sunlight.moduleImpl.economy.command;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import dev.jorel.commandapi.arguments.Argument;
import dev.jorel.commandapi.arguments.ArgumentSuggestions;
import dev.jorel.commandapi.arguments.StringArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultBankPlayerTransfer;

import static su.nightexpress.nightcore.util.Placeholders.GENERIC_INPUT;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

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

    public static Set<String> currencyIds(final EconomyModule module) {
        return module.dataManager().getCurrencies().keySet();
    }

    public static Argument<String> bankArg(final EconomyModule module, final boolean allBanks) {
        return new StringArgument(ARG_BANK).replaceSuggestions(
                ArgumentSuggestions.stringCollection(info -> {
                    if (!allBanks && info.sender() instanceof final Player p) {
                        return module.bankService().bankNamesOf(p.getUniqueId());
                    }
                    return module.dataManager().getBanks().values().stream().map(bank -> bank.name()).toList();
                }));
    }

    public static Argument<String> currencyArg(final EconomyModule module) {
        return new StringArgument(ARG_CURRENCY)
                .replaceSuggestions(ArgumentSuggestions.stringCollection(info -> currencyIds(module)));
    }

    public static Argument<String> memberArg() {
        return new StringArgument(ARG_MEMBER)
                .replaceSuggestions(
                        ArgumentSuggestions.stringCollection(info -> CommandArgumentConstants.onlinePlayerNames()));
    }

    public static BankAccount resolveBank(final EconomyModule module, final CommandSender sender, final UUID target,
            final CommandArguments args) {
        final Object rawObj = args.get(ARG_BANK);
        if (rawObj == null || !(rawObj instanceof final String raw) || raw.isBlank()) {
            return module.bankService().primaryBank(target);
        }
        final BankAccount bank = module.bankService().resolveBank(sender, target, raw);
        if (bank == null) {
            module.sendPrefixed(EconomyLang.ERROR_BANK_NOT_FOUND, sender, b -> b.with(GENERIC_INPUT, () -> raw));
        }
        return bank;
    }

    public static Currency resolveCurrency(final EconomyModule module, final CommandSender sender,
            final CommandArguments args) {
        final Object rawObj = args.get(ARG_CURRENCY);
        if (rawObj == null || !(rawObj instanceof final String raw) || raw.isBlank()) {
            return module.service().resolveCurrency(null);
        }
        final Currency currency = module.service().resolveCurrency(raw);
        if (currency == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender,
                    b -> b.with(GENERIC_INPUT, () -> raw));
        }
        return currency;
    }

    public static String note(final CommandArguments args) {
        final Object rawObj = args.get(ARG_NOTE);
        if (rawObj == null) {
            return null;
        }
        if (rawObj instanceof final String raw) {
            final String trimmed = raw.trim();
            return trimmed.isEmpty() ? null : trimmed;
        }
        return String.valueOf(rawObj);
    }

    public static Currency resolveCurrency(final EconomyModule module, final CommandSender sender, final String id) {
        final Currency currency = module.service().resolveCurrency(id == null ? null : id);
        if (currency == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender,
                    b -> b.with(GENERIC_INPUT, () -> id == null ? "default" : id));
        }
        return currency;
    }

    public static boolean handleResult(final EconomyModule module, final CommandSender sender,
            final EconomyResult<?> result) {
        if (result == null || result.messageKey == null) {
            module.sendPrefixed(EconomyLang.ERROR_OPERATION_FAILED, sender);
            return true;
        }

        if (result.confirmation != null) {
            if (sender instanceof final Player player) {
                module.confirmationService().openConfirm(player, result.confirmation);
            } else {
                result.sendMessage(module, sender);
            }
            return true;
        }
        if (result.isPendingApproval()) {
            module.sendPrefixed(EconomyLang.BANK_APPROVAL_PENDING,
                    sender, b -> {
                        b.with("%request_id%", () -> result.requestId == null ? "?" : result.requestId)
                                .with(EconomyPlaceholders.GROSS,
                                        () -> result.currency.format(result.gross))
                                .with(EconomyPlaceholders.CURRENCY_NAME, result.currency::name);
                        if (result instanceof final EconomyResultBankPlayerTransfer bankResult) {
                            b.with("%bank%", () -> bankResult.bank.name());
                        }
                    });
        }
        if (!result.success) {
            result.sendMessage(module, sender);
            return true;
        }
        return false;
    }

    public static UUID resolvePlayerOrNotify(final EconomyModule module, final CommandSender sender,
            final String targetName) {
        final UUID uuid = module.service().resolvePlayerId(targetName);
        if (uuid != null) {
            return uuid;
        } else if (sender instanceof final Player player) {
            return player.getUniqueId();
        }
        module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                b -> b.with(GENERIC_INPUT, () -> targetName));
        return null;
    }

    public static Map<String, String> parseFlags(final String raw) {
        final Map<String, String> map = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return map;
        }
        final List<String> tokens = tokenize(raw);
        for (int i = 0; i < tokens.size(); i++) {
            final String token = tokens.get(i);
            if (!token.startsWith("--")) {
                continue;
            }
            final String body = token.substring(2);
            final String key;
            final String value;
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
        final List<String> tokens = new ArrayList<>();
        final StringBuilder current = new StringBuilder();
        boolean quoted = false;
        char quoteChar = 0;
        for (int i = 0; i < raw.length(); i++) {
            final char c = raw.charAt(i);
            if (quoted) {
                if (c == quoteChar) {
                    quoted = false;
                } else {
                    current.append(c);
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quoted = true;
                quoteChar = c;
                continue;
            }
            if (Character.isWhitespace(c)) {
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
                continue;
            }
            current.append(c);
        }
        if (current.length() > 0) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    public static int parseIntFlag(final Map<String, String> flags, final String key, final int def) {
        final String value = flags.get(key);
        if (value == null) {
            return def;
        }
        try {
            return Integer.parseInt(value);
        } catch (final Exception e) {
            return def;
        }
    }

    public static String flag(final Map<String, String> flags, final String... keys) {
        for (final String key : keys) {
            final String value = flags.get(key);
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    public static final class HistoryFilters {
        public int page = 1;
        public String currency;
        public String from;
        public String to;
        public String type;
        public boolean bankOnly;
        public String fromDate;
        public String toDate;
    }

    public static HistoryFilters parseHistoryFilters(final String raw) {
        final HistoryFilters result = new HistoryFilters();
        if (raw == null || raw.isBlank()) {
            return result;
        }

        final List<String> tokens = tokenize(raw.trim());
        for (int i = 0; i < tokens.size(); i++) {
            final String token = tokens.get(i);
            final String lower = token.toLowerCase(Locale.ROOT);

            if (lower.startsWith("--")) {
                final String key = lower.substring(2);
                final String inline = valueAfter(token, '=');
                final String value = inline != null ? inline : (i + 1 < tokens.size() ? tokens.get(++i) : null);
                applyHistoryFilter(result, key, value);
                continue;
            }

            final String inline = valueAfter(token, ':');
            final String eq = valueAfter(token, '=');
            final String sepValue = inline != null ? inline : eq;
            if (sepValue != null) {
                // final String key = lower.substring(0,
                // lower.indexOf(sepValue.startsWith(token) ? ':' : (token.indexOf('=') >= 0 ?
                // '=' : ':')));
                final int sep = token.indexOf(':') >= 0 ? token.indexOf(':') : token.indexOf('=');
                applyHistoryFilter(result, token.substring(0, sep).toLowerCase(Locale.ROOT), sepValue);
                continue;
            }

            if (isInteger(token)) {
                result.page = Integer.parseInt(token);
                continue;
            }

            // Back-compat-friendly shorthand: lone value -> page or currency
            if (result.currency == null) {
                result.to = token;
            }
        }

        return result;
    }

    private static void applyHistoryFilter(final HistoryFilters result, final String key, String value) {
        if (key == null || key.isBlank()) {
            return;
        }
        value = value != null && value.isBlank() ? null : value;
        switch (key) {
            case "page", "p" -> {
                if (value != null && isInteger(value)) {
                    result.page = Integer.parseInt(value);
                }
            }
            case "currency", "cur", "c" -> result.currency = value;
            case "from", "payer", "sender" -> result.from = value;
            case "to", "receiver", "target" -> result.to = value;
            case "type", "t" -> result.type = value;
            case "bank", "bankonly" -> result.bankOnly = value == null || value.isBlank() || Boolean.parseBoolean(value)
                    || "1".equals(value) || "yes".equalsIgnoreCase(value);
            case "fromdate", "since", "after", "datefrom" -> result.fromDate = value;
            case "todate", "until", "before", "dateto" -> result.toDate = value;
            default -> {
            }
        }
    }

    private static String valueAfter(final String token, final char separator) {
        final int index = token.indexOf(separator);
        if (index < 0 || index + 1 >= token.length()) {
            return null;
        }
        return token.substring(index + 1);
    }

    private static boolean isInteger(final String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    public static Long parseHistoryDate(final String value, final boolean endOfDay) {
        if (value == null || value.isBlank()) {
            return null;
        }
        final String raw = value.trim();
        if (isInteger(raw)) {
            try {
                return Long.parseLong(raw);
            } catch (final NumberFormatException ignored) {
                return null;
            }
        }
        final java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        final String[] patterns = { "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm:ss",
                "yyyy-MM-dd'T'HH:mm" };
        for (final String pattern : patterns) {
            try {
                final java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern(pattern);
                final java.time.LocalDateTime ldt = java.time.LocalDateTime.parse(raw, fmt);
                return ldt.atZone(zone).toInstant().toEpochMilli();
            } catch (final Exception ignored) {
            }
        }
        try {
            final java.time.LocalDate date = java.time.LocalDate.parse(raw,
                    java.time.format.DateTimeFormatter.ISO_LOCAL_DATE);
            if (endOfDay) {
                return date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L;
            }
            return date.atStartOfDay(zone).toInstant().toEpochMilli();
        } catch (final Exception ignored) {
        }
        return null;
    }
}
