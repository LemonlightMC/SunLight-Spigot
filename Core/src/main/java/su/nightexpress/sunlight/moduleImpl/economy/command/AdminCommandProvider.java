package su.nightexpress.sunlight.moduleImpl.economy.command;

import java.math.BigDecimal;
import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.DoubleArgument;
import dev.jorel.commandapi.arguments.GreedyStringArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandArgumentConstants.Target;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;
import su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService;
import su.nightexpress.sunlight.moduleImpl.economy.service.SalaryService;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultAdminTransfer;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankPerm;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static su.nightexpress.nightcore.util.Placeholders.GENERIC_INPUT;
import static su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandUtil.*;

public class AdminCommandProvider extends CommandProvider<EconomyModule> {

        private final EconomyService service;

        public AdminCommandProvider(final EconomyModule module) {
                super(module, "economy_admin");
                this.service = module.service();
        }

        @Override
        public void setup() {
                register(new CommandAPICommand("economy")
                                .withFullDescription(EconomyLang.COMMAND_ECO_DESC.text())
                                .withPermission(EconomyPerms.COMMAND_ECO_ADMIN)
                                .withAliases("eco")
                                .executes(this::runIntegrity)
                                .withSubcommands(buildAdminSubcommands().toArray(new CommandAPICommand[0])));
        }

        private int runIntegrity(final CommandSender sender, final CommandArguments args) {
                if (!sender.hasPermission(EconomyPerms.COMMAND_ECO_INTEGRITY)) {
                        module.sendPrefixed(CoreLang.ERROR_NO_PERMISSION, sender);
                        return 0;
                }
                for (final String line : service.integrityCheck()) {
                        module.sendPrefixed(EconomyLang.ADMIN_LIST_ENTRY, sender, b -> b.with("%line%", () -> line));
                }
                return 1;
        }

