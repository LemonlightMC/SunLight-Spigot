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
import su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandUtil.HistoryFilters;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultExchange;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultItemWithdraw;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultTransferPlayer;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PayRequest;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;
import su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService;
import su.nightexpress.sunlight.utils.Utils;

import static su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandUtil.*;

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

        register(new CommandAPICommand("paytrust")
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

        register(new CommandAPICommand("paytrustedmode")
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
                .withArguments(
                        CommandArgumentConstants.string(ARG_FROM, info -> currencyIds(module)),
                        CommandArgumentConstants.string(ARG_TO, info -> currencyIds(module)),
                        new DoubleArgument(ARG_AMOUNT, 0.01D))
                .withOptionalArguments(CommandArgumentConstants.targetArgument())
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
        final Object rawCurrency = args.get(ARG_CURRENCY);
        final String currencyArg = rawCurrency instanceof String s && !s.isBlank() ? s : null;
        final Currency selected = currencyArg == null ? null : module.service().resolveCurrency(currencyArg);

        if (currencyArg != null && selected == null) {
            // Backward-compatible: /balance <player>
            final Target target = CommandArgumentConstants.target(module, sender, currencyArg,
                    EconomyPerms.COMMAND_BALANCE_OTHERS);
            if (target == null) {
                return 1;
            }
            return showAllBalances(sender, target);
        }

        final Target target = CommandArgumentConstants.target(module, sender, args,
                EconomyPerms.COMMAND_BALANCE_OTHERS);
        if (target == null) {
            return 1;
        }

        if (selected != null) {
            return showBalance(sender, target, selected);
        }
        return showAllBalances(sender, target);
    }

    private int showBalance(final CommandSender sender, final Target target, final Currency currency) {
        return this.showBalanceReport(sender, target, java.util.List.of(currency));
    }

    private int showAllBalances(final CommandSender sender, final Target target) {
        final java.util.List<Currency> currencies = module.dataManager().getCurrencies().values().stream()
                .filter(Currency::isEnabled)
                .sorted(java.util.Comparator.comparing(Currency::id, String.CASE_INSENSITIVE_ORDER))
                .toList();
        if (currencies.isEmpty()) {
            module.sendPrefixed(EconomyLang.ERROR_NO_CURRENCIES, sender);
            return 0;
        }
        return this.showBalanceReport(sender, target, currencies);
    }

    private int showBalanceReport(final CommandSender sender, final Target target, final java.util.List<Currency> currencies) {
        final StringBuilder report = new StringBuilder();
        final String header = target.isSameAsSender()
                ? "Account summary:"
                : "Account summary for " + target.targetName() + ":";
        report.append(su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.GRAY.wrap(header));

        for (int i = 0; i < currencies.size(); i++) {
            final Currency currency = currencies.get(i);
            report.append("\n");
            if (i > 0) {
                report.append("\n");
            }
            report.append(this.formatBalanceBlock(target, currency));
        }

        module.sendPrefixed(EconomyLang.BALANCE_REPORT, sender, b -> b.with("%report%", report::toString));
        return 1;
    }

    private String formatBalanceBlock(final Target target, final Currency currency) {
        final java.util.UUID targetId = target.targetId();
        final java.math.BigDecimal wallet = service.getAccount(targetId).getBalance(currency);
        final java.math.BigDecimal bankTotal = bankTotal(targetId, currency);
        final java.math.BigDecimal total = wallet.add(bankTotal);

        final long since = System.currentTimeMillis() - java.time.Duration.ofHours(24).toMillis();
        final HistoryService.Filter recentFilter = HistoryService.Filter.forOwner(targetId)
                .withCurrency(currency.id())
                .withDateRange(since, null);
        final HistoryService.Page recentPage = module.historyService().query(recentFilter, 1, 100);

        java.math.BigDecimal gain = java.math.BigDecimal.ZERO;
        java.math.BigDecimal loss = java.math.BigDecimal.ZERO;
        for (final TransactionRecord record : recentPage.records()) {
            if (targetId.equals(record.toId())) {
                gain = gain.add(record.net() == null ? java.math.BigDecimal.ZERO : record.net());
            }
            if (targetId.equals(record.fromId())) {
                final java.math.BigDecimal gross = record.gross() == null ? java.math.BigDecimal.ZERO : record.gross();
                final java.math.BigDecimal fee = record.fee() == null ? java.math.BigDecimal.ZERO : record.fee();
                loss = loss.add(gross.add(fee));
            }
        }

        final HistoryService.Page lastPage = module.historyService().query(
                HistoryService.Filter.forOwner(targetId).withCurrency(currency.id()), 1, 1);
        final String lastTx = lastPage.records().isEmpty() ? "None"
                : formatLastTransaction(targetId, currency, lastPage.records().get(0));

        final String gainText = "+" + currency.format(gain);
        final String lossText = "-" + currency.format(loss);
        final String currencyLabel = formatCurrencyLabel(currency);

        final var GRAY = su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.GRAY;
        final var DARK_GRAY = su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.DARK_GRAY;
        final var WHITE = su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.WHITE;
        final var GREEN = su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.GREEN;
        final var SOFT_RED = su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.SOFT_RED;

        return GRAY.wrap("Currency: " + WHITE.wrap(currencyLabel))
                + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Wallet: " + GREEN.wrap(currency.format(wallet)))
                + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Bank total: " + GREEN.wrap(currency.format(bankTotal)))
                + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Total: " + GREEN.wrap(currency.format(total)))
                + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("24h: " + GREEN.wrap(gainText) + GRAY.wrap(" / ") + SOFT_RED.wrap(lossText))
                + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Last: " + WHITE.wrap(lastTx));
    }

    private static String formatCurrencyLabel(final Currency currency) {
        final String name = currency.displayName();
        final String id = currency.id();
        if (name == null || name.isBlank()) {
            return id == null ? "Unknown" : id;
        }
        if (id == null || id.isBlank() || name.equalsIgnoreCase(id)) {
            return name;
        }
        return name + " (" + id + ")";
    }

    private java.math.BigDecimal bankTotal(final java.util.UUID playerId, final Currency currency) {
        java.math.BigDecimal total = java.math.BigDecimal.ZERO;
        for (final BankAccount bank : module.bankService().banksOf(playerId)) {
            total = total.add(bank.getBalance(currency));
        }
        return total;
    }

    private static String formatLastTransaction(final java.util.UUID targetId, final Currency currency,
            final TransactionRecord record) {
        final String type = record.type() == null ? "Other" : prettify(record.type().name());
        final java.time.Instant ts = record.timestamp();
        final String when = ts == null ? "unknown"
                : java.time.format.DateTimeFormatter.ofPattern("dd.MM HH:mm")
                        .withZone(java.time.ZoneId.systemDefault())
                        .format(ts);

        final boolean incoming = targetId.equals(record.toId());
        final boolean outgoing = targetId.equals(record.fromId());
        final String counterpartyRaw;
        final java.math.BigDecimal amount;
        final String direction;
        if (incoming && !outgoing) {
            direction = "from";
            counterpartyRaw = record.fromName();
            amount = record.net() == null ? java.math.BigDecimal.ZERO : record.net();
        } else if (outgoing && !incoming) {
            direction = "to";
            counterpartyRaw = record.toName();
            amount = record.gross() == null ? java.math.BigDecimal.ZERO : record.gross();
        } else {
            direction = "";
            counterpartyRaw = record.toName() == null || record.toName().isBlank() ? record.fromName() : record.toName();
            amount = record.net() == null ? java.math.BigDecimal.ZERO : record.net();
        }

        final String counterparty = cleanParty(counterpartyRaw);
        final String who = counterparty == null || direction.isEmpty() ? "" : " " + direction + " " + counterparty;
        return when + " • " + type + who + " • " + currency.format(amount);
    }

    private static String cleanParty(final String value) {
        if (value == null) return null;
        final String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.equals("-")) return null;
        if (trimmed.equalsIgnoreCase("server") || trimmed.equalsIgnoreCase("console")) return null;
        return trimmed;
    }

    private static String prettify(final String raw) {
        final String[] parts = raw.toLowerCase().split("_");
        final StringBuilder builder = new StringBuilder();
        for (final String part : parts) {
            if (part.isEmpty()) continue;
            if (builder.length() > 0) builder.append(' ');
            builder.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) builder.append(part.substring(1));
        }
        return builder.toString();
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
        final String raw = (String) args.getOptional(ARG_FILTERS).orElse("");
        final String[] split = splitTargetAndFilters(raw);
        final Target target = CommandArgumentConstants.target(module, sender, split[0],
                EconomyPerms.COMMAND_HISTORY_OTHERS);
        if (target == null) {
            return 1;
        }
        final HistoryFilters parsed = parseHistoryFilters(split[1]);

        UUID fromId = null;
        if (parsed.from != null) {
            fromId = module.service().resolvePlayerId(parsed.from);
            if (fromId == null) {
                module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, target.sender());
                return 0;
            }
        }

        UUID toId = null;
        if (parsed.to != null) {
            toId = module.service().resolvePlayerId(parsed.to);
            if (toId == null) {
                module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, target.sender());
                return 0;
            }
        }

        TransactionType type = null;
        if (parsed.type != null) {
            try {
                type = TransactionType.valueOf(parsed.type.trim().toUpperCase(Locale.ROOT));
            } catch (final IllegalArgumentException ex) {
                module.sendPrefixed(EconomyLang.HISTORY_INVALID_TYPE, target.sender(),
                        b -> b.with("%type%", () -> parsed.type));
                return 0;
            }
        }

        if (parsed.currency != null) {
            final Currency resolved = module.dataManager().getCurrency(parsed.currency);
            if (resolved == null) {
                module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, target.sender());
                return 0;
            }
            parsed.currency = resolved.id();
        }

        final Long fromTs = parseHistoryDate(parsed.fromDate, false);
        if (parsed.fromDate != null && fromTs == null) {
            module.sendPrefixed(EconomyLang.HISTORY_INVALID_DATE, target.sender(),
                    b -> b.with("%value%", () -> parsed.fromDate));
            return 0;
        }
        final Long toTs = parseHistoryDate(parsed.toDate, true);
        if (parsed.toDate != null && toTs == null) {
            module.sendPrefixed(EconomyLang.HISTORY_INVALID_DATE, target.sender(),
                    b -> b.with("%value%", () -> parsed.toDate));
            return 0;
        }

        this.module.openHistory(sender, new HistoryService.Filter(
                parsed.page,
                target.targetId(),
                parsed.currency,
                fromId,
                toId,
                type,
                parsed.bankOnly,
                fromTs,
                toTs), Math.max(1, parsed.page));
        return 1;
    }

    private static String[] splitTargetAndFilters(final String raw) {
        if (raw == null || raw.isBlank())
            return new String[] { null, "" };
        final String trimmed = raw.trim();
        final int space = trimmed.indexOf(' ');
        final String first = space < 0 ? trimmed : trimmed.substring(0, space);
        if (isHistoryFilterToken(first)) {
            return new String[] { null, trimmed };
        }
        String rest = space < 0 ? "" : trimmed.substring(space + 1).trim();
        // Preserve "-s"/"--silent" as part of target (CommandArgumentConstants.target
        // supports it).
        if (!rest.isEmpty()) {
            final int space2 = rest.indexOf(' ');
            final String maybeFlag = space2 < 0 ? rest : rest.substring(0, space2);
            final String lower = maybeFlag.toLowerCase(Locale.ROOT);
            if (lower.equals("-s") || lower.equals("--silent") || lower.equals("-silent")) {
                final String after = space2 < 0 ? "" : rest.substring(space2 + 1).trim();
                return new String[] { first + " " + maybeFlag, after };
            }
        }
        return new String[] { first, rest };
    }

    private static boolean isHistoryFilterToken(final String token) {
        if (token == null || token.isBlank())
            return true;
        final String lower = token.toLowerCase(Locale.ROOT);
        if (lower.startsWith("--"))
            return true;
        if (token.indexOf(':') >= 0 || token.indexOf('=') >= 0)
            return true;
        for (int i = 0; i < token.length(); i++) {
            if (!Character.isDigit(token.charAt(i)))
                return false;
        }
        return true; // integer page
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
        final Target actor = CommandArgumentConstants.target(module, sender, args,
                EconomyPerms.COMMAND_PAYREQUEST_OTHERS);
        if (actor == null) {
            return 1;
        }
        final String toName = (String) args.get(CommandArgumentConstants.PLAYER);
        final UUID toId = EconomyCommandUtil.resolvePlayerOrNotify(module, sender, toName);
        if (toId == null) {
            return 0;
        }
        if (actor.targetId().equals(toId)) {
            module.sendPrefixed(EconomyLang.ERROR_SELF_PAY, sender);
            return 0;
        }
        final Currency currency = resolveCurrency(module, sender, args);
        if (currency == null) {
            return 0;
        }
        final PayRequest reqest = service.createPayRequest(
                actor.targetId(), actor.targetName(),
                toId, toName,
                currency, BigDecimal.valueOf((Double) args.get(ARG_AMOUNT)));

        reqest.sendMessage(module, EconomyLang.PAYREQUEST_SENT, sender);
        final Player targetPlayer = Bukkit.getPlayer(toId);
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
