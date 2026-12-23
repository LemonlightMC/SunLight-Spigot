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

import java.util.List;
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

    public static UUID resolveUUID(final CommandSender sender) {
        return sender instanceof final Player player ? player.getUniqueId() : null;
    }

    public static Set<String> currencyIds(final EconomyModule module) {
        return module.dataManager().getCurrencies().keySet();
    }

    public static List<UUID> bankIds(final EconomyModule module, final Player player) {
        if (player == null) {
            return List.copyOf(module.dataManager().getBanks().keySet());
        }

        return module.bankService().banksOf(player.getUniqueId()).stream().map(BankAccount::id).toList();
    }

    public static Argument<String> bankArg(final EconomyModule module) {
        return new StringArgument(ARG_BANK).replaceSuggestions(
                ArgumentSuggestions.stringCollection(info -> {
                    if (info.sender() instanceof final Player p) {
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

    public static Argument<String> roleArg() {
        return new StringArgument(ARG_ROLE)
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
        final Object rawObj = args.get("target");
        if (rawObj == null || !(rawObj instanceof final String raw) || raw.isBlank()) {
            return module.service().resolveCurrency(null);
        }
        final Currency currency = module.service().resolveCurrency(raw);
        if (currency == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender,
                    b -> b.with(GENERIC_INPUT, () -> raw == null ? "default" : raw));
        }
        return currency;
    }

    public static Currency resolveCurrency(final EconomyModule module, final CommandSender sender, final String id) {
        final Currency currency = module.service().resolveCurrency(id == null ? null : id);
        if (currency == null) {
            module.sendPrefixed(EconomyLang.ERROR_UNKNOWN_CURRENCY, sender,
                    b -> b.with(GENERIC_INPUT, () -> id == null ? "default" : id));
        }
        return currency;
    }

    public static boolean handleConfirm(final EconomyModule module, final CommandSender sender,
            final EconomyResult<?> result) {
        if (result.confirmation == null) {
            return false;
        }
        if (sender instanceof final Player player) {
            module.confirmationService().openConfirm(player, result.confirmation);
        } else {
            result.sendMessage(module, sender);
        }
        return true;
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
}