        public List<CommandAPICommand> buildAdminSubcommands() {
                return List.of(
                                new CommandAPICommand("give")
                                                .withPermission(EconomyPerms.COMMAND_ECO_GIVE)
                                                .withArguments(CommandArgumentConstants.string(
                                                                CommandArgumentConstants.PLAYER,
                                                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                                                .withOptionalArguments(
                                                                CommandArgumentConstants.string(ARG_CURRENCY,
                                                                                info -> currencyIds(module)),
                                                                new GreedyStringArgument(ARG_NOTE))
                                                .executes(this::giveCmd),
                                new CommandAPICommand("take")
                                                .withPermission(EconomyPerms.COMMAND_ECO_TAKE)
                                                .withArguments(CommandArgumentConstants.string(
                                                                CommandArgumentConstants.PLAYER,
                                                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                                                .withOptionalArguments(
                                                                CommandArgumentConstants.string(ARG_CURRENCY,
                                                                                info -> currencyIds(module)),
                                                                new GreedyStringArgument(ARG_NOTE))
                                                .executes(this::takeCmd),
                                new CommandAPICommand("set")
                                                .withPermission(EconomyPerms.COMMAND_ECO_SET)
                                                .withArguments(CommandArgumentConstants.string(
                                                                CommandArgumentConstants.PLAYER,
                                                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                                                new DoubleArgument(ARG_AMOUNT, 0D))
                                                .withOptionalArguments(
                                                                CommandArgumentConstants.string(ARG_CURRENCY,
                                                                                info -> currencyIds(module)),
                                                                new GreedyStringArgument(ARG_NOTE))
                                                .executes(this::setCmd),
                                new CommandAPICommand("reset")
                                                .withPermission(EconomyPerms.COMMAND_ECO_RESET)
                                                .withArguments(CommandArgumentConstants.string(
                                                                CommandArgumentConstants.PLAYER,
                                                                info -> CommandArgumentConstants.onlinePlayerNames()))
                                                .withOptionalArguments(
                                                                CommandArgumentConstants.string(ARG_CURRENCY,
                                                                                info -> currencyIds(module)),
                                                                new GreedyStringArgument(ARG_NOTE))
                                                .executes(this::resetCmd),
                                new CommandAPICommand("freeze")
                                                .withPermission(EconomyPerms.COMMAND_ECO_ACCOUNT)
                                                .withArguments(CommandArgumentConstants.string(
                                                                CommandArgumentConstants.PLAYER,
                                                                info -> CommandArgumentConstants.onlinePlayerNames()))
                                                .executes((final CommandSender s,
                                                                final CommandArguments a) -> toggleFreeze(s, a, true)),
                                new CommandAPICommand("unfreeze")
                                                .withPermission(EconomyPerms.COMMAND_ECO_ACCOUNT)
                                                .withArguments(CommandArgumentConstants.string(
                                                                CommandArgumentConstants.PLAYER,
                                                                info -> CommandArgumentConstants.onlinePlayerNames()))
                                                .executes((final CommandSender s,
                                                                final CommandArguments a) -> toggleFreeze(s, a, false)),
                                new CommandAPICommand("reload")
                                                .withPermission(EconomyPerms.COMMAND_ECO_ADMIN)
                                                .executes((s, a) -> {
                                                        module.reloadEconomy();
                                                        module.sendPrefixed(EconomyLang.ADMIN_RELOADED, s);
                                                        return 1;
                                                }),
                                new CommandAPICommand("report")
                                                .withPermission(EconomyPerms.COMMAND_ECO_REPORT)
                                                .executes((s, a) -> {
                                                        final var report = service.moneySupplyReport();
                                                        module.sendPrefixed(EconomyLang.REPORT_HEADER, s, b -> b
                                                                        .with("%accounts%",
                                                                                        () -> String.valueOf(report.get(
                                                                                                        "accounts")))
                                                                        .with("%banks%", () -> String
                                                                                        .valueOf(report.get("banks"))));
                                                        final Object cur = report.get("currencies");
                                                        if (cur instanceof final Map<?, ?> m) {
                                                                for (final var e : m.entrySet()) {
                                                                        module.sendPrefixed(
                                                                                        EconomyLang.ADMIN_REPORT_CURRENCY_ENTRY,
                                                                                        s, b -> b
                                                                                                        .with("%currency%",
                                                                                                                        () -> String.valueOf(
                                                                                                                                        e.getKey()))
                                                                                                        .with("%amount%",
                                                                                                                        () -> String.valueOf(
                                                                                                                                        e.getValue())));
                                                                }
                                                        }
                                                        return 1;
                                                }),
                                new CommandAPICommand("export")
                                                .withPermission(EconomyPerms.COMMAND_ECO_EXPORT)
                                                .withOptionalArguments(
                                                                new dev.jorel.commandapi.arguments.GreedyStringArgument(
                                                                                "filters"))
                                                .executes((s, a) -> {
                                                        try {
                                                                final String raw = (String) a.getOptional("filters")
                                                                                .orElse("");
                                                                final String lower = raw
                                                                                .toLowerCase(java.util.Locale.ROOT);
                                                                final boolean json = lower.contains("json");
                                                                final String cleaned = raw
                                                                                .replaceAll("(?i)\\b(csv|json)\\b", "")
                                                                                .trim();
                                                                final java.util.Map<String, String> flags = EconomyCommandUtil
                                                                                .parseFlags(cleaned);
                                                                String since = flags.getOrDefault("since",
                                                                                flags.getOrDefault("fromdate",
                                                                                                flags.get("from")));
                                                                String until = flags.getOrDefault("until",
                                                                                flags.getOrDefault("todate",
                                                                                                flags.get("to")));
                                                                if (since == null || until == null) {
                                                                        for (final String token : cleaned
                                                                                        .split("\\s+")) {
                                                                                if (token.isBlank())
                                                                                        continue;
                                                                                final int idx = token.indexOf(':') >= 0
                                                                                                ? token.indexOf(':')
                                                                                                : token.indexOf('=');
                                                                                if (idx <= 0)
                                                                                        continue;
                                                                                final String k = token.substring(0, idx)
                                                                                                .toLowerCase(java.util.Locale.ROOT);
                                                                                final String v = token
                                                                                                .substring(idx + 1);
                                                                                if (since == null && (k.equals("since")
                                                                                                || k.equals("fromdate")
                                                                                                || k.equals("after")))
                                                                                        since = v;
                                                                                if (until == null && (k.equals("until")
                                                                                                || k.equals("todate")
                                                                                                || k.equals("before")))
                                                                                        until = v;
                                                                        }
                                                                }
                                                                final Long fromTs = parseDateArg(since, false);
                                                                final Long toTs = parseDateArg(until, true);
                                                                final String sinceValue = since;
                                                                final String untilValue = until;
                                                                if (sinceValue != null && !sinceValue.isBlank()
                                                                                && fromTs == null) {
                                                                        module.sendPrefixed(
                                                                                        EconomyLang.HISTORY_INVALID_DATE,
                                                                                        s, b -> b.with("%value%",
                                                                                                        () -> sinceValue));
                                                                        return 0;
                                                                }
                                                                if (untilValue != null && !untilValue.isBlank()
                                                                                && toTs == null) {
                                                                        module.sendPrefixed(
                                                                                        EconomyLang.HISTORY_INVALID_DATE,
                                                                                        s, b -> b.with("%value%",
                                                                                                        () -> untilValue));
                                                                        return 0;
                                                                }
                                                                final HistoryService.Filter filter = (fromTs == null
                                                                                && toTs == null) ? null
                                                                                                : new HistoryService.Filter(
                                                                                                                1,
                                                                                                                null,
                                                                                                                null,
                                                                                                                null,
                                                                                                                null,
                                                                                                                null,
                                                                                                                false,
                                                                                                                fromTs,
                                                                                                                toTs);
                                                                final String file = json
                                                                                ? module.historyService()
                                                                                                .exportHistoryJson(
                                                                                                                filter)
                                                                                : module.historyService()
                                                                                                .exportHistoryCsv(
                                                                                                                filter);
                                                                module.sendPrefixed(EconomyLang.EXPORT_DONE, s,
                                                                                b -> b.with("%file%", () -> file));
                                                                return 1;
                                                        } catch (final Exception e) {
                                                                module.sendPrefixed(EconomyLang.ADMIN_EXPORT_FAILED, s,
                                                                                b -> b.with("%error%",
                                                                                                () -> String.valueOf(
                                                                                                                e.getMessage())));
                                                                return 0;
                                                        }
                                                }),
                                new CommandAPICommand("integrity")
                                                .withPermission(EconomyPerms.COMMAND_ECO_INTEGRITY)
                                                .executes((s, a) -> {
                                                        for (final String line : service.integrityCheck()) {
                                                                module.sendPrefixed(EconomyLang.ADMIN_LIST_ENTRY, s,
                                                                                b -> b.with("%line%", () -> line));
                                                        }
                                                        return 1;
                                                }),
                                new CommandAPICommand("item")
                                                .withPermission(EconomyPerms.COMMAND_ECO_ITEM)
                                                .withArguments(CommandArgumentConstants.string(
                                                                CommandArgumentConstants.PLAYER,
                                                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                                                .withOptionalArguments(
                                                                CommandArgumentConstants.string(ARG_CURRENCY,
                                                                                info -> currencyIds(module)),
                                                                new GreedyStringArgument(ARG_NOTE))
                                                .executes(this::giveItem),
                                new CommandAPICommand("currency")
                                                .withPermission(EconomyPerms.COMMAND_ECO_CURRENCY)
                                                .withSubcommands(
                                                                new CommandAPICommand("create")
                                                                                .withArguments(CommandArgumentConstants
                                                                                                .string(ARG_ID,
                                                                                                                i -> List.of("gold",
                                                                                                                                "gems",
                                                                                                                                "tokens")))
                                                                                .withOptionalArguments(
                                                                                                CommandArgumentConstants
                                                                                                                .string("name", i -> List
                                                                                                                                .of()),
                                                                                                CommandArgumentConstants
                                                                                                                .string("symbol",
                                                                                                                                i -> List.of("$",
                                                                                                                                                "€",
                                                                                                                                                "G")))
                                                                                .executes(this::currencyCreate),
                                                                new CommandAPICommand("delete")
                                                                                .withArguments(CommandArgumentConstants
                                                                                                .string(ARG_CURRENCY,
                                                                                                                info -> currencyIds(
                                                                                                                                module)))
                                                                                .executes(this::currencyDelete),
                                                                new CommandAPICommand("edit")
                                                                                .withArguments(
                                                                                                CommandArgumentConstants
                                                                                                                .string(ARG_CURRENCY,
                                                                                                                                info -> currencyIds(
                                                                                                                                                module)),
                                                                                                CommandArgumentConstants
                                                                                                                .string("field",
                                                                                                                                info -> List.of("name",
                                                                                                                                                "symbol",
                                                                                                                                                "format",
                                                                                                                                                "decimals",
                                                                                                                                                "enabled",
                                                                                                                                                "exchange",
                                                                                                                                                "pay_allowed",
                                                                                                                                                "bank_deposit_allowed",
                                                                                                                                                "bank_withdraw_allowed",
                                                                                                                                                "item_withdraw_allowed",
                                                                                                                                                "primary",
                                                                                                                                                "start",
                                                                                                                                                "min",
                                                                                                                                                "max",
                                                                                                                                                "rate",
                                                                                                                                                "spread",
                                                                                                                                                "pay_fee_percent",
                                                                                                                                                "pay_fee_fixed",
                                                                                                                                                "pay_tax_percent",
                                                                                                                                                "exchange_fee_percent",
                                                                                                                                                "deposit_fee_percent",
                                                                                                                                                "withdraw_fee_percent",
                                                                                                                                                "min_pay",
                                                                                                                                                "max_pay",
                                                                                                                                                "min_exchange",
                                                                                                                                                "max_exchange",
                                                                                                                                                "min_withdraw",
                                                                                                                                                "max_withdraw",
                                                                                                                                                "min_deposit",
                                                                                                                                                "max_deposit",
                                                                                                                                                "transfer_permission",
                                                                                                                                                "receive_permission",
                                                                                                                                                "own_permission",
                                                                                                                                                "item_material",
                                                                                                                                                "item_name",
                                                                                                                                                "item_lore",
                                                                                                                                                "item_model",
                                                                                                                                                "item_custom_model_data",
                                                                                                                                                "item_glint")))
                                                                                .withOptionalArguments(CommandArgumentConstants
                                                                                                .greedy(ARG_VALUE,
                                                                                                                info -> List.of("true",
                                                                                                                                "false",
                                                                                                                                "0",
                                                                                                                                "1",
                                                                                                                                "none",
                                                                                                                                "%amount% %symbol%",
                                                                                                                                "%amount% %name%")))
                                                                                .executes(this::currencyEdit),
                                                                new CommandAPICommand("info")
                                                                                .withArguments(CommandArgumentConstants
                                                                                                .string(ARG_CURRENCY,
                                                                                                                info -> currencyIds(
                                                                                                                                module)))
                                                                                .executes(this::currencyInfo),
                                                                new CommandAPICommand("enable")
                                                                                .withArguments(CommandArgumentConstants
                                                                                                .string(ARG_CURRENCY,
                                                                                                                info -> currencyIds(
                                                                                                                                module)))
                                                                                .executes((final CommandSender s,
                                                                                                final CommandArguments a) -> setCurrencyEnabled(
                                                                                                                s, a,
                                                                                                                true)),
                                                                new CommandAPICommand("disable")
                                                                                .withArguments(CommandArgumentConstants
                                                                                                .string(ARG_CURRENCY,
                                                                                                                info -> currencyIds(
                                                                                                                                module)))
                                                                                .executes((final CommandSender s,
                                                                                                final CommandArguments a) -> setCurrencyEnabled(
                                                                                                                s, a,
                                                                                                                false)),
                                                                new CommandAPICommand("rate")
                                                                                .withArguments(
                                                                                                CommandArgumentConstants
                                                                                                                .string(ARG_CURRENCY,
                                                                                                                                info -> currencyIds(
                                                                                                                                                module)),
                                                                                                new DoubleArgument(
                                                                                                                ARG_RATE,
                                                                                                                0.000001D))
                                                                                .executes(this::currencyRate),
                                                                new CommandAPICommand("primary")
                                                                                .withArguments(CommandArgumentConstants
                                                                                                .string(ARG_CURRENCY,
                                                                                                                info -> currencyIds(
                                                                                                                                module)))
                                                                                .executes(this::currencyPrimary),
                                                                new CommandAPICommand("item")
                                                                                .withOptionalArguments(
                                                                                                CommandArgumentConstants
                                                                                                                .string(ARG_CURRENCY,
                                                                                                                                info -> currencyIds(
                                                                                                                                                module)),
                                                                                                CommandArgumentConstants
                                                                                                                .string("field",
                                                                                                                                info -> List.of("material",
                                                                                                                                                "name",
                                                                                                                                                "lore",
                                                                                                                                                "model",
                                                                                                                                                "custom_model_data",
                                                                                                                                                "glint",
                                                                                                                                                "reset")),
                                                                                                CommandArgumentConstants
                                                                                                                .string(ARG_VALUE,
                                                                                                                                info -> List.of("none",
                                                                                                                                                "true",
                                                                                                                                                "false",
                                                                                                                                                "1")))
                                                                                .executes(this::currencyItemMenu))
                                                .executes((s, a) -> {
                                                        if (s instanceof final Player player) {
                                                                module.openCurrencyListMenu(player);
                                                                return 1;
                                                        }
                                                        module.sendPrefixed(EconomyLang.ADMIN_CURRENCIES, s,
                                                                        b -> b.with("%list%", () -> String.join(", ",
                                                                                        currencyIds(module))));
                                                        return 1;
                                                }),
                                new CommandAPICommand("bank")
                                                .withAliases("banks")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK)
                                                .withSubcommands(AdminBankCommands.buildCommands(module)
                                                                .toArray(CommandAPICommand[]::new))
                                                .executes((s, a) -> {
                                                        module.sendPrefixed(EconomyLang.ADMIN_BANKS_USAGE, s);
                                                        return 0;
                                                }),
                                buildSalaryCommand());

        }

        private int giveCmd(final CommandSender sender, final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final Currency currency = resolveCurrency(module, sender, args);
                if (currency == null) {
                        return 0;
                }

                final EconomyResultAdminTransfer result = service.adminGive(
                                target.targetId(), target.targetName(),
                                currency,
                                BigDecimal.valueOf((Double) args.get(ARG_AMOUNT)),
                                EconomyCommandUtil.note(args));
                if (handleResult(module, sender, result)) {
                        return 1;
                }
                result.sendMessage(module, sender);
                return 1;
        }

        private int takeCmd(final CommandSender sender, final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final Currency currency = resolveCurrency(module, sender, args);
                if (currency == null) {
                        return 0;
                }

                final EconomyResultAdminTransfer result = service.adminTake(
                                target.targetId(), target.targetName(),
                                currency,
                                BigDecimal.valueOf((Double) args.get(ARG_AMOUNT)),
                                EconomyCommandUtil.note(args));
                if (handleResult(module, sender, result)) {
                        return 1;
                }
                result.sendMessage(module, sender);
                return 1;
        }

        private int setCmd(final CommandSender sender, final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final Currency currency = resolveCurrency(module, sender, args);
                if (currency == null) {
                        return 0;
                }

                final EconomyResultAdminTransfer result = service.adminSet(
                                target.targetId(), target.targetName(),
                                currency,
                                BigDecimal.valueOf((Double) args.get(ARG_AMOUNT)),
                                EconomyCommandUtil.note(args));
                if (handleResult(module, sender, result)) {
                        return 1;
                }
                result.sendMessage(module, sender);
                return 1;
        }

        private int toggleFreeze(final CommandSender sender, final CommandArguments args, final boolean freeze) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final PlayerAccount acc = service.getAccount(target.targetId());
                acc.setFrozen(freeze);
                module.sendPrefixed(freeze ? EconomyLang.ACCOUNT_FROZEN : EconomyLang.ACCOUNT_UNFROZEN, sender,
                                b -> b.with(EconomyPlaceholders.TARGET, acc::name));
                return 1;
        }

        private int giveItem(final CommandSender sender, final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }
                final BigDecimal amount = BigDecimal.valueOf((Double) args.get(ARG_AMOUNT));
                final Currency currency = resolveCurrency(module, sender, args);
                if (currency == null) {
                        return 0;
                }

                if (target.targetPlayer() == null || !target.targetPlayer().isOnline()) {
                        module.sendPrefixed(EconomyLang.ADMIN_ITEM_TARGET_OFFLINE, sender);
                        return 0;
                }
                target.targetPlayer().getInventory().addItem(currency.toItemStack(amount));
                module.sendPrefixed(EconomyLang.ADMIN_ITEM_GIVE, sender, b -> b
                                .with("%amount%", () -> currency.format(amount))
                                .with("%target%", target::targetName));
                return 1;
        }

        private int setCurrencyEnabled(final CommandSender sender, final CommandArguments args, final boolean enabled) {
                final Currency currency = resolveCurrency(module, sender, args);
                if (currency == null) {
                        return 0;
                }
                currency.setEnabled(enabled);
                module.dataManager().saveCurrencies();
                module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_TOGGLED, sender, b -> b
                                .with("%currency%", currency::id)
                                .with("%state%", () -> enabled ? "enabled" : "disabled"));
                return 1;
        }

        private int resetCmd(final CommandSender sender, final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender,
                                (String) args.get(CommandArgumentConstants.PLAYER), null);
                if (target == null) {
                        return 1;
                }

                final Object rawCurrency = args.get(ARG_CURRENCY);
                final EconomyResultAdminTransfer result;
                if (rawCurrency == null || !(rawCurrency instanceof String s) || s.isBlank()) {
                        result = service.adminResetAll(target.targetId(), target.targetName(),
                                        EconomyCommandUtil.note(args));
                }
                else {
                        final Currency currency = resolveCurrency(module, sender, (String) rawCurrency);
                        if (currency == null) {
                                return 0;
                        }
                        result = service.adminReset(target.targetId(), target.targetName(),
                                        currency, EconomyCommandUtil.note(args));
                }

                if (handleResult(module, sender, result)) {
                        return 1;
                }
                result.sendMessage(module, sender);
                return 1;
        }

        private int currencyCreate(final CommandSender sender, final CommandArguments args) {
                final String id = ((String) args.get(ARG_ID)).toLowerCase(Locale.ROOT);
                if (module.dataManager().getCurrencies().containsKey(id)) {
                        module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_EXISTS, sender);
                        return 0;
                }
                String name = (String) args.get("name");
                String symbol = (String) args.get("symbol");
                if (name == null || name.isBlank())
                        name = id;
                if (symbol == null || symbol.isBlank())
                        symbol = "$";
                final Currency c = new Currency(id, name, name, symbol, "%amount% %name%", false, false, true, true,
                                true, BigDecimal.ZERO,
                                BigDecimal.ZERO, new BigDecimal("1000000000"));
                c.sanitize(module);
                module.dataManager().getCurrencies().put(id, c);
                module.dataManager().saveCurrencies();
                module.reloadEconomy();
                module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_CREATED, sender, b -> b.with("%currency%", () -> id));
                return 1;
        }

