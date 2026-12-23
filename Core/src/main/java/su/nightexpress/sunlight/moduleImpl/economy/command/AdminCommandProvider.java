package su.nightexpress.sunlight.moduleImpl.economy.command;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.DoubleArgument;
import dev.jorel.commandapi.executors.CommandArguments;
import org.bukkit.command.CommandSender;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandArgumentConstants.Target;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyResult.EconomyResultAdminTransfer;
import su.nightexpress.sunlight.moduleImpl.economy.impl.ItemCurrency;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;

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
                        su.nightexpress.nightcore.core.config.CoreLang.ERROR_NO_PERMISSION.message().send(sender);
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
                                                                                info -> currencyIds(module)))
                                                .executes(this::giveCmd),
                                new CommandAPICommand("take")
                                                .withPermission(EconomyPerms.COMMAND_ECO_TAKE)
                                                .withArguments(CommandArgumentConstants.string(
                                                                CommandArgumentConstants.PLAYER,
                                                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                                                .withOptionalArguments(
                                                                CommandArgumentConstants.string(ARG_CURRENCY,
                                                                                info -> currencyIds(module)))
                                                .executes(this::takeCmd),
                                new CommandAPICommand("set")
                                                .withPermission(EconomyPerms.COMMAND_ECO_SET)
                                                .withArguments(CommandArgumentConstants.string(
                                                                CommandArgumentConstants.PLAYER,
                                                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                                                new DoubleArgument(ARG_AMOUNT, 0D))
                                                .withOptionalArguments(
                                                                CommandArgumentConstants.string(ARG_CURRENCY,
                                                                                info -> currencyIds(module)))
                                                .executes(this::setCmd),
                                new CommandAPICommand("reset")
                                                .withPermission(EconomyPerms.COMMAND_ECO_RESET)
                                                .withArguments(CommandArgumentConstants.string(
                                                                CommandArgumentConstants.PLAYER,
                                                                info -> CommandArgumentConstants.onlinePlayerNames()))
                                                .withOptionalArguments(
                                                                CommandArgumentConstants.string(ARG_CURRENCY,
                                                                                info -> currencyIds(module)))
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
                                                .executes((s, a) -> {
                                                        try {
                                                                final String file = module.historyService()
                                                                                .exportHistoryCsv();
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
                                                .withPermission(EconomyPerms.COMMAND)
                                                .withArguments(CommandArgumentConstants.string(
                                                                CommandArgumentConstants.PLAYER,
                                                                info -> CommandArgumentConstants.onlinePlayerNames()),
                                                                new DoubleArgument(ARG_AMOUNT, 0.01D))
                                                .withOptionalArguments(
                                                                CommandArgumentConstants.string(ARG_CURRENCY,
                                                                                info -> currencyIds(module)))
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
                                                                                                                                                "decimal_places",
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
                                                                                                                                                "own_permission")),
                                                                                                CommandArgumentConstants
                                                                                                                .string(ARG_VALUE,
                                                                                                                                info -> List.of("true",
                                                                                                                                                "false",
                                                                                                                                                "0",
                                                                                                                                                "1")))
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
                                                                                .executes(this::currencyPrimary))
                                                .executes((s, a) -> {
                                                        module.sendPrefixed(EconomyLang.ADMIN_CURRENCIES, s,
                                                                        b -> b.with("%list%", () -> String.join(", ",
                                                                                        currencyIds(module))));
                                                        return 1;
                                                }),
                                new CommandAPICommand("banks")
                                                .withPermission(EconomyPerms.COMMAND_ECO_BANK)
                                                .withSubcommands(AdminBankCommands.buildCommands(module)
                                                                .toArray(CommandAPICommand[]::new))
                                                .executes((s, a) -> {
                                                        module.sendPrefixed(EconomyLang.ADMIN_BANKS_USAGE, s);
                                                        return 0;
                                                }));

        }

        private int giveCmd(final CommandSender sender, final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender, args, null);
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
                                (double) args.get(ARG_AMOUNT),
                                (String) args.get(ARG_NOTE));
                if (handleResult(module, sender, result)) {
                        return 1;
                }
                result.sendMessage(module, sender);
                return 1;
        }

        private int takeCmd(final CommandSender sender, final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender, args, null);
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
                                (double) args.get(ARG_AMOUNT),
                                (String) args.get(ARG_NOTE));
                if (handleResult(module, sender, result)) {
                        return 1;
                }
                result.sendMessage(module, sender);
                return 1;
        }

        private int setCmd(final CommandSender sender, final CommandArguments args) {
                final Target target = CommandArgumentConstants.target(module, sender, args, null);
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
                                (double) args.get(ARG_AMOUNT),
                                (String) args.get(ARG_NOTE));
                if (handleResult(module, sender, result)) {
                        return 1;
                }
                result.sendMessage(module, sender);
                return 1;
        }

        private int toggleFreeze(final CommandSender sender, final CommandArguments args, final boolean freeze) {
                final Target target = CommandArgumentConstants.target(module, sender, args, null);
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
                final Target target = CommandArgumentConstants.target(module, sender, args, null);
                if (target == null) {
                        return 1;
                }
                final double amount = (double) args.get(ARG_AMOUNT);
                final Currency currency = resolveCurrency(module, sender, args);
                if (currency == null) {
                        return 0;
                }

                if (target.targetPlayer() == null || !target.targetPlayer().isOnline()) {
                        module.sendPrefixed(EconomyLang.ADMIN_ITEM_TARGET_OFFLINE, sender);
                        return 0;
                }
                target.targetPlayer().getInventory().addItem(new ItemCurrency(currency, amount).toItem());
                module.sendPrefixed(EconomyLang.ADMIN_ITEM_GIVE, sender, b -> b
                                .with("%amount%", () -> currency.format(amount))
                                .with("%target%", target::targetName));
                return 1;
        }

        private int setCurrencyEnabled(final CommandSender sender, final CommandArguments args, final boolean enabled) {
                final Currency currency = resolveCurrency(module, sender, args);
                if (currency == null) {
                        module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender);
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
                final Target target = CommandArgumentConstants.target(module, sender, args, null);
                if (target == null) {
                        return 1;
                }
                final Currency currency = resolveCurrency(module, sender, args);
                EconomyResultAdminTransfer result = null;
                if (currency == null) {
                        result = service.adminResetAll(target.targetId(), target.targetName(),
                                        (String) args.get(ARG_NOTE));
                } else {
                        result = service.adminReset(target.targetId(), target.targetName(),
                                        currency, (String) args.get(ARG_NOTE));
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
                                true, 0D,
                                0D, 1_000_000_000D);
                c.sanitize(module);
                module.dataManager().getCurrencies().put(id, c);
                module.dataManager().saveCurrencies();
                module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_CREATED, sender, b -> b.with("%currency%", () -> id));
                return 1;
        }

        private int currencyRate(final CommandSender sender, final CommandArguments args) {
                final Currency c = resolveCurrency(module, sender, args);
                if (c == null) {
                        module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender,
                                        b -> b.with(GENERIC_INPUT, () -> String.valueOf(args.get(ARG_CURRENCY))));
                        return 0;
                }
                c.setExchangeRate((double) args.get(ARG_RATE));
                module.dataManager().saveCurrencies();
                module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_RATE_SET, sender, b -> b
                                .with("%currency%", c::id)
                                .with("%rate%", () -> String.valueOf(c.exchangeRate())));
                return 1;
        }

        private int currencyPrimary(final CommandSender sender, final CommandArguments args) {
                final Currency target = resolveCurrency(module, sender, args);
                if (target == null) {
                        module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender);
                        return 0;
                }
                module.dataManager().getCurrencies().values().forEach(c -> c.setPrimary(c == target));
                module.dataManager().saveCurrencies();
                module.sendPrefixed(EconomyLang.ADMIN_CURRENCY_PRIMARY_SET, sender,
                                b -> b.with("%currency%", target::id));
                return 1;
        }

        private int currencyDelete(final CommandSender sender, final CommandArguments args) {
                final Currency c = resolveCurrency(module, sender, args);
                if (c == null) {
                        module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender);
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
                        module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender);
                        return 0;
                }
                module.sendPrefixed(EconomyLang.ECO_CURRENCY_INFO, sender, b -> b
                                .with(EconomyPlaceholders.CURRENCY_NAME, c::name)
                                .with("%currency_id%", c::id)
                                .with("%enabled%", () -> String.valueOf(c.isEnabled()))
                                .with("%primary%", () -> String.valueOf(c.isPrimary()))
                                .with("%rate%", () -> String.valueOf(c.exchangeRate()))
                                .with("%symbol%", c::symbol));
                return 1;
        }

        private int currencyEdit(final CommandSender sender, final CommandArguments args) {
                final Currency c = resolveCurrency(module, sender, args);
                if (c == null) {
                        module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender);
                        return 0;
                }
                final String field = String.valueOf(args.get("field")).toLowerCase(Locale.ROOT);
                final String value = String.valueOf(args.get(ARG_VALUE));
                try {
                        switch (field) {
                                case "name" -> c.setName(value);
                                case "symbol" -> c.setSymbol(value);
                                case "format" -> c.setFormat(value);
                                case "decimals", "decimal_places", "precision" ->
                                        c.setDecimalPlaces(Integer.parseInt(value));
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
                                case "start" -> c.setStartBalance(Double.parseDouble(value));
                                case "min" -> c.setMinBalance(Double.parseDouble(value));
                                case "max" -> c.setMaxBalance(Double.parseDouble(value));
                                case "rate" -> c.setExchangeRate(Double.parseDouble(value));
                                case "spread" -> c.setExchangeSpreadPercent(Double.parseDouble(value));
                                case "pay_fee_percent" -> c.setPayFeePercent(Double.parseDouble(value));
                                case "pay_fee_fixed" -> c.setPayFeeFixed(Double.parseDouble(value));
                                case "pay_tax_percent" -> c.setPayTaxPercent(Double.parseDouble(value));
                                case "exchange_fee_percent" -> c.setExchangeFeePercent(Double.parseDouble(value));
                                case "deposit_fee_percent" -> c.setDepositFeePercent(Double.parseDouble(value));
                                case "withdraw_bank_fee_percent" ->
                                        c.setWithdrawBankFeePercent(Double.parseDouble(value));
                                case "withdraw_item_fee_percent" ->
                                        c.setWithdrawItemFeePercent(Double.parseDouble(value));
                                case "min_pay" -> c.setMinPayAmount(Double.parseDouble(value));
                                case "max_pay" -> c.setMaxPayAmount(Double.parseDouble(value));
                                case "min_exchange" -> c.setMinExchangeAmount(Double.parseDouble(value));
                                case "max_exchange" -> c.setMaxExchangeAmount(Double.parseDouble(value));
                                case "min_withdraw" -> c.setMinWithdrawAmount(Double.parseDouble(value));
                                case "max_withdraw" -> c.setMaxWithdrawAmount(Double.parseDouble(value));
                                case "min_deposit" -> c.setMinDepositAmount(Double.parseDouble(value));
                                case "max_deposit" -> c.setMaxDepositAmount(Double.parseDouble(value));
                                case "transfer_permission" -> c.setTransferPermission(value);
                                case "receive_permission" -> c.setReceivePermission(value);
                                case "own_permission" -> c.setOwnPermission(value);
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

}
