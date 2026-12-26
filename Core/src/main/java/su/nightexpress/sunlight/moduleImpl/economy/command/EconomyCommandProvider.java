package su.nightexpress.sunlight.moduleImpl.economy.command;

import java.math.BigDecimal;
import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.DoubleArgument;
import dev.jorel.commandapi.arguments.GreedyStringArgument;
import dev.jorel.commandapi.executors.CommandArguments;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.command.CommandArgumentConstants.Target;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultExchange;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultItemWithdraw;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultTransferPlayer;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PayRequest;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;
import su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService;
import su.nightexpress.sunlight.utils.Utils;

import static su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandUtil.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class EconomyCommandProvider extends CommandProvider<EconomyModule> {

    private final EconomyService service;

    public EconomyCommandProvider(final EconomyModule module) {
        super(module, "economy");
        this.service = module.service();
    }

    @Override
    public void setup() {
        // The "economy" root (alias "eco") and its admin subcommands are registered by
        // AdminCommandProvider.

        register(new CommandAPICommand("balance")
                .withFullDescription(EconomyLang.COMMAND_BALANCE_DESC.text())
                .withPermission(EconomyPerms.COMMAND_BALANCE)
                .withAliases("bal", "money")
                .withOptionalArguments(
                        CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)),
                        CommandArgumentConstants.targetArgument())
                .executes(this::balance));

        register(new CommandAPICommand("wallet")
                .withFullDescription(EconomyLang.COMMAND_WALLET_DESC.text())
                .withPermission(EconomyPerms.COMMAND_WALLET)
                .withRequirement(s -> s instanceof Player)
                .executesPlayer((player, args) -> {
                    module.openWallet(player);
                    return 1;
                }));

        register(new CommandAPICommand("pay")
                .withFullDescription(EconomyLang.COMMAND_PAY_DESC.text())
                .withPermission(EconomyPerms.COMMAND_PAY)
                .withRequirement(s -> s instanceof Player)
                .withArguments(
                        CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                info -> CommandArgumentConstants.onlinePlayerNames()),
                        new DoubleArgument(ARG_AMOUNT, 0.01D))
                .withOptionalArguments(CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)))
                .executesPlayer(this::pay));

        register(new CommandAPICommand("paytoggle")
                .withPermission(EconomyPerms.COMMAND_PAY_TOGGLE)
                .withRequirement(s -> s instanceof Player)
                .executesPlayer((p, args) -> {
                    final PlayerAccount acc = service.getAccount(p.getUniqueId());
                    acc.setPayEnabled(!acc.isPayEnabled());
                    acc.markDirty();
                    module.dataManager().saveAccount(acc);
                    module.sendPrefixed(acc.isPayEnabled() ? EconomyLang.PAY_TOGGLE_ON : EconomyLang.PAY_TOGGLE_OFF, p);
                    return 1;
                }));

        register(new CommandAPICommand("baltoptoggle")
                .withPermission(EconomyPerms.COMMAND_BALTOP_TOGGLE)
                .withRequirement(s -> s instanceof Player)
                .executesPlayer((p, args) -> {
                    final PlayerAccount acc = service.getAccount(p.getUniqueId());
                    acc.setBaltopHidden(!acc.isBaltopHidden());
                    acc.markDirty();
                    module.dataManager().saveAccount(acc);
                    service.rebuildBaltop();
                    module.sendPrefixed(
                            acc.isBaltopHidden() ? EconomyLang.BALTOP_TOGGLE_ON : EconomyLang.BALTOP_TOGGLE_OFF, p);
                    return 1;
                }));

        register(new CommandAPICommand("trust")
                .withPermission(EconomyPerms.COMMAND_PAY_TOGGLE)
                .withRequirement(s -> s instanceof Player)
                .withArguments(CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                        info -> CommandArgumentConstants.onlinePlayerNames()))
                .executes((sender, args) -> {
                    final Player p = (Player) sender;
                    final String targetName = (String) args.get(CommandArgumentConstants.PLAYER);
                    final UUID targetId = resolvePlayerOrNotify(module, p, targetName);
                    if (targetId == null)
                        return 0;

                    final PlayerAccount acc = service.getAccount(p.getUniqueId());
                    if (acc.isTrusted(targetId))
                        acc.removeTrusted(targetId);
                    else
                        acc.addTrusted(targetId);

                    module.sendPrefixed(
                            acc.isTrusted(targetId) ? EconomyLang.TRUSTED_ADDED : EconomyLang.TRUSTED_REMOVED,
                            p, b -> b.with(EconomyPlaceholders.TARGET, () -> targetName));
                    return 1;
                }));

        register(new CommandAPICommand("trustedmode")
                .withPermission(EconomyPerms.COMMAND_PAY_TOGGLE)
                .withRequirement(s -> s instanceof Player)
                .executesPlayer((p, args) -> {
                    final PlayerAccount acc = service.getAccount(p.getUniqueId());
                    acc.setTrustedOnly(!acc.isTrustedOnly());
                    acc.markDirty();
                    module.dataManager().saveAccount(acc);
                    module.sendPrefixed(EconomyLang.TRUSTED_MODE, p,
                            b -> b.with("%state%", () -> acc.isTrustedOnly() ? "ON" : "OFF"));
                    return 1;
                }));

        register(new CommandAPICommand("baltop")
                .withFullDescription(EconomyLang.COMMAND_BALTOP_DESC.text())
                .withPermission(EconomyPerms.COMMAND_BALTOP)
                .withAliases("balancetop")
                .withOptionalArguments(CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)))
                .executes(this::baltop));

        register(new CommandAPICommand("exchange")
                .withFullDescription(EconomyLang.COMMAND_EXCHANGE_DESC.text())
                .withPermission(EconomyPerms.COMMAND_EXCHANGE)
                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                .withArguments(
                        CommandArgumentConstants.string(ARG_FROM, info -> currencyIds(module)),
                        CommandArgumentConstants.string(ARG_TO, info -> currencyIds(module)),
                        new DoubleArgument(ARG_AMOUNT, 0.01D))
                .executes(this::exchange));

        register(new CommandAPICommand("confirm")
                .withPermission(EconomyPerms.COMMAND_CONFIRM)
                .withRequirement(s -> s instanceof Player)
                .executesPlayer((player, args) -> {
                    final boolean ok = module.confirmationService().confirm(player.getUniqueId());
                    if (!ok) {
                        module.sendPrefixed(EconomyLang.ERROR_OPERATION_FAILED, player);
                    }
                    return ok ? 1 : 0;
                }));

        register(new CommandAPICommand("transactions")
                .withFullDescription(EconomyLang.COMMAND_HISTORY_DESC.text())
                .withPermission(EconomyPerms.COMMAND_HISTORY)
                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                .withOptionalArguments(new GreedyStringArgument(ARG_FILTERS))
                .executes(this::history));

        register(new CommandAPICommand("payrequest")
                .withPermission(EconomyPerms.COMMAND_PAYREQUEST)
                .withArguments(
                        CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                info -> CommandArgumentConstants.onlinePlayerNames()),
                        new DoubleArgument(ARG_AMOUNT, 0.01D))
                .withOptionalArguments(CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)))
                .withOptionalArguments(CommandArgumentConstants.targetArgument())
                .executes(this::payRequest));

        register(new CommandAPICommand("payrequests")
                .withPermission(EconomyPerms.COMMAND_PAYREQUEST)
                .withOptionalArguments(
                        CommandArgumentConstants.string(CommandArgumentConstants.PLAYER, info -> List.of()),
                        CommandArgumentConstants.targetArgument())
                .executes(this::payRequestsList));

        register(new CommandAPICommand("payaccept")
                .withPermission(EconomyPerms.COMMAND_PAY)
                .withOptionalArguments(
                        CommandArgumentConstants.string(CommandArgumentConstants.PLAYER, info -> List.of()),
                        CommandArgumentConstants.targetArgument())
                .executes(this::payAccept));

        register(new CommandAPICommand("paydeny")
                .withPermission(EconomyPerms.COMMAND_PAYREQUEST)
                .withOptionalArguments(
                        CommandArgumentConstants.string(CommandArgumentConstants.PLAYER, info -> List.of()),
                        CommandArgumentConstants.targetArgument())
                .executes(this::payDeny));

        register(new CommandAPICommand("fees")
                .withPermission(EconomyPerms.COMMAND_FEES)
                .executes(this::fees));

        register(new CommandAPICommand("limits")
                .withPermission(EconomyPerms.COMMAND_LIMITS)
                .executes(this::limitsInfo));

        register(new CommandAPICommand("itemwithdraw")
                .withPermission(EconomyPerms.COMMAND_ITEM_WITHDRAW)
                .withRequirement(s -> s instanceof Player)
                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                .withOptionalArguments(CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)))
                .executesPlayer(this::itemWithdraw));
    }

    private int balance(final CommandSender sender, final CommandArguments args) {
        final Currency currency = resolveCurrency(module, sender, args);
        if (currency == null) {
            return 0;
        }
        final Target target = CommandArgumentConstants.target(module, sender, args,
                EconomyPerms.COMMAND_BALANCE_OTHERS);
        if (target == null) {
            return 1;
        }

        final String formatted = currency.format(service.getAccount(target.targetId()).getBalance(currency));
        if (target.isSameAsSender()) {
            module.sendPrefixed(EconomyLang.BALANCE_SELF, sender, b -> b
                    .with(EconomyPlaceholders.BALANCE, () -> formatted)
                    .with(EconomyPlaceholders.CURRENCY_NAME, currency::name));
        } else {
            module.sendPrefixed(EconomyLang.BALANCE_OTHER, sender, b -> b
                    .with(EconomyPlaceholders.PLAYER, () -> target.targetName())
                    .with(EconomyPlaceholders.BALANCE, () -> formatted)
                    .with(EconomyPlaceholders.CURRENCY_NAME, currency::name));
        }
        return 1;
    }

    private int pay(final Player player, final CommandArguments args) {
        final Target target = CommandArgumentConstants.target(module, player,
                (String) args.get(CommandArgumentConstants.PLAYER), null);
        if (target == null) {
            return 1;
        }
        if (target.isSameAsSender()) {
            module.sendPrefixed(EconomyLang.ERROR_OPERATION_FAILED, player);
            return 0;
        }

        final Currency currency = resolveCurrency(module, player, args);
        if (currency == null) {
            return 0;
        }

        final EconomyResultTransferPlayer res = service.pay(
                player.getUniqueId(),
                player.getName(),
                target.targetId(),
                target.targetName(),
                currency,
                BigDecimal.valueOf((Double) args.get(ARG_AMOUNT)),
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));

        if (handleResult(module, player, res)) {
            return 1;
        }
        module.sendPrefixed(EconomyLang.PAY_SENT, player, b -> b
                .with(EconomyPlaceholders.TARGET, () -> target
                        .targetName())
                .with(EconomyPlaceholders.CURRENCY_NAME, currency::name)
                .with(EconomyPlaceholders.GROSS, () -> currency.format(res.gross))
                .with(EconomyPlaceholders.FEE, () -> currency.format(res.fee))
                .with(EconomyPlaceholders.TAX, () -> currency.format(res.tax))
                .with(EconomyPlaceholders.NET, () -> currency.format(res.net)));

        final Player tp = target.targetPlayer();
        if (tp != null) {
            module.sendPrefixed(EconomyLang.PAY_RECEIVED, tp, b -> b
                    .with(EconomyPlaceholders.PLAYER, player::getName)
                    .with(EconomyPlaceholders.CURRENCY_NAME, currency::name)
                    .with(EconomyPlaceholders.NET, () -> currency.format(res.net)));
        }
        return 1;
    }

    private int baltop(final CommandSender sender, final CommandArguments args) {
        final Currency currency = resolveCurrency(module, sender, args);
        if (currency == null) {
            return 0;
        }

        final var list = service.getBaltop(currency.id());
        module.sendPrefixed(EconomyLang.BALTOP_HEADER, sender,
                b -> b.with("%currency%", currency::namePlural));
        int i = 1;
        for (final var e : list) {
            final int rank = i;
            module.sendPrefixed(EconomyLang.BALTOP_ENTRY, sender, b -> b
                    .with("%rank%", () -> String.valueOf(rank))
                    .with("%player%", () -> Utils.nameOf(e.getKey()))
                    .with("%balance%", () -> currency.format(e.getValue())));
            i++;
        }
        if (list.isEmpty())
            module.sendPrefixed(EconomyLang.BALTOP_EMPTY, sender);
        return 1;
    }

    private int exchange(final CommandSender sender, final CommandArguments args) {
        final Target target = CommandArgumentConstants.target(module, sender, args,
                EconomyPerms.COMMAND_EXCHANGE_OTHER);
        if (target == null) {
            return 1;
        }
        final Currency from = resolveCurrency(module, sender, (String) args.get(ARG_FROM));
        final Currency to = resolveCurrency(module, sender, (String) args.get(ARG_TO));

        final EconomyResultExchange result = service.exchange(
                target.targetId(),
                target.targetName(), from, to,
                BigDecimal.valueOf((Double) args.get(ARG_AMOUNT)),
                sender.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                sender.hasPermission(EconomyPerms.BYPASS_FEE) || sender.hasPermission(EconomyPerms.BYPASS_TAX));

        if (handleResult(module, sender, result)) {
            return 1;
        }
        module.sendPrefixed(EconomyLang.EXCHANGE_DONE,
                sender, b -> b
                        .with(EconomyPlaceholders.GROSS, () -> from.format(result.gross))
                        .with(EconomyPlaceholders.CURRENCY_NAME, from::name)
                        .with(EconomyPlaceholders.NET, () -> to.format(result.net))
                        .with(EconomyPlaceholders.TARGET, to::name)
                        .with(EconomyPlaceholders.FEE, () -> from.format(result.fee))
                        .with("%rate%", () -> String.format(Locale.US, "%.6f", result.rate))
                        .with("%spread%", () -> to.format(result.spread))
                        .with("%debit%", () -> from.format(result.gross.add(result.fee))));
        return 1;
    }

    private int history(final CommandSender sender, final CommandArguments args) {
        final Target target = CommandArgumentConstants.target(module, sender, args,
                EconomyPerms.COMMAND_HISTORY_OTHERS);
        if (target == null) {
            return 1;
        }

        final String raw = (String) args.getOptional(ARG_FILTERS).orElse("");
        final HistoryFilters parsed = parseHistoryFilters(raw);

        UUID fromId = null;
        if (parsed.from != null && !parsed.from.isBlank()) {
            fromId = this.service.resolvePlayerId(parsed.from);
            if (fromId == null) {
                this.module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender);
                return 0;
            }
        }

        UUID toId = null;
        if (parsed.to != null && !parsed.to.isBlank()) {
            toId = this.service.resolvePlayerId(parsed.to);
            if (toId == null) {
                this.module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender);
                return 0;
            }
        }

        TransactionType type = null;
        if (parsed.type != null && !parsed.type.isBlank()) {
            try {
                type = TransactionType.valueOf(parsed.type.trim().toUpperCase(Locale.ROOT));
            } catch (final IllegalArgumentException ex) {
                this.module.sendPrefixed(EconomyLang.HISTORY_INVALID_TYPE, sender,
                        b -> b.with("%type%", () -> parsed.type));
                return 0;
            }
        }

        String currencyId = null;
        if (parsed.currency != null && !parsed.currency.isBlank()) {
            final Currency resolved = this.module.dataManager().getCurrency(parsed.currency);
            if (resolved == null) {
                this.module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender);
                return 0;
            }
            currencyId = resolved.id();
        }

        final Long fromTs = parseHistoryDate(parsed.fromDate, false);
        if (parsed.fromDate != null && !parsed.fromDate.isBlank() && fromTs == null) {
            this.module.sendPrefixed(EconomyLang.HISTORY_INVALID_DATE, sender, b -> b.with("%value%", () -> parsed.fromDate));
            return 0;
        }
        final Long toTs = parseHistoryDate(parsed.toDate, true);
        if (parsed.toDate != null && !parsed.toDate.isBlank() && toTs == null) {
            this.module.sendPrefixed(EconomyLang.HISTORY_INVALID_DATE, sender, b -> b.with("%value%", () -> parsed.toDate));
            return 0;
        }

        final HistoryService.Filter filter = new HistoryService.Filter(
                target.targetId(),
                currencyId,
                fromId,
                toId,
                type,
                parsed.bankOnly,
                fromTs,
                toTs);

        this.module.openHistory(sender, filter, Math.max(1, parsed.page));
        return 1;
    }

    private static final class HistoryFilters {
        private int page = 1;
        private String currency;
        private String from;
        private String to;
        private String type;
        private boolean bankOnly;
        private String fromDate;
        private String toDate;
    }

    private static HistoryFilters parseHistoryFilters(final String raw) {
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
                final String key = lower.substring(0, lower.indexOf(sepValue.startsWith(token) ? ':' : (token.indexOf('=') >= 0 ? '=' : ':')));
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
                result.currency = token;
            }
        }

        return result;
    }

    private static void applyHistoryFilter(final HistoryFilters result, final String key, final String value) {
        if (key == null || key.isBlank()) {
            return;
        }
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
            case "bank", "bankonly" -> result.bankOnly = value == null || value.isBlank() || Boolean.parseBoolean(value) || "1".equals(value) || "yes".equalsIgnoreCase(value);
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

    private static List<String> tokenize(final String raw) {
        final List<String> tokens = new ArrayList<>();
        final StringBuilder current = new StringBuilder();
        boolean quoted = false;
        char quote = 0;
        for (int i = 0; i < raw.length(); i++) {
            final char ch = raw.charAt(i);
            if (quoted) {
                if (ch == quote) {
                    quoted = false;
                } else {
                    current.append(ch);
                }
                continue;
            }
            if (ch == '"' || ch == '\'') {
                quoted = true;
                quote = ch;
                continue;
            }
            if (Character.isWhitespace(ch)) {
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
                continue;
            }
            current.append(ch);
        }
        if (current.length() > 0) {
            tokens.add(current.toString());
        }
        return tokens;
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

    private static Long parseHistoryDate(final String value, final boolean endOfDay) {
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
        final String[] patterns = {"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm"};
        for (final String pattern : patterns) {
            try {
                final java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern(pattern);
                final java.time.LocalDateTime ldt = java.time.LocalDateTime.parse(raw, fmt);
                return ldt.atZone(zone).toInstant().toEpochMilli();
            } catch (final Exception ignored) {
            }
        }
        try {
            final java.time.LocalDate date = java.time.LocalDate.parse(raw, java.time.format.DateTimeFormatter.ISO_LOCAL_DATE);
            if (endOfDay) {
                return date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L;
            }
            return date.atStartOfDay(zone).toInstant().toEpochMilli();
        } catch (final Exception ignored) {
        }
        return null;
    }

    private int itemWithdraw(final CommandSender sender, final CommandArguments args) {
        final Target target = CommandArgumentConstants.target(module, sender, args,
                EconomyPerms.COMMAND_ITEM_WITHDRAW_OTHERS);
        if (target == null) {
            return 1;
        }
        final Currency currency = resolveCurrency(module, sender, args);
        if (currency == null)
            return 0;

        final EconomyResultItemWithdraw result = service.withdrawToItem(
                target.targetId(), target.targetName(),
                currency, BigDecimal.valueOf((Double) args.get(ARG_AMOUNT)),
                sender.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                sender.hasPermission(EconomyPerms.BYPASS_FEE) || sender.hasPermission(EconomyPerms.BYPASS_TAX));

        if (handleResult(module, sender, result)) {
            return 1;
        }
        result.sendMessage(module, sender);
        return 1;
    }

    private int payRequest(final CommandSender sender, final CommandArguments args) {
        final Target target = CommandArgumentConstants.target(module, sender, args,
                EconomyPerms.COMMAND_PAYREQUEST_OTHERS);
        if (target == null) {
            return 1;
        }
        final Currency currency = resolveCurrency(module, sender, args);
        if (currency == null) {
            return 0;
        }
        if (target.isSameAsSender()) {
            module.sendPrefixed(EconomyLang.ERROR_SELF_PAY, sender);
            return 0;
        }
        final PayRequest reqest = service.createPayRequest(
                target.senderId(), sender.getName(),
                target.targetId(), target.targetName(),
                currency, BigDecimal.valueOf((Double) args.get(ARG_AMOUNT)));

        reqest.sendMessage(module, EconomyLang.PAYREQUEST_SENT, sender);
        final Player targetPlayer = target.targetPlayer();
        if (targetPlayer != null) {
            reqest.sendMessage(module, EconomyLang.PAYREQUEST_RECEIVED, targetPlayer);
        }
        return 1;
    }

    private int payRequestsList(final CommandSender sender, final CommandArguments args) {
        final Target target = CommandArgumentConstants.target(module, sender, args,
                EconomyPerms.COMMAND_PAYREQUEST_OTHERS);
        if (target == null) {
            return 1;
        }
        final List<PayRequest> list = service.getPayRequests(target.targetId());
        if (list == null || list.isEmpty()) {
            module.sendPrefixed(EconomyLang.PAYREQUEST_NONE, sender);
            return 1;
        }
        module.sendPrefixed(EconomyLang.PAYREQUEST_LIST_HEADER, sender,
                b -> b.with("%count%", () -> String.valueOf(list.size())));
        for (final PayRequest request : list) {
            request.sendMessage(module, EconomyLang.PAYREQUEST_LIST_ENTRY, sender);
        }
        return 1;
    }

    private int payAccept(final CommandSender sender, final CommandArguments args) {
        final Target target = CommandArgumentConstants.target(module, sender, args,
                EconomyPerms.COMMAND_PAYREQUEST_OTHERS);
        if (target == null) {
            return 1;
        }
        final UUID fromId = resolvePlayerOrNotify(module, sender, (String) args.get(CommandArgumentConstants.PLAYER));
        if (fromId == null) {
            return 0;
        }
        final PayRequest reqest = service.getPayRequestFrom(target.targetId(), fromId);
        if (reqest == null) {
            module.sendPrefixed(EconomyLang.ERROR_NOT_FOUND, sender);
            return 0;
        }

        final EconomyResultTransferPlayer res = service.pay(
                target.targetId(),
                target.targetName(), reqest.from(), reqest.fromName(),
                reqest.currency(),
                reqest.amount(),
                sender.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                sender.hasPermission(EconomyPerms.BYPASS_FEE) || sender.hasPermission(EconomyPerms.BYPASS_TAX));
        if (handleResult(module, sender, res)) {
            return 1;
        }

        service.removePayRequest(target.targetId(), reqest);
        reqest.sendMessage(module, EconomyLang.PAYREQUEST_ACCEPTED, sender);
        final Player from = Bukkit.getServer().getPlayer(reqest.from());
        if (from != null) {
            res.sendMessage(module, EconomyLang.PAY_RECEIVED, from, null);
        }
        return 1;
    }

    private int payDeny(final CommandSender sender, final CommandArguments args) {
        final Target target = CommandArgumentConstants.target(module, sender, args,
                EconomyPerms.COMMAND_PAYREQUEST_OTHERS);
        if (target == null) {
            return 1;
        }
        final UUID fromId = resolvePlayerOrNotify(module, sender, (String) args.get(CommandArgumentConstants.PLAYER));
        if (fromId == null) {
            return 0;
        }
        final PayRequest reqest = service.getPayRequestFrom(target.targetId(), fromId);
        if (reqest == null) {
            module.sendPrefixed(EconomyLang.ERROR_NOT_FOUND, sender);
            return 0;
        }

        service.removePayRequest(target.targetId(), reqest);
        reqest.sendMessage(module, EconomyLang.PAYREQUEST_DENIED, sender);
        final Player from = Bukkit.getServer().getPlayer(reqest.from());
        if (from != null) {
            reqest.sendMessage(module, EconomyLang.PAYREQUEST_DENIED, from, null);
        }
        return 1;
    }

    private int fees(final CommandSender sender, final CommandArguments args) {
        module.sendPrefixed(EconomyLang.FEES_INFO, sender, b -> b
                .with("%pay_fee%", () -> String.valueOf(module.settings().paymentFeePercent()))
                .with("%pay_fixed%", () -> String.valueOf(module.settings().paymentFeeFixed()))
                .with("%pay_tax%", () -> String.valueOf(module.settings().paymentTaxPercent()))
                .with("%exchange_fee%", () -> String.valueOf(module.settings().exchangeFeePercent()))
                .with("%deposit_fee%", () -> String.valueOf(module.settings().depositFeePercent()))
                .with("%withdraw_fee%", () -> String.valueOf(module.settings().withdrawBankFeePercent())));
        return 1;
    }

    private int limitsInfo(final CommandSender sender, final CommandArguments args) {
        module.sendPrefixed(EconomyLang.LIMITS_INFO, sender, b -> b
                .with("%pay_min%", () -> String.valueOf(module.settings().payMinAmount()))
                .with("%pay_max%", () -> formatLimit(module.settings().payMaxAmount()))
                .with("%pay_daily%", () -> formatLimit(module.settings().payDailyLimit()))
                .with("%pay_count%", () -> String.valueOf(module.settings().payDailyCount()))
                .with("%confirm%", () -> String.valueOf(module.settings().confirmThresholdAmount())));
        return 1;
    }

    private String formatLimit(final BigDecimal v) {
        return v.signum() < 0 ? "unlimited" : String.valueOf(v);
    }
}
