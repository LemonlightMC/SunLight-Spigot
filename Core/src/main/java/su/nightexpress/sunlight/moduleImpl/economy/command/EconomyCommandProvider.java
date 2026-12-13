package su.nightexpress.sunlight.moduleImpl.economy.command;

import dev.jorel.commandapi.CommandAPICommand;
import dev.jorel.commandapi.arguments.DoubleArgument;
import dev.jorel.commandapi.executors.CommandArguments;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import su.nightexpress.nightcore.core.config.CoreLang;
import su.nightexpress.sunlight.command.CommandArgumentConstants;
import su.nightexpress.sunlight.command.CommandProvider;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyLang;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPerms;
import su.nightexpress.sunlight.moduleImpl.economy.config.EconomyPlaceholders;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.service.EconomyService;
import su.nightexpress.sunlight.utils.Utils;

import java.util.Map;
import java.util.UUID;

import static su.nightexpress.sunlight.moduleImpl.economy.command.EconomyCommandUtil.*;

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
                        CommandArgumentConstants.targetArgument(info -> CommandArgumentConstants.onlinePlayerNames()))
                .executes(this::balance));

        register(new CommandAPICommand("wallet")
                .withFullDescription(EconomyLang.COMMAND_WALLET_DESC.text())
                .withPermission(EconomyPerms.COMMAND_WALLET)
                .withRequirement(s -> s instanceof Player)
                .executes((sender, args) -> {
                    module.openWallet((Player) sender);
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
                .executes(this::pay));

        register(new CommandAPICommand("paytoggle")
                .withPermission(EconomyPerms.COMMAND_PAY_TOGGLE)
                .withRequirement(s -> s instanceof Player)
                .executes((sender, args) -> {
                    final Player p = (Player) sender;
                    final EconomyAccount acc = service.getAccount(p.getUniqueId());
                    acc.setPayEnabled(!acc.isPayEnabled());
                    acc.markDirty();
                    module.sendPrefixed(acc.isPayEnabled() ? EconomyLang.PAY_TOGGLE_ON : EconomyLang.PAY_TOGGLE_OFF, p);
                    return 1;
                }));

        register(new CommandAPICommand("baltoptoggle")
                .withPermission(EconomyPerms.COMMAND_BALTOP_TOGGLE)
                .withRequirement(s -> s instanceof Player)
                .executes((sender, args) -> {
                    final Player p = (Player) sender;
                    final EconomyAccount acc = service.getAccount(p.getUniqueId());
                    acc.setBaltopHidden(!acc.isBaltopHidden());
                    acc.markDirty();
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
                    final UUID targetId = resolvePlayerOrNotify(module, service, p, targetName);
                    if (targetId == null)
                        return 0;

                    final EconomyAccount acc = service.getAccount(p.getUniqueId());
                    if (acc.isTrusted(targetId))
                        acc.removeTrusted(targetId);
                    else
                        acc.addTrusted(targetId);

                    module.sendPrefixed(
                            acc.isTrusted(targetId) ? EconomyLang.TRUSTED_ADDED : EconomyLang.TRUSTED_REMOVED,
                            p, b -> b.with(EconomyPlaceholders.TARGET, () -> Utils.nameOf(targetId)));
                    return 1;
                }));

        register(new CommandAPICommand("trustedmode")
                .withPermission(EconomyPerms.COMMAND_PAY_TOGGLE)
                .withRequirement(s -> s instanceof Player)
                .executes((sender, args) -> {
                    final Player p = (Player) sender;
                    final EconomyAccount acc = service.getAccount(p.getUniqueId());
                    acc.setTrustedOnly(!acc.isTrustedOnly());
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
                .withRequirement(s -> s instanceof Player)
                .withArguments(
                        CommandArgumentConstants.string(ARG_FROM, info -> currencyIds(module)),
                        CommandArgumentConstants.string(ARG_TO, info -> currencyIds(module)),
                        new DoubleArgument(ARG_AMOUNT, 0.01D))
                .executes(this::exchange));

        register(new CommandAPICommand("confirm")
                .withRequirement(s -> s instanceof Player)
                .executes((sender, args) -> {
                    final boolean ok = module.confirmationService().confirm(((Player) sender).getUniqueId());
                    if (!ok)
                        module.sendPrefixed(EconomyLang.ERROR_OPERATION_FAILED, sender);
                    return ok ? 1 : 0;
                }));

        register(new CommandAPICommand("history")
                .withFullDescription(EconomyLang.COMMAND_HISTORY_DESC.text())
                .withPermission(EconomyPerms.COMMAND_HISTORY)
                .withAliases("transactions")
                .withOptionalArguments(new dev.jorel.commandapi.arguments.GreedyStringArgument(ARG_FILTERS))
                .executes(this::history));

        register(new CommandAPICommand("payrequest")
                .withPermission(EconomyPerms.COMMAND_PAYREQUEST)
                .withRequirement(s -> s instanceof Player)
                .withArguments(
                        CommandArgumentConstants.string(CommandArgumentConstants.PLAYER,
                                info -> CommandArgumentConstants.onlinePlayerNames()),
                        new DoubleArgument(ARG_AMOUNT, 0.01D))
                .withOptionalArguments(CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)))
                .executes(this::payRequest));

        register(new CommandAPICommand("payrequests")
                .withPermission(EconomyPerms.COMMAND_PAYREQUEST)
                .withRequirement(s -> s instanceof Player)
                .executes(this::payRequestsList));

        register(new CommandAPICommand("payaccept")
                .withPermission(EconomyPerms.COMMAND_PAY)
                .withRequirement(s -> s instanceof Player)
                .withArguments(CommandArgumentConstants.string("id", info -> java.util.List.of()))
                .executes(this::payAccept));

        register(new CommandAPICommand("paydeny")
                .withPermission(EconomyPerms.COMMAND_PAYREQUEST)
                .withRequirement(s -> s instanceof Player)
                .withArguments(CommandArgumentConstants.string("id", info -> java.util.List.of()))
                .executes(this::payDeny));

        register(new CommandAPICommand("fees")
                .withPermission(EconomyPerms.COMMAND_FEES)
                .executes(this::fees));

        register(new CommandAPICommand("limits")
                .withPermission(EconomyPerms.COMMAND_LIMITS)
                .executes(this::limitsInfo));

        register(new CommandAPICommand("itemwithdraw")
                .withPermission(EconomyPerms.COMMAND_ECO_ITEM_WITHDRAW)
                .withRequirement(s -> s instanceof Player)
                .withArguments(new DoubleArgument(ARG_AMOUNT, 0.01D))
                .withOptionalArguments(CommandArgumentConstants.string(ARG_CURRENCY, info -> currencyIds(module)))
                .executes(this::itemWithdraw));
    }

    private int balance(final CommandSender sender, final CommandArguments args) {
        final String curId = (String) args.get(ARG_CURRENCY);
        final Currency currency = currencyOrDefault(module, service, sender, curId);
        if (currency == null)
            return 0;

        final var target = CommandArgumentConstants.target(args);
        final String targetName = target == null ? null : target.playerName();
        final UUID targetId;
        if (targetName != null) {
            if (!sender.hasPermission(EconomyPerms.COMMAND_BALANCE_OTHERS)) {
                module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, sender);
                return 0;
            }
            final UUID resolved = resolvePlayerOrNotify(module, service, sender, targetName);
            if (resolved == null)
                return 0;
            targetId = resolved;
        } else {
            if (!(sender instanceof final Player p)) {
                module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
                return 0;
            }
            targetId = p.getUniqueId();
        }

        final EconomyAccount acc = service.getAccount(targetId);
        final String formatted = currency.format(acc.getBalance(currency.id()));
        if (sender instanceof final Player p && p.getUniqueId().equals(targetId)) {
            module.sendPrefixed(EconomyLang.BALANCE_SELF, sender, b -> b
                    .with(EconomyPlaceholders.BALANCE, () -> formatted)
                    .with(EconomyPlaceholders.CURRENCY_NAME, currency::name));
        } else {
            module.sendPrefixed(EconomyLang.BALANCE_OTHER, sender, b -> b
                    .with(EconomyPlaceholders.PLAYER, acc::ownerName)
                    .with(EconomyPlaceholders.BALANCE, () -> formatted)
                    .with(EconomyPlaceholders.CURRENCY_NAME, currency::name));
        }
        return 1;
    }

    private int pay(final CommandSender sender, final CommandArguments args) {
        final Player player = (Player) sender;
        final String targetName = (String) args.get(CommandArgumentConstants.PLAYER);
        final double amount = (double) args.get(ARG_AMOUNT);
        final String curId = (String) args.get(ARG_CURRENCY);
        final Currency currency = currencyOrDefault(module, service, sender, curId);
        if (currency == null)
            return 0;

        final UUID target = resolvePlayerOrNotify(module, service, sender, targetName);
        if (target == null)
            return 0;

        final EconomyService.OperationResult res = service.pay(player.getUniqueId(), target, currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (res.confirmation != null) {
            sendConfirm(module, player, currency, "PAY", res);
            return 1;
        }
        if (!res.success) {
            handleFail(module, service, player, currency, res, targetName);
            return 0;
        }

        final String tname = Utils.nameOf(target);
        module.sendPrefixed(EconomyLang.PAY_SENT, player, b -> b
                .with(EconomyPlaceholders.TARGET, () -> tname)
                .with(EconomyPlaceholders.CURRENCY_NAME, currency::name)
                .with(EconomyPlaceholders.GROSS, () -> currency.format(res.gross))
                .with(EconomyPlaceholders.FEE, () -> currency.format(res.fee))
                .with(EconomyPlaceholders.TAX, () -> currency.format(res.tax))
                .with(EconomyPlaceholders.NET, () -> currency.format(res.net)));

        final Player tp = player.getServer().getPlayer(target);
        if (tp != null) {
            module.sendPrefixed(EconomyLang.PAY_RECEIVED, tp, b -> b
                    .with(EconomyPlaceholders.PLAYER, player::getName)
                    .with(EconomyPlaceholders.CURRENCY_NAME, currency::name)
                    .with(EconomyPlaceholders.NET, () -> currency.format(res.net)));
        }
        return 1;
    }

    private int baltop(final CommandSender sender, final CommandArguments args) {
        final String curId = (String) args.get(ARG_CURRENCY);
        final Currency currency = currencyOrDefault(module, service, sender, curId);
        if (currency == null)
            return 0;

        final var list = service.getBaltop(currency.id());
        sender.sendMessage("§6§lTop " + currency.namePlural() + " §7(baltop)");
        int i = 1;
        for (final var e : list) {
            sender.sendMessage(
                    "§e#" + i + " §f" + Utils.nameOf(e.getKey()) + " §8- §a" + currency.format(e.getValue()));
            i++;
        }
        if (list.isEmpty())
            sender.sendMessage("§7No data available yet.");
        return 1;
    }

    private int exchange(final CommandSender sender, final CommandArguments args) {
        final Player player = (Player) sender;
        final Currency from = currencyOrDefault(module, service, sender, (String) args.get(ARG_FROM));
        final Currency to = currencyOrDefault(module, service, sender, (String) args.get(ARG_TO));
        if (from == null || to == null)
            return 0;

        final double amount = (double) args.get(ARG_AMOUNT);
        final EconomyService.OperationResult res = service.exchange(player.getUniqueId(), from, to, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (res.confirmation != null) {
            sendConfirm(module, player, from, "EXCHANGE", res);
            return 1;
        }
        if (!res.success) {
            handleFail(module, service, player, from, res, null);
            return 0;
        }

        module.sendPrefixed(EconomyLang.EXCHANGE_DONE, player, b -> b
                .with(EconomyPlaceholders.GROSS, () -> from.format(res.gross))
                .with(EconomyPlaceholders.CURRENCY_NAME, from::name)
                .with(EconomyPlaceholders.NET, () -> to.format(res.net))
                .with(EconomyPlaceholders.TARGET, to::name)
                .with(EconomyPlaceholders.FEE, () -> from.format(res.fee))
                .with("%rate%", () -> String.format(java.util.Locale.US, "%.6f", res.rate))
                .with("%spread%", () -> to.format(res.spread))
                .with("%debit%", () -> from.format(res.gross + res.fee)));
        return 1;
    }

    private int history(final CommandSender sender, final CommandArguments args) {
        final String raw = (String) args.get(ARG_FILTERS);
        final Map<String, String> flags = parseFlags(raw);
        int page = Math.max(1, parseIntFlag(flags, "page", 1));
        String targetName = flag(flags, "player", "target");
        final String currency = flag(flags, "currency");
        final String bank = flag(flags, "bank");
        final String payer = flag(flags, "payer");
        final String receiver = flag(flags, "receiver");

        if (raw != null && !raw.isBlank() && flags.isEmpty()) {
            final String[] parts = raw.trim().split("\\s+");
            for (final String p : parts) {
                if (p.matches("\\d+"))
                    page = Math.max(1, Integer.parseInt(p));
                else if (targetName == null)
                    targetName = p;
            }
        } else if (raw != null && !raw.isBlank()) {
            final int idx = raw.indexOf("--");
            if (idx > 0) {
                final String head = raw.substring(0, idx).trim();
                for (final String p : head.split("\\s+")) {
                    if (p.isBlank())
                        continue;
                    if (p.matches("\\d+"))
                        page = Math.max(1, Integer.parseInt(p));
                    else if (targetName == null)
                        targetName = p;
                }
            }
        }

        final UUID targetId;
        if (targetName != null) {
            if (!sender.hasPermission(EconomyPerms.COMMAND_HISTORY_OTHERS)) {
                module.sendPrefixed(EconomyLang.ERROR_NO_PERMISSION, sender);
                return 0;
            }
            final UUID resolved = resolvePlayerOrNotify(module, service, sender, targetName);
            if (resolved == null)
                return 0;
            targetId = resolved;
        } else {
            if (!(sender instanceof final Player p)) {
                module.sendPrefixed(CoreLang.COMMAND_EXECUTION_PLAYER_ONLY, sender);
                return 0;
            }
            targetId = p.getUniqueId();
        }

        final UUID payerId = payer == null ? null : service.resolvePlayerId(payer).orElse(null);
        final UUID receiverId = receiver == null ? null : service.resolvePlayerId(receiver).orElse(null);
        if (payer != null && payerId == null) {
            module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender);
            return 0;
        }
        if (receiver != null && receiverId == null) {
            module.sendPrefixed(EconomyLang.ERROR_TARGET_NOT_FOUND, sender);
            return 0;
        }

        module.openHistory(sender, targetId, page, currency, payerId, receiverId, bank);
        return 1;
    }

    private int itemWithdraw(final CommandSender sender, final CommandArguments args) {
        final Player player = (Player) sender;
        final double amount = (double) args.get(ARG_AMOUNT);
        final String curId = (String) args.get(ARG_CURRENCY);
        final Currency currency = currencyOrDefault(module, service, sender, curId);
        if (currency == null)
            return 0;

        final EconomyService.OperationResult res = service.withdrawToItem(player.getUniqueId(), currency, amount,
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (res.confirmation != null) {
            sendConfirm(module, player, currency, "ITEM_WITHDRAW", res);
            return 1;
        }
        if (!res.success) {
            handleFail(module, service, player, currency, res, null);
            return 0;
        }

        player.sendMessage("§aWithdrew §f" + currency.format(res.net) + " §aas a currency item (fee "
                + currency.format(res.fee) + ").");
        return 1;
    }

    private int payRequest(final CommandSender sender, final CommandArguments args) {
        final Player player = (Player) sender;
        final String targetName = (String) args.get(CommandArgumentConstants.PLAYER);
        final double amount = (double) args.get(ARG_AMOUNT);
        final Currency currency = currencyOrDefault(module, service, sender, (String) args.get(ARG_CURRENCY));
        if (currency == null)
            return 0;
        final UUID targetId = resolvePlayerOrNotify(module, service, sender, targetName);
        if (targetId == null)
            return 0;
        if (targetId.equals(player.getUniqueId())) {
            module.sendPrefixed(EconomyLang.ERROR_SELF_PAY, player);
            return 0;
        }
        final EconomyService.PayRequest req = service.createPayRequest(player.getUniqueId(), targetId, currency.id(),
                amount);
        module.sendPrefixed(EconomyLang.PAYREQUEST_SENT, player,
                b -> b.with(EconomyPlaceholders.TARGET, () -> Utils.nameOf(targetId))
                        .with(EconomyPlaceholders.AMOUNT, () -> currency.format(amount))
                        .with(EconomyPlaceholders.CURRENCY_NAME, currency::name)
                        .with("%request_id%", req::id));
        final Player target = player.getServer().getPlayer(targetId);
        if (target != null) {
            module.sendPrefixed(EconomyLang.PAYREQUEST_RECEIVED, target,
                    b -> b.with(EconomyPlaceholders.PLAYER, player::getName)
                            .with(EconomyPlaceholders.AMOUNT, () -> currency.format(amount))
                            .with(EconomyPlaceholders.CURRENCY_NAME, currency::name)
                            .with("%request_id%", req::id));
        }
        return 1;
    }

    private int payRequestsList(final CommandSender sender, final CommandArguments args) {
        final Player player = (Player) sender;
        final var list = service.getPayRequests(player.getUniqueId());
        if (list.isEmpty()) {
            module.sendPrefixed(EconomyLang.PAYREQUEST_NONE, player);
            return 1;
        }
        module.sendPrefixed(EconomyLang.PAYREQUEST_LIST_HEADER, player,
                b -> b.with("%count%", () -> String.valueOf(list.size())));
        for (final EconomyService.PayRequest req : list) {
            final Currency c = module.dataManager().getCurrency(req.currencyId());
            module.sendPrefixed(EconomyLang.PAYREQUEST_LIST_ENTRY, player, b -> b
                    .with("%request_id%", req::id)
                    .with(EconomyPlaceholders.PLAYER, () -> Utils.nameOf(req.from()))
                    .with(EconomyPlaceholders.AMOUNT,
                            () -> c == null ? String.valueOf(req.amount()) : c.format(req.amount()))
                    .with(EconomyPlaceholders.CURRENCY_NAME, () -> c == null ? req.currencyId() : c.name())
                    .with("%expires%", () -> new java.text.SimpleDateFormat("HH:mm:ss")
                            .format(new java.util.Date(req.expiresAt()))));
        }
        return 1;
    }

    private int payAccept(final CommandSender sender, final CommandArguments args) {
        final Player player = (Player) sender;
        final String id = (String) args.get("id");
        final var reqOpt = service.getPayRequest(player.getUniqueId(), id);
        if (reqOpt.isEmpty()) {
            module.sendPrefixed(EconomyLang.ERROR_NOT_FOUND, player);
            return 0;
        }
        final EconomyService.PayRequest req = reqOpt.get();
        final Currency currency = currencyOrDefault(module, service, sender, req.currencyId());
        if (currency == null)
            return 0;
        final EconomyService.OperationResult res = service.pay(player.getUniqueId(), req.from(), currency, req.amount(),
                player.hasPermission(EconomyPerms.BYPASS_CONFIRM),
                player.hasPermission(EconomyPerms.BYPASS_FEE) || player.hasPermission(EconomyPerms.BYPASS_TAX));
        if (res.confirmation != null) {
            sendConfirm(module, player, currency, "PAY", res);
            return 1;
        }
        if (!res.success) {
            handleFail(module, service, player, currency, res, Utils.nameOf(req.from()));
            return 0;
        }
        service.denyPayRequest(player.getUniqueId(), req.id()); // consume
        module.sendPrefixed(EconomyLang.PAYREQUEST_ACCEPTED, player, b -> b.with("%request_id%", req::id));
        final Player from = player.getServer().getPlayer(req.from());
        if (from != null) {
            module.sendPrefixed(EconomyLang.PAY_RECEIVED, from, b -> b
                    .with(EconomyPlaceholders.PLAYER, player::getName)
                    .with(EconomyPlaceholders.CURRENCY_NAME, currency::name)
                    .with(EconomyPlaceholders.NET, () -> currency.format(res.net)));
        }
        return 1;
    }

    private int payDeny(final CommandSender sender, final CommandArguments args) {
        final Player player = (Player) sender;
        final String id = (String) args.get("id");
        if (!service.denyPayRequest(player.getUniqueId(), id)) {
            module.sendPrefixed(EconomyLang.ERROR_NOT_FOUND, player);
            return 0;
        }
        module.sendPrefixed(EconomyLang.PAYREQUEST_DENIED, player, b -> b.with("%request_id%", () -> id));
        return 1;
    }

    private int fees(final CommandSender sender, final CommandArguments args) {
        module.sendPrefixed(EconomyLang.FEES_INFO, sender, b -> b
                .with("%pay_fee%", () -> String.valueOf(module.settings().paymentFeePercent()))
                .with("%pay_fixed%", () -> String.valueOf(module.settings().paymentFeeFixed()))
                .with("%pay_tax%", () -> String.valueOf(module.settings().paymentTaxPercent()))
                .with("%exchange_fee%", () -> String.valueOf(module.settings().exchangeFeePercent()))
                .with("%deposit_fee%", () -> String.valueOf(module.settings().depositFeePercent()))
                .with("%withdraw_fee%", () -> String.valueOf(module.settings().withdrawFeePercent())));
        return 1;
    }

    private int limitsInfo(final CommandSender sender, final CommandArguments args) {
        module.sendPrefixed(EconomyLang.LIMITS_INFO, sender, b -> b
                .with("%pay_min%", () -> String.valueOf(module.settings().payMinAmount()))
                .with("%pay_max%", () -> formatLimit(module.settings().payMaxAmount()))
                .with("%pay_daily%", () -> formatLimit(module.settings().payDailyLimit()))
                .with("%pay_count%", () -> String.valueOf(module.settings().payDailyCount()))
                .with("%pay_cooldown%", () -> String.valueOf(module.settings().payCooldownSeconds()))
                .with("%confirm%", () -> String.valueOf(module.settings().confirmThresholdAmount())));
        return 1;
    }

    private String formatLimit(final double v) {
        return v < 0D ? "unlimited" : String.valueOf(v);
    }
}