        private int currencyRate(final CommandSender sender, final CommandArguments args) {
                final Currency c = resolveCurrency(module, sender, args);
                if (c == null) {
                        return 0;
                }
                c.setExchangeRate(BigDecimal.valueOf((Double) args.get(ARG_RATE)));
                module.dataManager().saveCurrencies();
                module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_RATE_SET, sender, b -> b
                                .with("%currency%", c::id)
                                .with("%rate%", () -> String.valueOf(c.exchangeRate())));
                return 1;
        }

        private int currencyPrimary(final CommandSender sender, final CommandArguments args) {
                final Currency target = resolveCurrency(module, sender, args);
                if (target == null) {
                        return 0;
                }
                module.dataManager().getCurrencies().values().forEach(c -> c.setPrimary(c == target));
                module.dataManager().saveCurrencies();
                module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_PRIMARY_SET, sender,
                                b -> b.with("%currency%", target::id));
                return 1;
        }

        private int currencyItemMenu(final CommandSender sender, final CommandArguments args) {
                final String currencyId = args.getOptionalByClass(ARG_CURRENCY, String.class).orElse(null);
                final String field = args.getOptionalByClass("field", String.class).orElse(null);

                if (field != null && !field.isBlank()) {
                        if (currencyId == null || currencyId.isBlank()) {
                                module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender);
                                return 0;
                        }
                        final Currency currency = resolveCurrency(module, sender, currencyId);
                        if (currency == null) {
                                return 0;
                        }
                        final String value = args.getOptionalByClass(ARG_VALUE, String.class).orElse(null);
                        return setCurrencyItemField(sender, currency, field.toLowerCase(Locale.ROOT), value);
                }

                if (!(sender instanceof final Player player)) {
                        module.sendPrefixed(EconomyLang.ADMIN_PLAYER_ONLY, sender);
                        return 0;
                }
                if (currencyId == null || currencyId.isBlank()) {
                        module.openCurrencyListMenu(player);
                        return 1;
                }
                final Currency currency = resolveCurrency(module, sender, currencyId);
                if (currency == null) {
                        return 0;
                }
                module.openCurrencyItemMenu(player, currency);
                return 1;
        }

        private int setCurrencyItemField(final CommandSender sender, final Currency currency, final String field,
                        final String rawValue) {
                final String value = rawValue == null ? "" : rawValue.trim();
                if (!field.equals("reset") && value.isBlank()) {
                        module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_INVALID_VALUE, sender,
                                        b -> b.with("%error%", () -> "value is required"));
                        return 0;
                }
                try {
                        switch (field) {
                                case "material" -> {
                                        if (value.equalsIgnoreCase("none")) {
                                                currency.setItemMaterial(null);
                                        } else {
                                                final Material material = Material.matchMaterial(value);
                                                if (material == null || !material.isItem()) {
                                                        throw new IllegalArgumentException(
                                                                        "Unknown item material: " + value);
                                                }
                                                currency.setItemMaterial(material);
                                        }
                                }
                                case "name" -> currency.setItemName(value.equalsIgnoreCase("none") ? null : value);
                                case "lore" -> currency.setItemLore(value.equalsIgnoreCase("none") ? null
                                                : java.util.Arrays.asList(value.split(";")));
                                case "model" -> {
                                        if (value.equalsIgnoreCase("none")) {
                                                currency.setItemModel(null);
                                        } else {
                                                final NamespacedKey model = NamespacedKey
                                                                .fromString(value.toLowerCase(Locale.ROOT));
                                                if (model == null) {
                                                        throw new IllegalArgumentException(
                                                                        "Invalid item model: " + value);
                                                }
                                                currency.setItemModel(model.toString());
                                        }
                                }
                                case "custom_model_data", "cmd" -> currency.setItemCustomModelData(
                                                value.equalsIgnoreCase("none") ? null : Float.parseFloat(value));
                                case "glint" -> currency.setItemGlint(Boolean.parseBoolean(value));
                                case "reset" -> {
                                        currency.setItemMaterial(null);
                                        currency.setItemName(null);
                                        currency.setItemLore(null);
                                        currency.setItemModel(null);
                                        currency.setItemCustomModelData(null);
                                        currency.setItemGlint(false);
                                }
                                default -> {
                                        module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_UNKNOWN_FIELD, sender);
                                        return 0;
                                }
                        }
                } catch (final Exception e) {
                        module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_INVALID_VALUE, sender,
                                        b -> b.with("%error%", () -> String.valueOf(e.getMessage())));
                        return 0;
                }
                module.dataManager().saveCurrencies();
                module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_ITEM_SET, sender, b -> b
                                .with("%currency%", currency::id)
                                .with("%field%", () -> field)
                                .with("%value%", () -> field.equals("reset") ? "reset" : value));
                return 1;
        }

        private int currencyDelete(final CommandSender sender, final CommandArguments args) {
                final Currency c = resolveCurrency(module, sender, args);
                if (c == null) {
                        return 0;
                }
                if (c.isPrimary()) {
                        module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_PRIMARY_DELETE, sender);
                        return 0;
                }
                module.dataManager().deleteCurrency(c);
                module.sendPrefixed(EconomyLang.ECO_CURRENCY_DELETED, sender,
                                b -> b.with(EconomyPlaceholders.CURRENCY_NAME, c::name));
                return 1;
        }

        private int currencyInfo(final CommandSender sender, final CommandArguments args) {
                final Currency c = resolveCurrency(module, sender, args);
                if (c == null) {
                        return 0;
                }
                module.sendPrefixed(EconomyLang.ECO_CURRENCY_INFO, sender, b -> b
                                .with(EconomyPlaceholders.CURRENCY_NAME, c::name)
                                .with(EconomyPlaceholders.CURRENCY_ID, c::id)
                                .with(EconomyPlaceholders.CURRENCY_ENABLED, () -> formatBoolean(c.isEnabled()))
                                .with(EconomyPlaceholders.CURRENCY_PRIMARY, () -> formatBoolean(c.isPrimary()))
                                .with(EconomyPlaceholders.CURRENCY_RATE, () -> String.valueOf(c.exchangeRate()))
                                .with(EconomyPlaceholders.CURRENCY_SYMBOL, () -> formatValue(c.symbol()))
                                // Legacy placeholders kept for backward compatibility with customized lang files.
                                .with("%enabled%", () -> formatBoolean(c.isEnabled()))
                                .with("%primary%", () -> formatBoolean(c.isPrimary()))
                                .with("%rate%", () -> String.valueOf(c.exchangeRate()))
                                .with("%symbol%", () -> formatValue(c.symbol()))
                                .with(EconomyPlaceholders.ITEM_MATERIAL, () -> c.itemMaterial().name())
                                .with(EconomyPlaceholders.ITEM_NAME, () -> formatValue(c.itemName()))
                                .with(EconomyPlaceholders.ITEM_LORE, () -> formatLore(c.itemLore()))
                                .with(EconomyPlaceholders.ITEM_MODEL, () -> formatValue(c.itemModel()))
                                .with(EconomyPlaceholders.ITEM_CUSTOM_MODEL_DATA,
                                                () -> formatCustomModelData(c.itemCustomModelData()))
                                .with(EconomyPlaceholders.ITEM_GLINT, () -> formatBoolean(c.isItemGlint())));
                return 1;
        }

        private static String formatBoolean(final boolean value) {
                return value ? "Yes" : "No";
        }

        private static String formatValue(final String value) {
                return value == null || value.isBlank() ? "None" : value;
        }

        private static String formatLore(final java.util.List<String> lore) {
                if (lore == null || lore.isEmpty()) {
                        return "None";
                }
                return lore.size() + " line(s)";
        }

        private static String formatCustomModelData(final Float value) {
                if (value == null) {
                        return "None";
                }
                if (value % 1.0F == 0.0F) {
                        return String.valueOf(value.intValue());
                }
                return String.valueOf(value);
        }

        private int currencyEdit(final CommandSender sender, final CommandArguments args) {
                final Currency c = resolveCurrency(module, sender, args);
                if (c == null) {
                        return 0;
                }
                final String field = String.valueOf(args.get("field")).toLowerCase(Locale.ROOT);
                final java.util.Optional<Object> valueArg = args.getOptional(ARG_VALUE);
                if (valueArg.isEmpty()) {
                        return showCurrencyField(sender, c, field);
                }
                final String value = String.valueOf(valueArg.get());
                try {
                        switch (field) {
                                case "name" -> c.setName(value);
                                case "symbol" -> c.setSymbol(value);
                                case "format" -> c.setFormat(value);
                                case "decimals", "decimal_places", "precision" -> {
                                        final int decimals = Integer.parseInt(value);
                                        if (decimals < 0) {
                                                throw new IllegalArgumentException("Decimals must be a whole number 0 or greater.");
                                        }
                                        c.setDecimalPlaces(decimals);
                                }
                                case "enabled" -> c.setEnabled(Boolean.parseBoolean(value));
                                case "exchange" -> c.setExchangeAllowed(Boolean.parseBoolean(value));
                                case "pay_allowed" -> c.setPayAllowed(Boolean.parseBoolean(value));
                                case "bank_deposit_allowed" -> c.setBankDepositAllowed(Boolean.parseBoolean(value));
                                case "bank_withdraw_allowed" -> c.setBankWithdrawAllowed(Boolean.parseBoolean(value));
                                case "item_withdraw_allowed" -> c.setItemWithdrawAllowed(Boolean.parseBoolean(value));
                                case "primary" -> {
                                        if (Boolean.parseBoolean(value)) {
                                                module.dataManager().getCurrencies().values()
                                                                .forEach(x -> x.setPrimary(x == c));
                                        }
                                }
                                case "start" -> c.setStartBalance(new BigDecimal(value));
                                case "min" -> c.setMinBalance(new BigDecimal(value));
                                case "max" -> c.setMaxBalance(new BigDecimal(value));
                                case "rate" -> c.setExchangeRate(new BigDecimal(value));
                                case "spread" -> c.setExchangeSpreadPercent(new BigDecimal(value));
                                case "pay_fee_percent" -> c.setPayFeePercent(new BigDecimal(value));
                                case "pay_fee_fixed" -> c.setPayFeeFixed(new BigDecimal(value));
                                case "pay_tax_percent" -> c.setPayTaxPercent(new BigDecimal(value));
                                case "exchange_fee_percent" -> c.setExchangeFeePercent(new BigDecimal(value));
                                case "deposit_fee_percent" -> c.setDepositFeePercent(new BigDecimal(value));
                                case "withdraw_bank_fee_percent" ->
                                        c.setWithdrawBankFeePercent(new BigDecimal(value));
                                case "withdraw_item_fee_percent" ->
                                        c.setWithdrawItemFeePercent(new BigDecimal(value));
                                case "min_pay" -> c.setMinPayAmount(new BigDecimal(value));
                                case "max_pay" -> c.setMaxPayAmount(new BigDecimal(value));
                                case "min_exchange" -> c.setMinExchangeAmount(new BigDecimal(value));
                                case "max_exchange" -> c.setMaxExchangeAmount(new BigDecimal(value));
                                case "min_withdraw" -> c.setMinWithdrawAmount(new BigDecimal(value));
                                case "max_withdraw" -> c.setMaxWithdrawAmount(new BigDecimal(value));
                                case "min_deposit" -> c.setMinDepositAmount(new BigDecimal(value));
                                case "max_deposit" -> c.setMaxDepositAmount(new BigDecimal(value));
                                case "transfer_permission" -> c.setTransferPermission(value);
                                case "receive_permission" -> c.setReceivePermission(value);
                                case "own_permission" -> c.setOwnPermission(value);
                                case "item_material" -> {
                                        if (value.equalsIgnoreCase("none")) {
                                                c.setItemMaterial(null);
                                        } else {
                                                final Material material = Material.matchMaterial(value);
                                                if (material == null || !material.isItem()) {
                                                        throw new IllegalArgumentException(
                                                                        "Unknown item material: " + value);
                                                }
                                                c.setItemMaterial(material);
                                        }
                                }
                                case "item_name" -> c.setItemName(value.equalsIgnoreCase("none") ? null : value);
                                case "item_lore" -> c.setItemLore(value.equalsIgnoreCase("none") ? null
                                                : java.util.Arrays.asList(value.split(";")));
                                case "item_model" -> {
                                        if (value.equalsIgnoreCase("none")) {
                                                c.setItemModel(null);
                                        } else {
                                                final NamespacedKey model = NamespacedKey
                                                                .fromString(value.toLowerCase(Locale.ROOT));
                                                if (model == null) {
                                                        throw new IllegalArgumentException(
                                                                        "Invalid item model: " + value);
                                                }
                                                c.setItemModel(model.toString());
                                        }
                                }
                                case "item_custom_model_data" -> c.setItemCustomModelData(
                                                value.equalsIgnoreCase("none") ? null : Float.parseFloat(value));
                                case "item_glint" -> c.setItemGlint(Boolean.parseBoolean(value));
                                default -> {
                                        module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_UNKNOWN_FIELD, sender);
                                        return 0;
                                }
                        }
                } catch (final Exception e) {
                        module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_INVALID_VALUE, sender,
                                        b -> b.with("%error%", () -> String.valueOf(e.getMessage())));
                        return 0;
                }
                module.dataManager().saveCurrencies();
                module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_UPDATED, sender, b -> b
                                .with("%currency%", c::id)
                                .with("%field%", () -> field));
                return 1;
        }

        private int showCurrencyField(final CommandSender sender, final Currency c, final String field) {
                final String value;
                try {
                        value = switch (field) {
                                case "name" -> c.name();
                                case "symbol" -> c.symbol();
                                case "format" -> c.format();
                                case "decimals", "decimal_places", "precision" -> String.valueOf(c.decimalPlaces());
                                case "enabled" -> formatBoolean(c.isEnabled());
                                case "exchange" -> formatBoolean(c.isExchangeAllowed());
                                case "pay_allowed" -> formatBoolean(c.isPayAllowed());
                                case "bank_deposit_allowed" -> formatBoolean(c.isBankDepositAllowed());
                                case "bank_withdraw_allowed" -> formatBoolean(c.isBankWithdrawAllowed());
                                case "item_withdraw_allowed" -> formatBoolean(c.isItemWithdrawAllowed());
                                case "primary" -> formatBoolean(c.isPrimary());
                                case "start" -> c.startBalance().toPlainString();
                                case "min" -> c.minBalance().toPlainString();
                                case "max" -> c.maxBalance().toPlainString();
                                case "rate" -> c.exchangeRate().toPlainString();
                                case "spread" -> c.exchangeSpreadPercent().toPlainString();
                                case "pay_fee_percent" -> c.payFeePercent().toPlainString();
                                case "pay_fee_fixed" -> c.payFeeFixed().toPlainString();
                                case "pay_tax_percent" -> c.payTaxPercent().toPlainString();
                                case "exchange_fee_percent" -> c.exchangeFeePercent().toPlainString();
                                case "deposit_fee_percent" -> c.depositFeePercent().toPlainString();
                                case "withdraw_bank_fee_percent", "withdraw_fee_percent" -> c.withdrawBankFeePercent().toPlainString();
                                case "withdraw_item_fee_percent" -> c.withdrawItemFeePercent().toPlainString();
                                case "min_pay" -> c.minPayAmount().toPlainString();
                                case "max_pay" -> c.maxPayAmount().toPlainString();
                                case "min_exchange" -> c.minExchangeAmount().toPlainString();
                                case "max_exchange" -> c.maxExchangeAmount().toPlainString();
                                case "min_withdraw" -> c.minWithdrawAmount().toPlainString();
                                case "max_withdraw" -> c.maxWithdrawAmount().toPlainString();
                                case "min_deposit" -> c.minDepositAmount().toPlainString();
                                case "max_deposit" -> c.maxDepositAmount().toPlainString();
                                case "transfer_permission" -> formatValue(c.transferPermission());
                                case "receive_permission" -> formatValue(c.receivePermission());
                                case "own_permission" -> formatValue(c.ownPermission());
                                case "item_material" -> c.itemMaterial().name();
                                case "item_name" -> formatValue(c.itemName());
                                case "item_lore" -> c.itemLore() == null || c.itemLore().isEmpty()
                                                ? "none"
                                                : String.join(";", c.itemLore());
                                case "item_model" -> formatValue(c.itemModel());
                                case "item_custom_model_data" -> formatCustomModelData(c.itemCustomModelData());
                                case "item_glint" -> formatBoolean(c.isItemGlint());
                                default -> {
                                        module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_UNKNOWN_FIELD, sender);
                                        yield null;
                                }
                        };
                } catch (final Exception e) {
                        module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_INVALID_VALUE, sender,
                                        b -> b.with("%error%", () -> String.valueOf(e.getMessage())));
                        return 0;
                }
                if (value == null) {
                        return 0;
                }
                module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_VALUE, sender, b -> b
                                .with(EconomyPlaceholders.CURRENCY_NAME, c::name)
                                .with("%field%", () -> field)
                                .with("%value%", () -> value));
                return 1;
        }

        private CommandAPICommand buildSalaryCommand() {
                return new CommandAPICommand("salary")
                                .withPermission(EconomyPerms.COMMAND_ECO_SALARY)
                                .withSubcommands(
                                                new CommandAPICommand("info")
                                                                .executes(this::salaryInfo),
                                                new CommandAPICommand("run")
                                                                .withOptionalArguments(CommandArgumentConstants.string(
                                                                                CommandArgumentConstants.PLAYER,
                                                                                info -> CommandArgumentConstants
                                                                                                .onlinePlayerNames()))
                                                                .executes(this::salaryRunPlayer),
                                                new CommandAPICommand("preview")
                                                                .withArguments(CommandArgumentConstants.string(
                                                                                CommandArgumentConstants.PLAYER,
                                                                                info -> CommandArgumentConstants
                                                                                                .onlinePlayerNames()))
                                                                .executes(this::salaryPreview),
                                                new CommandAPICommand("role")
                                                                .withSubcommands(
                                                                                new CommandAPICommand("set")
                                                                                                .withArguments(CommandArgumentConstants
                                                                                                                .string("role",
                                                                                                                                info -> BankPerm.Role
                                                                                                                                                .displayNames()),
                                                                                                                new DoubleArgument(
                                                                                                                                ARG_AMOUNT,
                                                                                                                                0D))
                                                                                                .executes(this::salaryRoleSet),
                                                                                new CommandAPICommand("remove")
                                                                                                .withArguments(CommandArgumentConstants
                                                                                                                .string("role",
                                                                                                                                info -> BankPerm.Role
                                                                                                                                                .displayNames()))
                                                                                                .executes(this::salaryRoleRemove),
                                                                                new CommandAPICommand("list")
                                                                                                .executes(this::salaryRoleList)),
                                                new CommandAPICommand("member")
                                                                .withSubcommands(
                                                                                new CommandAPICommand("set")
                                                                                                .withArguments(CommandArgumentConstants
                                                                                                                .string(
                                                                                                                                CommandArgumentConstants.PLAYER,
                                                                                                                                info -> CommandArgumentConstants
                                                                                                                                                .onlinePlayerNames()),
                                                                                                                new DoubleArgument(
                                                                                                                                ARG_AMOUNT,
                                                                                                                                0D))
                                                                                                .withOptionalArguments(
                                                                                                                CommandArgumentConstants
                                                                                                                                .string(ARG_CURRENCY,
                                                                                                                                                info -> currencyIds(
                                                                                                                                                                module)))
                                                                                                .executes(this::salaryIndividualSet),
                                                                                new CommandAPICommand("remove")
                                                                                                .withArguments(CommandArgumentConstants
                                                                                                                .string(
                                                                                                                                CommandArgumentConstants.PLAYER,
                                                                                                                                info -> CommandArgumentConstants
                                                                                                                                                .onlinePlayerNames()))
                                                                                                .executes(this::salaryIndividualRemove),
                                                                                new CommandAPICommand("info")
                                                                                                .withArguments(CommandArgumentConstants
                                                                                                                .string(
                                                                                                                                CommandArgumentConstants.PLAYER,
                                                                                                                                info -> CommandArgumentConstants
                                                                                                                                                .onlinePlayerNames()))
                                                                                                .executes(this::salaryIndividualInfo)))
                                .executes(this::salaryInfo);
        }

        private int salaryInfo(final CommandSender sender, final CommandArguments args) {
                final var settings = module.settings();
                module.sendPrefixed(EconomyLang.SALARY_INFO, sender, b -> b
                                .with("%state%", () -> settings.isSalaryEnabled() ? "enabled" : "disabled")
                                .with("%interval%", () -> String.valueOf(settings.salaryInterval()))
                                .with("%currency%", settings::salaryCurrency)
                                .with("%currency_name%", settings::salaryCurrency)
                                .with("%mode%", () -> settings.salaryMode().name())
                                .with("%online_only%", () -> String.valueOf(settings.isSalaryOnlyOnline()))
                                .with("%skip_afk%", () -> String.valueOf(settings.isSalarySkipAfk())));
                return 1;
        }

        private int salaryRunAll(final CommandSender sender, final CommandArguments args) {
                if (!module.settings().isSalaryEnabled()) {
                        module.sendPrefixed(EconomyLang.SALARY_DISABLED, sender);
                        return 0;
                }
                module.salaryService().runAll(sender, true);
                return 1;
        }

        private int salaryRunPlayer(final CommandSender sender, final CommandArguments args) {
                final String playerName = args.getOptionalByClass(CommandArgumentConstants.PLAYER, String.class)
                                .orElse(null);
                if (playerName == null || playerName.isBlank()) {
                        return salaryRunAll(sender, args);
                }
                final java.util.UUID targetId = service.resolvePlayerId(playerName);
                if (targetId == null) {
                        module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                                        b -> b.with(GENERIC_INPUT, () -> playerName));
                        return 0;
                }
                final SalaryService.SalaryPaymentResult result = module.salaryService().payPlayer(targetId, true);
                if (!result.success()) {
                        module.sendPrefixed(EconomyLang.SALARY_PREVIEW_NONE, sender, b -> b
                                        .with("%player%", () -> playerName)
                                        .with("%reason%", () -> String.valueOf(result.message())));
                        return 0;
                }
                module.sendPrefixed(EconomyLang.SALARY_RUN_PLAYER, sender, b -> b
                                .with("%player%", () -> result.account() == null ? playerName : result.account().name())
                                .with("%amount%", () -> result.currency().format(result.amount()))
                                .with("%currency%", () -> result.currency().name())
                                .with("%currency_name%", () -> result.currency().name())
                                .with("%source%", result::source));
                return 1;
        }

        private int salaryPreview(final CommandSender sender, final CommandArguments args) {
                final String playerName = args.getOptionalByClass(CommandArgumentConstants.PLAYER, String.class)
                                .orElse("");
                final java.util.UUID targetId = service.resolvePlayerId(playerName);
                if (targetId == null) {
                        module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                                        b -> b.with(GENERIC_INPUT, () -> playerName));
                        return 0;
                }
                final SalaryService.SalaryPayout payout = module.salaryService().preview(targetId);
                if (!payout.payable()) {
                        module.sendPrefixed(EconomyLang.SALARY_PREVIEW_NONE, sender, b -> b
                                        .with("%player%", () -> playerName)
                                        .with("%reason%", () -> String.valueOf(payout.skipReason())));
                        return 0;
                }
                module.sendPrefixed(EconomyLang.SALARY_PREVIEW, sender, b -> b
                                .with("%player%", () -> payout.account() == null ? playerName : payout.account().name())
                                .with("%amount%", () -> payout.currency().format(payout.amount()))
                                .with("%currency%", () -> payout.currency().name())
                                .with("%currency_name%", () -> payout.currency().name())
                                .with("%source%", payout::sourceSummary)
                                .with("%mode%", () -> module.salaryService().salaryMode().name()));
                return 1;
        }

        private int salaryRoleSet(final CommandSender sender, final CommandArguments args) {
                final String roleName = args.getOptionalByClass("role", String.class).orElse("");
                final BankPerm.Role role = BankPerm.Role.from(roleName);
                if (role == null) {
                        module.sendPrefixed(EconomyLang.ERROR_INVALID_AMOUNT, sender,
                                        b -> b.with(GENERIC_INPUT, () -> roleName));
                        return 0;
                }
                final BigDecimal amount = BigDecimal
                                .valueOf(args.getOptionalByClass(ARG_AMOUNT, Double.class).orElse(0D));
                if (amount.signum() < 0) {
                        module.sendPrefixed(EconomyLang.ERROR_INVALID_AMOUNT, sender,
                                        b -> b.with(GENERIC_INPUT, () -> String.valueOf(amount)));
                        return 0;
                }
                module.settings().setSalaryRoleAmount(role, amount);
                module.getConfig().saveChanges();
                final String currencyId = module.settings().salaryCurrency();
                final Currency currency = module.service().resolveCurrency(currencyId);
                module.sendPrefixed(EconomyLang.SALARY_ROLE_SET, sender, b -> b
                                .with("%role%", role::displayName)
                                .with("%amount%", () -> currency == null ? amount.toPlainString() : currency.format(amount))
                                .with("%currency%", () -> currency == null ? currencyId : currency.name())
                                .with("%currency_name%", () -> currency == null ? currencyId : currency.name()));
                return 1;
        }

        private int salaryRoleRemove(final CommandSender sender, final CommandArguments args) {
                final String roleName = args.getOptionalByClass("role", String.class).orElse("");
                final BankPerm.Role role = BankPerm.Role.from(roleName);
                if (role == null) {
                        module.sendPrefixed(EconomyLang.ERROR_INVALID_AMOUNT, sender,
                                        b -> b.with(GENERIC_INPUT, () -> roleName));
                        return 0;
                }
                module.settings().setSalaryRoleAmount(role, BigDecimal.ZERO);
                module.getConfig().saveChanges();
                module.sendPrefixed(EconomyLang.SALARY_ROLE_REMOVED, sender, b -> b.with("%role%", role::displayName));
                return 1;
        }

        private int salaryRoleList(final CommandSender sender, final CommandArguments args) {
                final String currency = module.settings().salaryCurrency();
                module.sendPrefixed(EconomyLang.SALARY_ROLE_LIST_HEADER, sender, b -> b
                                .with("%currency%", () -> currency)
                                .with("%currency_name%", () -> currency));
                for (final BankPerm.Role role : BankPerm.Role.values()) {
                        final BigDecimal amount = module.settings().salaryRoleAmount(role);
                        module.sendPrefixed(EconomyLang.SALARY_ROLE_LIST_ENTRY, sender, b -> b
                                        .with("%role%", role::displayName)
                                        .with("%amount%", () -> String.valueOf(amount))
                                        .with("%currency%", () -> currency)
                                        .with("%currency_name%", () -> currency));
                }
                return 1;
        }

        private int salaryIndividualSet(final CommandSender sender, final CommandArguments args) {
                final String playerName = args.getOptionalByClass(CommandArgumentConstants.PLAYER, String.class)
                                .orElse("");
                final java.util.UUID targetId = service.resolvePlayerId(playerName);
                if (targetId == null) {
                        module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                                        b -> b.with(GENERIC_INPUT, () -> playerName));
                        return 0;
                }
                final BigDecimal amount = BigDecimal
                                .valueOf(args.getOptionalByClass(ARG_AMOUNT, Double.class).orElse(0D));
                if (amount.signum() < 0) {
                        module.sendPrefixed(EconomyLang.ERROR_INVALID_AMOUNT, sender,
                                        b -> b.with(GENERIC_INPUT, () -> String.valueOf(amount)));
                        return 0;
                }
                final String currencyId = args.getOptionalByClass(ARG_CURRENCY, String.class)
                                .orElse(module.settings().salaryCurrency());
                final Currency currency = resolveCurrency(module, sender, currencyId);
                if (currency == null) {
                        return 0;
                }
                final PlayerAccount account = service.getAccount(targetId);
                account.setSalaryOverride(amount, currency);
                service.persistAccount(account);
                module.sendPrefixed(EconomyLang.SALARY_INDIVIDUAL_SET, sender, b -> b
                                .with("%player%", account::name)
                                .with("%amount%", () -> currency.format(amount))
                                .with("%currency%", currency::name)
                                .with("%currency_name%", currency::name));
                return 1;
        }

        private int salaryIndividualRemove(final CommandSender sender, final CommandArguments args) {
                final String playerName = args.getOptionalByClass(CommandArgumentConstants.PLAYER, String.class)
                                .orElse("");
                final java.util.UUID targetId = service.resolvePlayerId(playerName);
                if (targetId == null) {
                        module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                                        b -> b.with(GENERIC_INPUT, () -> playerName));
                        return 0;
                }
                final PlayerAccount account = service.getAccount(targetId);
                account.clearSalaryOverride();
                service.persistAccount(account);
                module.sendPrefixed(EconomyLang.SALARY_INDIVIDUAL_REMOVED, sender,
                                b -> b.with("%player%", account::name));
                return 1;
        }

        private static Long parseDateArg(final String value, final boolean endOfDay) {
                if (value == null || value.isBlank()) {
                        return null;
                }
                final String raw = value.trim();
                boolean numeric = !raw.isEmpty();
                for (int i = 0; i < raw.length(); i++) {
                        if (!Character.isDigit(raw.charAt(i))) {
                                numeric = false;
                                break;
                        }
                }
                if (numeric) {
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
                                final java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter
                                                .ofPattern(pattern);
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

        private int salaryIndividualInfo(final CommandSender sender, final CommandArguments args) {
                final String playerName = args.getOptionalByClass(CommandArgumentConstants.PLAYER, String.class)
                                .orElse("");
                final java.util.UUID targetId = service.resolvePlayerId(playerName);
                if (targetId == null) {
                        module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender,
                                        b -> b.with(GENERIC_INPUT, () -> playerName));
                        return 0;
                }
                final PlayerAccount account = service.getAccount(targetId);
                if (!account.hasSalaryOverride() || account.salaryOverrideAmount() == null) {
                        module.sendPrefixed(EconomyLang.SALARY_INDIVIDUAL_NONE, sender,
                                        b -> b.with("%player%", account::name));
                        return 1;
                }
                final Currency currency = account.salaryOverrideCurrency() == null
                                ? module.service().resolveCurrency(module.settings().salaryCurrency())
                                : account.salaryOverrideCurrency();
                module.sendPrefixed(EconomyLang.SALARY_INDIVIDUAL_INFO, sender, b -> b
                                .with("%player%", account::name)
                                .with("%amount%",
                                                () -> currency == null ? String.valueOf(account.salaryOverrideAmount())
                                                                : currency.format(account.salaryOverrideAmount()))
                                .with("%currency%", () -> currency == null ? "Unknown" : currency.name()));
                return 1;
        }
}
