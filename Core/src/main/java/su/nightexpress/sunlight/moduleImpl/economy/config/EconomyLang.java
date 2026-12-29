package su.nightexpress.sunlight.moduleImpl.economy.config;

import org.bukkit.Sound;

import su.nightexpress.nightcore.locale.LangEntry;
import su.nightexpress.nightcore.locale.entry.MessageLocale;
import su.nightexpress.nightcore.locale.entry.TextLocale;
import su.nightexpress.sunlight.config.Lang;

import static su.nightexpress.nightcore.util.text.night.wrapper.TagWrappers.*;

public class EconomyLang extends Lang {

        private static final String IN = "%input%";
        private static final String CUR = "%currency_name%";
        private static final String AMT = "%amount%";
        private static final String BAL = "%balance%";
        private static final String PLR = "%player%";
        private static final String TGT = "%target%";
        private static final String GROSS = "%gross%";
        private static final String FEE = "%fee%";
        private static final String TAX = "%tax%";
        private static final String NET = "%net%";
        private static final String OP = "%operation%";
        private static final String PAGE = "%page%";
        private static final String MAX = "%max_page%";
        private static final String BANK = "%bank%";

        public static final TextLocale COMMAND_BALANCE_DESC = LangEntry.builder("Economy.Command.Balance.Desc")
                        .text("View balance.");
        public static final TextLocale COMMAND_WALLET_DESC = LangEntry.builder("Economy.Command.Wallet.Desc")
                        .text("Open wallet.");
        public static final TextLocale COMMAND_PAY_DESC = LangEntry.builder("Economy.Command.Pay.Desc")
                        .text("Pay another player.");
        public static final TextLocale COMMAND_BALTOP_DESC = LangEntry.builder("Economy.Command.Baltop.Desc")
                        .text("View top balances.");
        public static final TextLocale COMMAND_EXCHANGE_DESC = LangEntry.builder("Economy.Command.Exchange.Desc")
                        .text("Exchange currencies.");
        public static final TextLocale COMMAND_HISTORY_DESC = LangEntry.builder("Economy.Command.History.Desc")
                        .text("View transaction history.");
        public static final TextLocale COMMAND_BANK_DESC = LangEntry.builder("Economy.Command.Bank.Desc")
                        .text("Bank commands.");
        public static final TextLocale COMMAND_ECO_DESC = LangEntry.builder("Economy.Command.Eco.Desc")
                        .text("Economy admin commands.");

        public static final MessageLocale ERROR_NO_PERMISSION = LangEntry.builder("Economy.Error.NoPermission")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("You don't have permission to do that."));
        public static final MessageLocale ERROR_UNKNOWN_CURRENCY = LangEntry.builder("Economy.Error.UnknownCurrency")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO,
                                        GRAY.wrap("Currency " + SOFT_RED.wrap(IN) + " does not exist."));
        public static final MessageLocale ERROR_NO_CURRENCIES = LangEntry.builder("Economy.Error.NoCurrencies")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO,
                                        GRAY.wrap("No currencies have been created yet."));
        public static final MessageLocale ERROR_UNKNOWN_BANKTYPE = LangEntry.builder("Economy.Error.UnknownBankType")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO,
                                        GRAY.wrap("Bank Type " + SOFT_RED.wrap(IN) + " does not exist."));
        public static final MessageLocale ERROR_SAME_CURRENCY = LangEntry.builder("Economy.Error.SameCurrency")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO,
                                        GRAY.wrap("Currency " + SOFT_RED.wrap(IN)
                                                        + " is the same as the source currency."));
        public static final MessageLocale ERROR_INVALID_AMOUNT = LangEntry.builder("Economy.Error.InvalidAmount")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO,
                                        GRAY.wrap("Amount " + SOFT_RED.wrap(IN) + " is invalid."));
        public static final MessageLocale ERROR_INSUFFICIENT_FUNDS = LangEntry
                        .builder("Economy.Error.InsufficientFunds").chatMessage(
                                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("You need " + SOFT_RED.wrap(AMT) + " " + CUR
                                                        + ", but you only have " + WHITE.wrap(BAL) + "."));
        public static final MessageLocale ERROR_TARGET_NOT_FOUND = LangEntry.builder("Economy.Error.TargetNotFound")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO,
                                        GRAY.wrap("Player/account " + SOFT_RED.wrap(IN) + " was not found."));
        public static final MessageLocale ERROR_PAY_DISABLED = LangEntry.builder("Economy.Error.PayDisabled")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO,
                                        GRAY.wrap(WHITE.wrap(TGT) + " is not accepting payments."));
        public static final MessageLocale ERROR_SELF_PAY = LangEntry.builder("Economy.Error.SelfPay").chatMessage(
                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("You can't pay yourself."));
        public static final MessageLocale ERROR_LIMIT_EXCEEDED = LangEntry.builder("Economy.Error.LimitExceeded")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO,
                                        GRAY.wrap("This operation would exceed a configured balance limit."));
        public static final MessageLocale ERROR_MAX_BALANCE = LangEntry.builder("Economy.Error.MaxBalance").chatMessage(
                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("This operation would exceed the maximum balance."));
        public static final MessageLocale ERROR_MIN_BALANCE = LangEntry.builder("Economy.Error.MinBalance").chatMessage(
                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("This operation would go below the minimum balance."));
        public static final MessageLocale ERROR_DAILY_LIMIT = LangEntry.builder("Economy.Error.DailyLimit").chatMessage(
                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("You have reached a daily limit for this operation."));
        public static final MessageLocale ERROR_TRANSACTION_CANCELLED = LangEntry
                        .builder("Economy.Error.TransactionCancelled").chatMessage(
                                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("This transaction was cancelled."));
        public static final MessageLocale DEPOSIT_SENT = LangEntry.builder("Economy.DepositSent").chatMessage(
                        GREEN.wrap("Deposited " + GREEN.wrap("%gross%") + " " + GREEN.wrap("%currency_name%")
                                        + "."));
        public static final MessageLocale WITHDRAW_SENT = LangEntry.builder("Economy.WithdrawSent").chatMessage(
                        GREEN.wrap("Withdrew " + GREEN.wrap("%gross%") + " " + GREEN.wrap("%currency_name%") + "."));
        public static final MessageLocale ERROR_FROZEN = LangEntry.builder("Economy.Error.Frozen").chatMessage(
                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("This account is frozen."));
        public static final MessageLocale ERROR_NOT_TRUSTED = LangEntry.builder("Economy.Error.NotTrusted").chatMessage(
                        Sound.ENTITY_VILLAGER_NO,
                        GRAY.wrap(WHITE.wrap(TGT) + " only accepts payments from trusted players."));
        public static final MessageLocale ERROR_APPROVAL = LangEntry.builder("Economy.Error.ApprovalRequired")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO,
                                        GRAY.wrap("This bank withdrawal requires owner approval/permission."));
        public static final MessageLocale ERROR_EXCHANGE_DISABLED = LangEntry.builder("Economy.Error.ExchangeDisabled")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO,
                                        GRAY.wrap("Exchange is not available for the selected currency."));
        public static final MessageLocale ERROR_CONFIRM_REQUIRED = LangEntry.builder("Economy.Error.ConfirmRequired")
                        .chatMessage(
                                        Sound.BLOCK_NOTE_BLOCK_BELL,
                                        GRAY.wrap("Confirm: " + WHITE.wrap(OP) + " " + ORANGE.wrap(GROSS)
                                                        + " (fee " + YELLOW.wrap(FEE) + ", tax " + YELLOW.wrap(TAX)
                                                        + ", net " + GREEN.wrap(NET) + "). Use /confirm."));
        public static final MessageLocale ERROR_OPERATION_FAILED = LangEntry.builder("Economy.Error.OperationFailed")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("The operation could not be completed."));

        public static final MessageLocale BALANCE_SELF = LangEntry.builder("Economy.Balance.Self").chatMessage(
                        GRAY.wrap("Balance: " + GREEN.wrap(BAL) + "."));
        public static final MessageLocale BALANCE_OTHER = LangEntry.builder("Economy.Balance.Other").chatMessage(
                        GRAY.wrap(WHITE.wrap(PLR) + "'s balance: " + GREEN.wrap(BAL) + "."));
        public static final MessageLocale BALANCE_SELF_LIST_HEADER = LangEntry.builder("Economy.Balance.SelfList.Header")
                        .chatMessage(GRAY.wrap("Account summary:"));
        public static final MessageLocale BALANCE_OTHER_LIST_HEADER = LangEntry.builder("Economy.Balance.OtherList.Header")
                        .chatMessage(GRAY.wrap("Account summary for " + WHITE.wrap(PLR) + ":"));
        public static final MessageLocale BALANCE_LIST_ENTRY = LangEntry.builder("Economy.Balance.List.Entry")
                        .chatMessage(DARK_GRAY.wrap("• ") + WHITE.wrap(CUR) + GRAY.wrap(": ") + GREEN.wrap(BAL));
        public static final MessageLocale BALANCE_SUMMARY = LangEntry.builder("Economy.Balance.Summary")
                        .chatMessage(GRAY.wrap("Currency: " + WHITE.wrap(CUR) + " " + DARK_GRAY.wrap("(" + "%currency_id%" + ")"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Wallet: " + GREEN.wrap("%wallet%"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Bank total: " + GREEN.wrap("%bank_total%"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Total: " + GREEN.wrap("%total%"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Recent gain/loss (24h): " + GREEN.wrap("%gain_24h%")
                                                        + GRAY.wrap(" / ") + SOFT_RED.wrap("%loss_24h%"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Last transaction: " + WHITE.wrap("%last_tx%")));
        public static final MessageLocale PAY_SENT = LangEntry.builder("Economy.Pay.Sent").chatMessage(
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        GRAY.wrap("You sent " + GREEN.wrap(NET) + " to " + WHITE.wrap(TGT) + " "
                                        + DARK_GRAY.wrap("(paid " + GROSS + ", fee " + FEE + ", tax " + TAX + ")")
                                        + "."));
        public static final MessageLocale PAY_RECEIVED = LangEntry.builder("Economy.Pay.Received").chatMessage(
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        GRAY.wrap("You received " + GREEN.wrap(NET) + " from " + WHITE.wrap(PLR) + "."));

        public static final MessageLocale EXCHANGE_DONE = LangEntry.builder("Economy.Exchange.Done").chatMessage(
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        GRAY.wrap("Exchanged " + ORANGE.wrap(GROSS) + " -> " + GREEN.wrap(NET)
                                        + DARK_GRAY.wrap(" (rate " + "%rate%" + ", spread " + "%spread%" + ", fee "
                                                        + FEE + ", debit " + "%debit%" + ")")
                                        + "."));

        public static final MessageLocale EXCHANGE_PREVIEW = LangEntry.builder("Economy.Exchange.Preview").chatMessage(
                        GRAY.wrap("Preview: " + ORANGE.wrap(GROSS) + " -> " + GREEN.wrap(NET)
                                        + DARK_GRAY.wrap(" (rate " + "%rate%" + ", spread " + "%spread%" + ", fee "
                                                        + FEE + ", debit " + "%debit%" + ")")
                                        + "."));

        public static final MessageLocale EXCHANGE_CONFIRM = LangEntry.builder("Economy.Exchange.Confirm").chatMessage(
                        GRAY.wrap("Confirm: " + ORANGE.wrap(GROSS) + " -> " + GREEN.wrap(NET)
                                        + DARK_GRAY.wrap(" (rate " + "%rate%" + ", spread " + "%spread%" + ", fee "
                                                        + FEE + ", debit " + "%debit%" + ")")
                                        + ". Use /confirm."));

        // item withdraw/redeem messages
        public static final MessageLocale ITEM_REDEEM = LangEntry.builder("Economy.Item.Redeem")
                        .chatMessage(Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                                        GRAY.wrap("Redeemed ") + WHITE.wrap("%item_count%") + WHITE.wrap("x ")
                                                        + WHITE.wrap("%item_name%") + GRAY.wrap(" for ")
                                                        + GREEN.wrap(NET) + GRAY.wrap("."));

        public static final MessageLocale ITEM_WITHDRAW = LangEntry.builder("Economy.Item.Withdraw").chatMessage(
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        GRAY.wrap("Withdrew " + GREEN.wrap(NET) + " for "
                                        + WHITE.wrap("%item_count%") + "x " + WHITE.wrap("%item_name%") + "."));

        public static final MessageLocale ADMIN_GIVE = LangEntry.builder("Economy.Admin.Give").chatMessage(
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        GRAY.wrap("Gave " + GREEN.wrap(AMT) + " to " + WHITE.wrap(TGT) + "."));
        public static final MessageLocale ADMIN_TAKE = LangEntry.builder("Economy.Admin.Take").chatMessage(
                        Sound.BLOCK_NOTE_BLOCK_PLING,
                        GRAY.wrap("Took " + SOFT_RED.wrap(AMT) + " from " + WHITE.wrap(TGT) + "."));
        public static final MessageLocale ADMIN_SET = LangEntry.builder("Economy.Admin.Set").chatMessage(
                        Sound.BLOCK_NOTE_BLOCK_PLING,
                        GRAY.wrap("Set " + WHITE.wrap(TGT) + "'s " + WHITE.wrap(CUR) + " balance to " + GREEN.wrap(AMT)
                                        + "."));

        public static final MessageLocale DAILY_REWARD = LangEntry.builder("Economy.DailyReward").chatMessage(
                        GRAY.wrap("You claimed your daily reward of " + GREEN.wrap(AMT) + "."));

        public static final MessageLocale SALARY_RECEIVED = LangEntry.builder("Economy.Salary.Received").chatMessage(
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        GRAY.wrap("You received salary: " + GREEN.wrap(AMT)
                                        + DARK_GRAY.wrap(" (" + "%source%" + ")") + "."));
        public static final MessageLocale SALARY_INFO = LangEntry.builder("Economy.Salary.Info").chatMessage(
                        GRAY.wrap("Salary: " + WHITE.wrap("%state%") + ", interval " + WHITE.wrap("%interval%") + "s, currency "
                                        + WHITE.wrap(CUR) + ", mode " + WHITE.wrap("%mode%") + ", online-only "
                                        + WHITE.wrap("%online_only%") + ", skip-afk " + WHITE.wrap("%skip_afk%") + "."));
        public static final MessageLocale SALARY_ROLE_SET = LangEntry.builder("Economy.Salary.RoleSet").chatMessage(
                        GRAY.wrap("Set salary for role " + WHITE.wrap("%role%") + " to " + GREEN.wrap(AMT) + "."));
        public static final MessageLocale SALARY_ROLE_REMOVED = LangEntry.builder("Economy.Salary.RoleRemoved").chatMessage(
                        GRAY.wrap("Removed salary for role " + WHITE.wrap("%role%") + "."));
        public static final MessageLocale SALARY_ROLE_LIST_HEADER = LangEntry.builder("Economy.Salary.RoleList.Header")
                        .chatMessage(GRAY.wrap("Role salaries " + DARK_GRAY.wrap("(" + CUR + ")") + ":"));
        public static final MessageLocale SALARY_ROLE_LIST_ENTRY = LangEntry.builder("Economy.Salary.RoleList.Entry")
                        .chatMessage(GRAY.wrap("- " + WHITE.wrap("%role%") + ": " + GREEN.wrap(AMT)));
        public static final MessageLocale SALARY_INDIVIDUAL_SET = LangEntry.builder("Economy.Salary.Individual.Set")
                        .chatMessage(GRAY.wrap("Set individual salary for " + WHITE.wrap(PLR) + " to " + GREEN.wrap(AMT) + "."));
        public static final MessageLocale SALARY_INDIVIDUAL_REMOVED = LangEntry.builder("Economy.Salary.Individual.Removed")
                        .chatMessage(GRAY.wrap("Removed individual salary for " + WHITE.wrap(PLR) + "."));
        public static final MessageLocale SALARY_INDIVIDUAL_INFO = LangEntry.builder("Economy.Salary.Individual.Info")
                        .chatMessage(GRAY.wrap("Individual salary for " + WHITE.wrap(PLR) + ": " + GREEN.wrap(AMT) + " "
                                        + WHITE.wrap(CUR) + "."));
        public static final MessageLocale SALARY_INDIVIDUAL_NONE = LangEntry.builder("Economy.Salary.Individual.None")
                        .chatMessage(GRAY.wrap("No individual salary override is set for " + WHITE.wrap(PLR) + "."));
        public static final MessageLocale SALARY_PREVIEW = LangEntry.builder("Economy.Salary.Preview").chatMessage(
                        GRAY.wrap("Salary preview for " + WHITE.wrap(PLR) + ": " + GREEN.wrap(AMT)
                                        + DARK_GRAY.wrap(" (source: " + "%source%" + ", mode: " + "%mode%" + ")") + "."));
        public static final MessageLocale SALARY_PREVIEW_NONE = LangEntry.builder("Economy.Salary.Preview.None")
                        .chatMessage(GRAY.wrap("No salary would be paid to " + WHITE.wrap(PLR) + " "
                                        + DARK_GRAY.wrap("(" + "%reason%" + ")") + "."));
        public static final MessageLocale SALARY_RUN_RESULT = LangEntry.builder("Economy.Salary.Run.Result").chatMessage(
                        GRAY.wrap("Salary run complete: paid " + GREEN.wrap("%paid%") + GRAY.wrap(", skipped ")
                                        + WHITE.wrap("%skipped%") + GRAY.wrap(", failed ") + SOFT_RED.wrap("%failed%")
                                        + GRAY.wrap(", total ") + GREEN.wrap(AMT) + "."));
        public static final MessageLocale SALARY_RUN_PLAYER = LangEntry.builder("Economy.Salary.Run.Player").chatMessage(
                        GRAY.wrap("Salary payout for " + WHITE.wrap(PLR) + ": " + GREEN.wrap(AMT)
                                        + DARK_GRAY.wrap(" (" + "%source%" + ")") + "."));
        public static final MessageLocale SALARY_DISABLED = LangEntry.builder("Economy.Salary.Disabled").chatMessage(
                        Sound.ENTITY_VILLAGER_NO,
                        GRAY.wrap("Salary system is disabled."));

        public static final MessageLocale PAY_TOGGLE_ON = LangEntry.builder("Economy.PayToggle.On")
                        .chatMessage(GRAY.wrap("You are now accepting payments."));
        public static final MessageLocale PAY_TOGGLE_OFF = LangEntry.builder("Economy.PayToggle.Off")
                        .chatMessage(GRAY.wrap("You are no longer accepting payments."));
        public static final MessageLocale BALTOP_TOGGLE_ON = LangEntry.builder("Economy.BaltopToggle.On")
                        .chatMessage(GRAY.wrap("You are now hidden from baltop."));
        public static final MessageLocale BALTOP_TOGGLE_OFF = LangEntry.builder("Economy.BaltopToggle.Off")
                        .chatMessage(GRAY.wrap("You are now visible on baltop."));
        public static final MessageLocale ACCOUNT_FROZEN = LangEntry.builder("Economy.Account.Frozen")
                        .chatMessage(GRAY.wrap("Account of " + WHITE.wrap(TGT) + " is now frozen."));
        public static final MessageLocale ACCOUNT_UNFROZEN = LangEntry.builder("Economy.Account.Unfrozen")
                        .chatMessage(GRAY.wrap("Account of " + WHITE.wrap(TGT) + " is now unfrozen."));
        public static final MessageLocale TRUSTED_ADDED = LangEntry.builder("Economy.Account.TrustedAdded")
                        .chatMessage(GRAY.wrap("Added " + WHITE.wrap(TGT) + " to your trusted list."));
        public static final MessageLocale TRUSTED_REMOVED = LangEntry.builder("Economy.Account.TrustedRemoved")
                        .chatMessage(GRAY.wrap("Removed " + WHITE.wrap(TGT) + " from your trusted list."));
        public static final MessageLocale TRUSTED_MODE = LangEntry.builder("Economy.Account.TrustedMode")
                        .chatMessage(GRAY.wrap("Trusted-only payments: " + WHITE.wrap("%state%") + "."));

        public static final MessageLocale HISTORY_HEADER = LangEntry.builder("Economy.History.Header").chatMessage(
                        GRAY.wrap("Transaction history for " + WHITE.wrap(PLR) + " "
                                        + DARK_GRAY.wrap("(page " + PAGE + "/" + MAX + ", %total% total)") + ":")
                                + "\n" + DARK_GRAY.wrap("Filters: page:<n> currency:<id> type:<type> from:<player> to:<player> bank:true since:<yyyy-MM-dd> until:<yyyy-MM-dd>"));
        public static final MessageLocale EXPORT_DONE = LangEntry.builder("Economy.Admin.ExportDone")
                        .chatMessage(GRAY.wrap("Exported history to " + WHITE.wrap("%file%") + "."));
        public static final MessageLocale REPORT_HEADER = LangEntry.builder("Economy.Admin.ReportHeader")
                        .chatMessage(GRAY.wrap("Economy report: accounts " + WHITE.wrap("%accounts%") + ", banks "
                                        + WHITE.wrap("%banks%") + "."));

        public static final MessageLocale BANK_CREATED = LangEntry.builder("Economy.Bank.Created")
                        .chatMessage(GRAY.wrap("Created bank " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_UPDATED = LangEntry.builder("Economy.Bank.Updated")
                        .chatMessage(GRAY.wrap("Updated bank " + WHITE.wrap(BANK) + "."));

        public static final TextLocale UI_WALLET_TITLE = LangEntry.builder("Economy.UI.Wallet.Title").text("Wallet");
        public static final TextLocale UI_HISTORY_TITLE = LangEntry.builder("Economy.UI.History.Title")
                        .text("Transaction History");
        public static final TextLocale UI_BANK_TITLE = LangEntry.builder("Economy.UI.Bank.Title").text("Bank");
        public static final TextLocale UI_EXCHANGE_TITLE = LangEntry.builder("Economy.UI.Exchange.Title")
                        .text("Exchange");
        public static final TextLocale UI_CONFIRM_TITLE = LangEntry.builder("Economy.UI.Confirm.Title")
                        .text("Confirm Operation");

        public static final TextLocale DIALOG_CONFIRM_TITLE = LangEntry.builder("Economy.Dialog.Confirm.Title")
                        .text("Confirm Operation");
        public static final TextLocale DIALOG_AMOUNT_TITLE = LangEntry.builder("Economy.Dialog.Amount.Title")
                        .text("Enter Amount");

        // New bank/economy messages
        public static final MessageLocale ERROR_BANK_NOT_FOUND = LangEntry.builder("Economy.Error.BankNotFound")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("Bank " + SOFT_RED.wrap(IN)
                                                        + " was not found or you don't have access."));
        public static final MessageLocale ERROR_SAME_BANK = LangEntry.builder("Economy.Error.SameBank")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, GRAY.wrap("Source and target bank must be different."));
        public static final MessageLocale ERROR_CURRENCY_DISABLED = LangEntry.builder("Economy.Error.CurrencyDisabled")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, GRAY.wrap("That currency is not available."));
        public static final MessageLocale ERROR_AMOUNT_TOO_SMALL = LangEntry.builder("Economy.Error.AmountTooSmall")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, GRAY.wrap("That amount is too small after fees/limits."));
        public static final MessageLocale ERROR_MIN_AMOUNT = LangEntry.builder("Economy.Error.MinAmount")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, GRAY.wrap("Amount is below the minimum allowed for this operation."));
        public static final MessageLocale ERROR_MAX_AMOUNT = LangEntry.builder("Economy.Error.MaxAmount")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, GRAY.wrap("Amount exceeds the maximum allowed for this operation."));
        public static final MessageLocale ERROR_INSUFFICIENT_BANK_FUNDS = LangEntry.builder("Economy.Error.InsufficientBankFunds")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, GRAY.wrap("The bank does not have enough funds."));
        public static final MessageLocale BANK_TRANSFER_DONE = LangEntry.builder("Economy.Bank.Transfer.Done")
                        .chatMessage(Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                                        GRAY.wrap("Transferred " + GREEN.wrap(NET)
                                                        + " from " + WHITE.wrap("%from_bank%") + " to " + WHITE.wrap("%to_bank%")
                                                        + DARK_GRAY.wrap(" (gross " + GROSS + ", fee " + FEE + ")") + "."));
        public static final MessageLocale ERROR_BANK_FROZEN = LangEntry.builder("Economy.Error.BankFrozen").chatMessage(
                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("This bank is frozen."));
        public static final MessageLocale ERROR_NOT_FOUND = LangEntry.builder("Economy.Error.NotFound").chatMessage(
                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("The requested entry was not found."));
        public static final MessageLocale ERROR_NOT_PENDING = LangEntry.builder("Economy.Error.NotPending").chatMessage(
                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("This request is no longer pending."));
        public static final MessageLocale ERROR_ALREADY_EXISTS = LangEntry.builder("Economy.Error.AlreadyExists")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("That already exists."));
        public static final MessageLocale ERROR_BANK_LIMIT = LangEntry.builder("Economy.Error.BankLimit").chatMessage(
                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("You cannot own more banks."));

        public static final MessageLocale BANK_INFO = LangEntry.builder("Economy.Bank.Info").chatMessage(
                        GRAY.wrap("Bank: " + WHITE.wrap(BANK) + " " + DARK_GRAY.wrap("(" + "%bank_id%" + ")") + " type "
                                        + WHITE.wrap("%bank_type%") + ", owner " + WHITE.wrap("%owner%") + ", members "
                                        + WHITE.wrap("%members%") + ", frozen " + WHITE.wrap("%frozen%")));
        public static final MessageLocale BANK_BALANCE = LangEntry.builder("Economy.Bank.Balance").chatMessage(
                        GRAY.wrap("Bank " + WHITE.wrap(BANK) + " balance: " + GREEN.wrap(BAL) + "."));
        public static final MessageLocale BANK_LIST_HEADER = LangEntry.builder("Economy.Bank.List.Header").chatMessage(
                        GRAY.wrap("Your banks " + DARK_GRAY.wrap("(" + "%count%" + ")") + ":"));
        public static final MessageLocale BANK_LIST_NONE = LangEntry.builder("Economy.Bank.List.None").chatMessage(
                        GRAY.wrap("You have no banks!"));
        public static final MessageLocale BANK_LIST_ENTRY = LangEntry.builder("Economy.Bank.List.Entry").chatMessage(
                        GRAY.wrap("- " + WHITE.wrap(BANK) + " " + DARK_GRAY
                                        .wrap("(" + "%bank_id%" + ", " + "%bank_type%" + ", role " + "%role%" + ")")
                                        + "%selected%"));
        public static final MessageLocale BANK_SELECTED = LangEntry.builder("Economy.Bank.Selected").chatMessage(
                        GRAY.wrap("Selected bank: " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_RENAMED = LangEntry.builder("Economy.Bank.Renamed").chatMessage(
                        GRAY.wrap("Renamed bank to " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_TYPE_SET = LangEntry.builder("Economy.Bank.TypeSet").chatMessage(
                        GRAY.wrap("Set bank " + WHITE.wrap(BANK) + " type to " + WHITE.wrap("%bank_type%") + "."));
        public static final MessageLocale BANK_APPROVAL_SET = LangEntry.builder("Economy.Bank.ApprovalSet").chatMessage(
                        GRAY.wrap("Bank " + WHITE.wrap(BANK) + " approval threshold: " + WHITE.wrap("%value%") + "."));
        public static final MessageLocale BANK_MEMBER_LIMIT_SET = LangEntry.builder("Economy.Bank.MemberLimitSet")
                        .chatMessage(GRAY.wrap("Set " + WHITE.wrap(TGT) + " daily withdraw limit in "
                                        + WHITE.wrap(BANK) + " to " + WHITE.wrap("%value%") + "."));
        public static final MessageLocale BANK_MEMBER_LIMIT_INFO = LangEntry.builder("Economy.Bank.MemberLimitInfo")
                        .chatMessage(GRAY.wrap("Member daily withdraw limit for " + WHITE.wrap(TGT) + " in "
                                        + WHITE.wrap(BANK) + ": " + WHITE.wrap("%value%")));

        public static final MessageLocale BANK_AUDIT_HEADER = LangEntry.builder("Economy.Bank.Audit.Header")
                        .chatMessage(GRAY.wrap("Audit log for " + WHITE.wrap(BANK) + " "
                                        + DARK_GRAY.wrap("(page %page%/%max_page%)") + ":"));
        public static final MessageLocale BANK_AUDIT_ENTRY = LangEntry.builder("Economy.Bank.Audit.Entry").chatMessage(
                        DARK_GRAY.wrap("- ") + GRAY.wrap("%entry%"));
        public static final MessageLocale BANK_LEFT = LangEntry.builder("Economy.Bank.Left").chatMessage(
                        GRAY.wrap("You left bank " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_DISBANDED = LangEntry.builder("Economy.Bank.Disbanded").chatMessage(
                        GRAY.wrap("Bank " + WHITE.wrap(BANK) + " was disbanded."));
        public static final MessageLocale BANK_INVITE_SENT = LangEntry.builder("Economy.Bank.InviteSent").chatMessage(
                        GRAY.wrap("Invited " + WHITE.wrap(TGT) + " to bank " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_INVITE_RECEIVED = LangEntry.builder("Economy.Bank.InviteReceived")
                        .chatMessage(Sound.BLOCK_NOTE_BLOCK_BELL,
                                        GRAY.wrap("You were invited to bank " + WHITE.wrap(BANK) + " by "
                                                        + WHITE.wrap(PLR) + ". Use "
                                                        + WHITE.wrap("/bank accept " + BANK) + " or "
                                                        + WHITE.wrap("/bank deny " + BANK) + "."));
        public static final MessageLocale BANK_INVITE_ACCEPTED = LangEntry.builder("Economy.Bank.InviteAccepted")
                        .chatMessage(GRAY.wrap("You joined bank " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_INVITE_DENIED = LangEntry.builder("Economy.Bank.InviteDenied")
                        .chatMessage(GRAY.wrap("You denied invite to bank " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_INVITES_HEADER = LangEntry.builder("Economy.Bank.Invites.Header")
                        .chatMessage(GRAY.wrap("Bank invites " + DARK_GRAY.wrap("(" + "%count%" + ")") + ":"));
        public static final MessageLocale BANK_INVITES_ENTRY = LangEntry.builder("Economy.Bank.Invites.Entry")
                        .chatMessage(GRAY.wrap("- " + WHITE.wrap(BANK) + " " + DARK_GRAY
                                        .wrap("by " + "%inviter%" + ", expires " + "%expires%")));
        public static final MessageLocale BANK_APPROVAL_PENDING = LangEntry.builder("Economy.Bank.ApprovalPending")
                        .chatMessage(Sound.BLOCK_NOTE_BLOCK_BELL,
                                        GRAY.wrap("Withdrawal request " + WHITE.wrap("%request_id%") + " for "
                                                        + ORANGE.wrap(GROSS)
                                                        + " is pending approval in " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_APPROVAL_REQUESTED_NOTIFY = LangEntry.builder("Economy.Bank.ApprovalRequestedNotify")
                        .chatMessage(Sound.BLOCK_NOTE_BLOCK_BELL,
                                        GRAY.wrap("Bank " + WHITE.wrap(BANK) + ": " + WHITE.wrap("%player%")
                                                        + " requested withdrawal " + ORANGE.wrap("%amount%")
                                                        + DARK_GRAY.wrap(" (id " + "%request_id%" + ")") + "."));
        public static final MessageLocale BANK_APPROVAL_APPROVED = LangEntry.builder("Economy.Bank.ApprovalApproved")
                        .chatMessage(GRAY.wrap("Approved withdrawal request " + WHITE.wrap("%request_id%") + " in "
                                        + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_APPROVAL_DENIED = LangEntry.builder("Economy.Bank.ApprovalDenied")
                        .chatMessage(GRAY.wrap("Denied withdrawal request " + WHITE.wrap("%request_id%") + " in "
                                        + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_DEPOSIT_ALL = LangEntry.builder("Economy.Bank.DepositAll").chatMessage(
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        GRAY.wrap("Deposited " + GREEN.wrap(NET) + " to " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_WITHDRAW_ALL = LangEntry.builder("Economy.Bank.WithdrawAll").chatMessage(
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        GRAY.wrap("Withdrew " + GREEN.wrap(NET) + " from " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_PERMISSION_SET = LangEntry.builder("Economy.Bank.PermissionSet")
                        .chatMessage(GRAY.wrap("Set " + WHITE.wrap("%perm%") + " for " + WHITE.wrap(TGT) + " in "
                                        + WHITE.wrap(BANK) + " to " + WHITE.wrap("%state%") + "."));
        public static final MessageLocale BANK_OWNER_SET = LangEntry.builder("Economy.Bank.OwnerSet").chatMessage(
                        GRAY.wrap("Transferred bank " + WHITE.wrap(BANK) + " ownership to " + WHITE.wrap(TGT) + "."));
        public static final MessageLocale BANK_OWNER_CANT_LEAVE = LangEntry.builder("Economy.Bank.OwnerCantLeave")
                        .chatMessage(RED.wrap("Owner cannot leave! Transfer ownership or disband!"));
        public static final MessageLocale BANK_ALREADY_OWNER = LangEntry.builder("Economy.Bank.AlreadyOwner")
                        .chatMessage(RED.wrap("That player is already the owner!"));
        public static final MessageLocale BANK_NOT_A_MEMBER = LangEntry.builder("Economy.Bank.NotAMember")
                        .chatMessage(RED.wrap("You are not a member of this bank!"));

        public static final MessageLocale ECO_RESET = LangEntry.builder("Economy.Admin.Reset").chatMessage(
                        Sound.BLOCK_NOTE_BLOCK_PLING,
                        GRAY.wrap("Reset " + WHITE.wrap(TGT) + "'s " + WHITE.wrap(CUR) + " balance."));

        public static final MessageLocale ECO_RESET_ALL = LangEntry.builder("Economy.Admin.ResetAll").chatMessage(
                        Sound.BLOCK_NOTE_BLOCK_PLING,
                        GRAY.wrap("Reset all " + WHITE.wrap(TGT) + " balances."));
        public static final MessageLocale ECO_CURRENCY_DELETED = LangEntry.builder("Economy.Admin.CurrencyDeleted")
                        .chatMessage(Sound.BLOCK_NOTE_BLOCK_PLING,
                                        GRAY.wrap("Deleted currency " + WHITE.wrap(CUR) + "."));
        public static final MessageLocale ECO_CURRENCY_INFO = LangEntry.builder("Economy.Admin.CurrencyInfo")
                        .chatMessage(GRAY.wrap("Currency: " + WHITE.wrap(CUR) + " " + DARK_GRAY.wrap("(" + "%currency_id%" + ")"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Enabled: " + WHITE.wrap("%currency_enabled%"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Primary: " + WHITE.wrap("%currency_primary%"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Exchange rate: " + WHITE.wrap("%currency_rate%"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Symbol: " + WHITE.wrap("%currency_symbol%"))
                                        + "\n" + GRAY.wrap("Item:")
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Material: " + WHITE.wrap("%item_material%"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Name: " + WHITE.wrap("%item_name%"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Lore: " + WHITE.wrap("%item_lore%"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Model: " + WHITE.wrap("%item_model%"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Custom model data: " + WHITE.wrap("%item_custom_model_data%"))
                                        + "\n" + DARK_GRAY.wrap("• ") + GRAY.wrap("Glint: " + WHITE.wrap("%item_glint%")));
        public static final MessageLocale ECO_BANK_FROZEN = LangEntry.builder("Economy.Admin.BankFrozen").chatMessage(
                        GRAY.wrap("Bank " + WHITE.wrap(BANK) + " frozen: " + WHITE.wrap("%state%") + "."));
        public static final MessageLocale PAYREQUEST_SENT = LangEntry.builder("Economy.PayRequest.Sent").chatMessage(
                        GRAY.wrap("Sent pay request to " + WHITE.wrap(TGT) + " for " + GREEN.wrap(AMT) + " "
                                        + DARK_GRAY.wrap("(id " + "%request_id%" + ")") + "."));
        public static final MessageLocale PAYREQUEST_RECEIVED = LangEntry.builder("Economy.PayRequest.Received")
                        .chatMessage(Sound.BLOCK_NOTE_BLOCK_BELL,
                                        GRAY.wrap(WHITE.wrap(PLR) + " requested " + GREEN.wrap(AMT) + ". Use "
                                                        + WHITE.wrap("/payrequest accept " + "%request_id%") + " or "
                                                        + WHITE.wrap("/payrequest deny " + "%request_id%") + "."));
        public static final MessageLocale PAYREQUEST_NONE = LangEntry.builder("Economy.PayRequest.None").chatMessage(
                        GRAY.wrap("You have no pending pay requests."));
        public static final MessageLocale PAYREQUEST_LIST_HEADER = LangEntry.builder("Economy.PayRequest.List.Header")
                        .chatMessage(GRAY.wrap("Pay requests " + DARK_GRAY.wrap("(" + "%count%" + ")") + ":"));
        public static final MessageLocale PAYREQUEST_LIST_ENTRY = LangEntry.builder("Economy.PayRequest.List.Entry")
                        .chatMessage(GRAY.wrap("- " + WHITE.wrap("%request_id%") + ": " + WHITE.wrap(PLR) + " -> "
                                        + GREEN.wrap(AMT)
                                        + DARK_GRAY.wrap(" (expires " + "%expires%" + ")")));
        public static final MessageLocale PAYREQUEST_ACCEPTED = LangEntry.builder("Economy.PayRequest.Accepted")
                        .chatMessage(GRAY.wrap("Accepted pay request " + WHITE.wrap("%request_id%") + "."));
        public static final MessageLocale PAYREQUEST_DENIED = LangEntry.builder("Economy.PayRequest.Denied")
                        .chatMessage(GRAY.wrap("Denied pay request " + WHITE.wrap("%request_id%") + "."));
        public static final MessageLocale HISTORY_USAGE = LangEntry.builder("Economy.History.Usage").chatMessage(
                        GRAY.wrap("Usage: " + WHITE.wrap("/transactions [player] [page:<n>] [currency:<id>] [type:<type>] [from:<player>] [to:<player>] [bank:true] [since:<yyyy-MM-dd>] [until:<yyyy-MM-dd>]")
                                        + "."));
        public static final MessageLocale HISTORY_INVALID_TYPE = LangEntry.builder("Economy.History.InvalidType")
                        .chatMessage(SOFT_RED.wrap("Unknown transaction type: " + WHITE.wrap("%type%") + "."));
        public static final MessageLocale HISTORY_INVALID_DATE = LangEntry.builder("Economy.History.InvalidDate")
                        .chatMessage(SOFT_RED.wrap("Invalid date: " + WHITE.wrap("%value%") + ". Use yyyy-MM-dd, yyyy-MM-dd HH:mm or epoch millis."));
        public static final MessageLocale FEES_INFO = LangEntry.builder("Economy.Info.Fees").chatMessage(
                        GRAY.wrap("Fees: pay " + WHITE.wrap("%pay_fee%") + "% + " + WHITE.wrap("%pay_fixed%") + " tax "
                                        + WHITE.wrap("%pay_tax%") + "%, exchange " + WHITE.wrap("%exchange_fee%")
                                        + "%, bank deposit " + WHITE.wrap("%deposit_fee%") + "%, bank withdraw "
                                        + WHITE.wrap("%withdraw_fee%") + "%."));
        public static final MessageLocale LIMITS_INFO = LangEntry.builder("Economy.Info.Limits").chatMessage(
                        GRAY.wrap("Limits: pay min " + WHITE.wrap("%pay_min%") + " max " + WHITE.wrap("%pay_max%")
                                        + " daily " + WHITE.wrap("%pay_daily%") + " count " + WHITE.wrap("%pay_count%")
                                        + ", confirm >= "
                                        + WHITE.wrap("%confirm%") + "."));

        // Wallet / bank / history fallback views
        public static final MessageLocale WALLET_HEADER = LangEntry.builder("Economy.Wallet.Header")
                        .chatMessage(GOLD.wrap("Wallet"));
        public static final MessageLocale WALLET_ENTRY = LangEntry.builder("Economy.Wallet.Entry").chatMessage(
                        YELLOW.wrap(" " + "%currency%") + GRAY.wrap(": ") + GREEN.wrap("%balance%"));
        public static final MessageLocale BANK_VIEW_HEADER = LangEntry.builder("Economy.Bank.View.Header")
                        .chatMessage(GOLD.wrap(BANK) + DARK_GRAY.wrap(" (%bank_id%, %bank_type%)"));
        public static final MessageLocale BANK_VIEW_ENTRY = LangEntry.builder("Economy.Bank.View.Entry").chatMessage(
                        YELLOW.wrap(" " + "%currency%") + GRAY.wrap(": ") + GREEN.wrap("%balance%"));
        public static final MessageLocale BANK_LIST_TARGET_HEADER = LangEntry
                        .builder("Economy.Bank.List.TargetHeader")
                        .chatMessage(GOLD.wrap("Banks of " + WHITE.wrap("%player%"))
                                        + DARK_GRAY.wrap(" (%count%)"));
        public static final MessageLocale BANK_LIST_ADMIN_ENTRY = LangEntry.builder("Economy.Bank.List.AdminEntry")
                        .chatMessage(YELLOW.wrap(" " + "%bank_id%") + GRAY.wrap(" - " + WHITE.wrap(BANK))
                                        + DARK_GRAY.wrap(" (%bank_type%, frozen=%frozen%)"));
        public static final MessageLocale BANK_LIST_EMPTY = LangEntry.builder("Economy.Bank.List.Empty")
                        .chatMessage(GRAY.wrap("No banks."));
        public static final MessageLocale HISTORY_EMPTY = LangEntry.builder("Economy.History.Empty")
                        .chatMessage(GRAY.wrap("No transactions found for the selected filters."));
        public static final MessageLocale HISTORY_ENTRY = LangEntry.builder("Economy.History.Entry").chatMessage(
                        DARK_GRAY.wrap("[" + "%time%" + "] ")
                                        + SOFT_YELLOW.wrap("%type%")
                                        + GRAY.wrap(" | ")
                                        + WHITE.wrap("%from%")
                                        + GRAY.wrap(" -> ")
                                        + WHITE.wrap("%to%")
                                        + GRAY.wrap(" | ")
                                        + YELLOW.wrap("%gross%")
                                        + GRAY.wrap(" %currency%")
                                        + DARK_GRAY.wrap(" (net ")
                                        + GREEN.wrap("%net%")
                                        + DARK_GRAY.wrap(", fee ")
                                        + SOFT_RED.wrap("%fee%")
                                        + DARK_GRAY.wrap(", tax ")
                                        + SOFT_RED.wrap("%tax%")
                                        + DARK_GRAY.wrap(")")
                                        + GRAY.wrap(" | ")
                                        + DARK_GRAY.wrap("%note%"));
        public static final MessageLocale BEDROCK_BANK_AMOUNT_USAGE = LangEntry
                        .builder("Economy.Bedrock.BankAmountUsage")
                        .chatMessage(YELLOW.wrap("Entering an amount in chat is not supported here. Use: ")
                                        + WHITE.wrap("/bank %operation% <amount> %currency% %bank%"));
        public static final MessageLocale BEDROCK_EXCHANGE_AMOUNT_USAGE = LangEntry
                        .builder("Economy.Bedrock.ExchangeAmountUsage")
                        .chatMessage(YELLOW.wrap("Use: ") + WHITE.wrap("/eco exchange %from% %to% <amount>"));
        public static final MessageLocale BEDROCK_BANK_SETTING_USAGE = LangEntry
                        .builder("Economy.Bedrock.BankSettingUsage")
                        .chatMessage(YELLOW.wrap("Use: ") + WHITE.wrap(
                                        "/eco bank <player> %bank% %field% <value>"));
        public static final MessageLocale BANK_SETTING_PROMPT = LangEntry.builder("Economy.Bank.Setting.Prompt")
                        .chatMessage(GRAY.wrap("Enter a new value for ") + WHITE.wrap("%field%")
                                        + GRAY.wrap(" of ") + WHITE.wrap("%bank%")
                                        + GRAY.wrap(" (current: " + WHITE.wrap("%current%")
                                                        + GRAY.wrap(", -1 = inherit):")));
        public static final MessageLocale ADMIN_BANK_SETTING_SET = LangEntry
                        .builder("Economy.Admin.BankSettingSet")
                        .chatMessage(GREEN.wrap("Updated %field% of bank %bank% to %value%."));
        public static final MessageLocale ADMIN_BANK_SETTINGS_HEADER = LangEntry
                        .builder("Economy.Admin.BankSettingsHeader")
                        .chatMessage(GOLD.wrap("Bank settings for ") + WHITE.wrap("%bank%") + GOLD.wrap(":"));
        public static final MessageLocale ADMIN_BANK_SETTING_VALUE = LangEntry
                        .builder("Economy.Admin.BankSettingValue")
                        .chatMessage(GRAY.wrap("- %field%: ") + WHITE.wrap("%value%")
                                        + DARK_GRAY.wrap(" (effective %effective%, global %global%)"));
        public static final MessageLocale ADMIN_BANK_SETTING_SIMPLE = LangEntry
                        .builder("Economy.Admin.BankSettingSimple")
                        .chatMessage(GRAY.wrap("- %field%: ") + WHITE.wrap("%value%"));
        public static final MessageLocale ADMIN_BANK_AUDIT_TOGGLED = LangEntry
                        .builder("Economy.Admin.BankAuditToggled")
                        .chatMessage(GREEN.wrap("Audit for bank %bank% is now %state%."));
        public static final MessageLocale ADMIN_BANK_AUDIT_VIEW_HEADER = LangEntry
                        .builder("Economy.Admin.BankAuditViewHeader")
                        .chatMessage(GOLD.wrap("Audit entry #%id% of ") + WHITE.wrap("%bank%") + GOLD.wrap(":"));
        public static final MessageLocale ADMIN_BANK_AUDIT_NOT_FOUND = LangEntry
                        .builder("Economy.Admin.BankAuditNotFound")
                        .chatMessage(SOFT_RED.wrap("No audit entry with id %id%."));
        public static final MessageLocale ADMIN_BANK_UNKNOWN_TYPE = LangEntry
                        .builder("Economy.Admin.BankUnknownType")
                        .chatMessage(SOFT_RED.wrap("Unknown type. Use percent or cap."));
        public static final MessageLocale ADMIN_BANK_INFO = LangEntry.builder("Economy.Admin.BankInfo")
                        .chatMessage(GOLD.wrap("Bank: ") + WHITE.wrap(BANK) + DARK_GRAY.wrap(" (%bank_id%)")
                                        + GRAY.wrap(" type=") + WHITE.wrap("%bank_type%")
                                        + GRAY.wrap(" owner=") + WHITE.wrap("%owner%")
                                        + GRAY.wrap(" frozen=") + WHITE.wrap("%frozen%"));
        public static final MessageLocale ADMIN_BANK_BALTOP_HEADER = LangEntry
                        .builder("Economy.Admin.BankBaltop.Header")
                        .chatMessage(GOLD.wrap("Top Banks ") + GRAY.wrap("(" + WHITE.wrap("%currency%") + ")"));
        public static final MessageLocale ADMIN_BANK_BALTOP_ENTRY = LangEntry
                        .builder("Economy.Admin.BankBaltop.Entry")
                        .chatMessage(YELLOW.wrap("#%rank% ") + WHITE.wrap(BANK) + DARK_GRAY.wrap(" - ")
                                        + GREEN.wrap("%balance%") + GRAY.wrap(" (%bank_type%)"));
        public static final MessageLocale ADMIN_BANK_BALTOP_EMPTY = LangEntry.builder("Economy.Admin.BankBaltop.Empty")
                        .chatMessage(GRAY.wrap("No data!"));
        public static final MessageLocale ADMIN_BANK_BALANCE = LangEntry.builder("Economy.Admin.BankBalance")
                        .chatMessage(GOLD.wrap("Bank: ") + WHITE.wrap(BANK) + GRAY.wrap(" - ") + GREEN.wrap("%balance%"));
        public static final MessageLocale ADMIN_BANK_GIVE = LangEntry.builder("Economy.Admin.BankGive").chatMessage(
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        GRAY.wrap("Gave " + GREEN.wrap(AMT) + " to bank " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale ADMIN_BANK_TAKE = LangEntry.builder("Economy.Admin.BankTake").chatMessage(
                        Sound.BLOCK_NOTE_BLOCK_PLING,
                        GRAY.wrap("Took " + SOFT_RED.wrap(AMT) + " from bank " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale ADMIN_BANK_SET = LangEntry.builder("Economy.Admin.BankSet").chatMessage(
                        Sound.BLOCK_NOTE_BLOCK_PLING,
                        GRAY.wrap("Set bank " + WHITE.wrap(BANK) + " " + WHITE.wrap(CUR) + " balance to " + GREEN.wrap(AMT)
                                        + "."));
        public static final MessageLocale ADMIN_BANK_CREATED = LangEntry.builder("Economy.Admin.BankCreated").chatMessage(
                        GRAY.wrap("Created bank " + GREEN.wrap(BANK) + GRAY.wrap(" (%bank_type%) for ") + WHITE.wrap("%owner%") + "."));
        public static final MessageLocale ADMIN_BANK_RENAMED = LangEntry.builder("Economy.Admin.BankRenamed").chatMessage(
                        GRAY.wrap("Renamed bank to " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale ADMIN_BANK_TYPE_SET = LangEntry.builder("Economy.Admin.BankTypeSet").chatMessage(
                        GRAY.wrap("Set bank " + WHITE.wrap(BANK) + " type to " + WHITE.wrap("%bank_type%") + "."));
        public static final MessageLocale ADMIN_BANK_OWNER_SET = LangEntry.builder("Economy.Admin.BankOwnerSet").chatMessage(
                        GRAY.wrap("Set bank " + WHITE.wrap(BANK) + " owner to " + WHITE.wrap("%target%") + "."));
        public static final MessageLocale ADMIN_BANK_MEMBERS_HEADER = LangEntry.builder("Economy.Admin.BankMembers.Header")
                        .chatMessage(GOLD.wrap("Bank members: ") + WHITE.wrap(BANK));
        public static final MessageLocale ADMIN_BANK_MEMBERS_EMPTY = LangEntry.builder("Economy.Admin.BankMembers.Empty")
                        .chatMessage(GRAY.wrap("No members."));
        public static final MessageLocale ADMIN_BANK_MEMBER_ENTRY = LangEntry.builder("Economy.Admin.BankMembers.Entry")
                        .chatMessage(YELLOW.wrap(" " + "%member%") + GRAY.wrap(" role=") + WHITE.wrap("%role%")
                                        + GRAY.wrap(" perms=") + DARK_GRAY.wrap("%perms%"));
        public static final MessageLocale ADMIN_BANK_MEMBER_ADDED = LangEntry.builder("Economy.Admin.BankMemberAdded")
                        .chatMessage(GRAY.wrap("Added " + WHITE.wrap("%target%") + " to bank " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale ADMIN_BANK_MEMBER_REMOVED = LangEntry.builder("Economy.Admin.BankMemberRemoved")
                        .chatMessage(GRAY.wrap("Removed " + WHITE.wrap("%target%") + " from bank " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale ADMIN_BANK_ROLE_SET = LangEntry.builder("Economy.Admin.BankRoleSet")
                        .chatMessage(GRAY.wrap("Set role of " + WHITE.wrap("%target%") + " in " + WHITE.wrap(BANK)
                                        + " to " + WHITE.wrap("%role%") + "."));
        public static final MessageLocale ADMIN_BANK_PERM_SET = LangEntry.builder("Economy.Admin.BankPermSet")
                        .chatMessage(GRAY.wrap("Set " + WHITE.wrap("%perm%") + " for " + WHITE.wrap("%target%")
                                        + " in " + WHITE.wrap(BANK) + " to " + WHITE.wrap("%state%") + "."));
        public static final MessageLocale ADMIN_BANK_LIMIT_SET = LangEntry.builder("Economy.Admin.BankLimitSet")
                        .chatMessage(GRAY.wrap("Set " + WHITE.wrap("%type%") + " limit for " + WHITE.wrap(BANK)
                                        + " to " + WHITE.wrap("%value%") + "."));
        public static final MessageLocale ADMIN_BANK_MEMBER_LIMIT_SET = LangEntry.builder("Economy.Admin.BankMemberLimitSet")
                        .chatMessage(GRAY.wrap("Set member limit for " + WHITE.wrap(BANK) + " to " + WHITE.wrap("%value%") + "."));
        public static final MessageLocale ADMIN_BANK_APPROVAL_SET = LangEntry.builder("Economy.Admin.BankApprovalSet")
                        .chatMessage(GRAY.wrap("Set approval threshold for " + WHITE.wrap(BANK)
                                        + " to " + WHITE.wrap("%value%") + "."));
        public static final MessageLocale ADMIN_BANK_DAILY_RESET = LangEntry.builder("Economy.Admin.BankDailyReset")
                        .chatMessage(GRAY.wrap("Reset daily totals for bank " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale ADMIN_BANK_REQUESTS_HEADER = LangEntry.builder("Economy.Admin.BankRequests.Header")
                        .chatMessage(GOLD.wrap("Withdrawal requests for " + WHITE.wrap(BANK) + ": ") + WHITE.wrap("%count%"));
        public static final MessageLocale ADMIN_BANK_REQUESTS_ENTRY = LangEntry.builder("Economy.Admin.BankRequests.Entry")
                        .chatMessage(YELLOW.wrap(" %request_id%") + GRAY.wrap(" ") + WHITE.wrap("%account%")
                                        + GRAY.wrap(" ") + GREEN.wrap("%amount%") + GRAY.wrap(" " + WHITE.wrap("%currency%")));
        public static final MessageLocale ADMIN_BANK_REQUESTS_EMPTY = LangEntry.builder("Economy.Admin.BankRequests.Empty")
                        .chatMessage(GRAY.wrap("No pending requests."));
        public static final MessageLocale ADMIN_BANK_AUDIT_HEADER = LangEntry.builder("Economy.Admin.BankAudit.Header")
                        .chatMessage(GOLD.wrap("Audit for " + WHITE.wrap(BANK) + " ") + DARK_GRAY.wrap("(page %page%/%max_page%)"));
        public static final MessageLocale ADMIN_BANK_AUDIT_ENTRY = LangEntry.builder("Economy.Admin.BankAudit.Entry")
                        .chatMessage(DARK_GRAY.wrap("- ") + WHITE.wrap("%entry%"));
        public static final MessageLocale ADMIN_BANK_AUDIT_EMPTY = LangEntry.builder("Economy.Admin.BankAudit.Empty")
                        .chatMessage(GRAY.wrap("No audit entries."));
        public static final MessageLocale ADMIN_BANK_AUDIT_CLEARED = LangEntry.builder("Economy.Admin.BankAuditCleared")
                        .chatMessage(GRAY.wrap("Cleared audit log for bank " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale ADMIN_BANK_LISTALL_HEADER = LangEntry.builder("Economy.Admin.BankListAll.Header")
                        .chatMessage(GOLD.wrap("All banks: ") + WHITE.wrap("%count%") + DARK_GRAY.wrap(" (page %page%/%max_page%)"));
        public static final MessageLocale ADMIN_BANK_LISTALL_ENTRY = LangEntry.builder("Economy.Admin.BankListAll.Entry")
                        .chatMessage(YELLOW.wrap(" %bank_id%") + GRAY.wrap(" - " + WHITE.wrap(BANK))
                                        + DARK_GRAY.wrap(" owner=" + WHITE.wrap("%owner%") + ", type=%bank_type%, frozen=%frozen%"));
        public static final MessageLocale ADMIN_BANK_LISTALL_EMPTY = LangEntry.builder("Economy.Admin.BankListAll.Empty")
                        .chatMessage(GRAY.wrap("No banks found."));
        public static final MessageLocale ADMIN_BANK_NOT_FOUND = LangEntry.builder("Economy.Admin.BankNotFound")
                        .chatMessage(SOFT_RED.wrap("Bank not found: " + WHITE.wrap("%input%") + "."));
        public static final MessageLocale ADMIN_LIST_ENTRY = LangEntry.builder("Economy.Admin.ListEntry")
                        .chatMessage(DARK_GRAY.wrap("- ") + WHITE.wrap("%line%"));
        public static final MessageLocale ADMIN_RELOADED = LangEntry.builder("Economy.Admin.Reloaded")
                        .chatMessage(GREEN.wrap("Economy module reloaded."));
        public static final MessageLocale ADMIN_REPORT_CURRENCY_ENTRY = LangEntry
                        .builder("Economy.Admin.ReportCurrencyEntry")
                        .chatMessage(YELLOW.wrap(" %currency%") + GRAY.wrap(": ") + GREEN.wrap("%amount%"));
        public static final MessageLocale ADMIN_EXPORT_FAILED = LangEntry.builder("Economy.Admin.ExportFailed")
                        .chatMessage(SOFT_RED.wrap("Export failed: %error%"));
        public static final MessageLocale ADMIN_ITEM_GIVE = LangEntry.builder("Economy.Admin.ItemGive").chatMessage(
                        GREEN.wrap("Gave %amount% item currency to %target%."));
        public static final MessageLocale ADMIN_ITEM_TARGET_OFFLINE = LangEntry
                        .builder("Economy.Admin.ItemTargetOffline")
                        .chatMessage(SOFT_RED.wrap("Target player must be online to receive item currency."));
        public static final MessageLocale ADMIN_CURRENCY_TOGGLED = LangEntry
                        .builder("Economy.Admin.CurrencyToggled")
                        .chatMessage(Sound.BLOCK_NOTE_BLOCK_PLING, GREEN.wrap("Currency %currency% is now %state%."));
        public static final MessageLocale ADMIN_CURRENCY_EXISTS = LangEntry.builder("Economy.Admin.CurrencyExists")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("Currency already exists."));
        public static final MessageLocale ADMIN_CURRENCY_CREATED = LangEntry.builder("Economy.Admin.CurrencyCreated")
                        .chatMessage(Sound.ENTITY_EXPERIENCE_ORB_PICKUP, GREEN.wrap("Created currency %currency%."));
        public static final MessageLocale ADMIN_CURRENCY_RATE_SET = LangEntry.builder("Economy.Admin.CurrencyRateSet")
                        .chatMessage(Sound.BLOCK_NOTE_BLOCK_PLING, GREEN.wrap("Set exchange rate of %currency% to %rate%."));
        public static final MessageLocale ADMIN_CURRENCY_PRIMARY_SET = LangEntry
                        .builder("Economy.Admin.CurrencyPrimarySet")
                        .chatMessage(Sound.BLOCK_NOTE_BLOCK_PLING, GREEN.wrap("Primary currency set to %currency%."));
        public static final MessageLocale ADMIN_CURRENCY_PRIMARY_DELETE = LangEntry
                        .builder("Economy.Admin.CurrencyPrimaryDelete")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("Cannot delete primary currency. Set another primary first."));
        public static final MessageLocale ADMIN_CURRENCY_UNKNOWN_FIELD = LangEntry
                        .builder("Economy.Admin.CurrencyUnknownField")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("Unknown field."));
        public static final MessageLocale ADMIN_CURRENCY_INVALID_VALUE = LangEntry
                        .builder("Economy.Admin.CurrencyInvalidValue")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("Invalid value: %error%"));
        public static final MessageLocale ADMIN_CURRENCY_UPDATED = LangEntry.builder("Economy.Admin.CurrencyUpdated")
                        .chatMessage(Sound.BLOCK_NOTE_BLOCK_PLING, GREEN.wrap("Updated currency %currency% field %field%."));
        public static final MessageLocale ADMIN_CURRENCY_VALUE = LangEntry.builder("Economy.Admin.CurrencyValue")
                        .chatMessage(GRAY.wrap("Currency " + WHITE.wrap(CUR) + " field " + WHITE.wrap("%field%")
                                        + ": " + WHITE.wrap("%value%") + "."));
        public static final MessageLocale ADMIN_PLAYER_ONLY = LangEntry.builder("Economy.Admin.PlayerOnly")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("This command can only be used by players."));
        public static final MessageLocale ADMIN_CURRENCY_ITEM_SET = LangEntry
                        .builder("Economy.Admin.CurrencyItemSet")
                        .chatMessage(Sound.BLOCK_NOTE_BLOCK_PLING, GREEN.wrap("Updated item %field% of currency %currency% to %value%."));
        public static final MessageLocale BEDROCK_CURRENCY_ITEM_USAGE = LangEntry
                        .builder("Economy.Bedrock.CurrencyItemUsage")
                        .chatMessage(YELLOW.wrap("Use: ") + WHITE.wrap(
                                        "/eco currency edit %currency% <field> <value>"));
        public static final MessageLocale ADMIN_CURRENCIES = LangEntry.builder("Economy.Admin.Currencies")
                        .chatMessage(GOLD.wrap("Currencies: ") + WHITE.wrap("%list%"));
        public static final MessageLocale ADMIN_BANKS_USAGE = LangEntry.builder("Economy.Admin.BanksUsage")
                        .chatMessage(SOFT_RED.wrap(
                                        "Usage: /eco banks <info|list|listall|balance|give|take|set|create|rename|type|owner|freeze|unfreeze|disband|delete|members|member|role|perm|memberlimit|approval|limits|resetdaily|requests|approve|deny|audit|auditclear|baltop> ..."));

        public static final MessageLocale BANK_ROLES_LIST = LangEntry.builder("Economy.Bank.RolesList")
                        .chatMessage(GOLD.wrap("Bank roles: ") + WHITE.wrap("%roles%"));
        public static final MessageLocale BANK_ROLE_UNKNOWN = LangEntry.builder("Economy.Bank.RoleUnknown")
                        .chatMessage(SOFT_RED.wrap("Unknown bank role."));
        public static final MessageLocale BANK_PERMS_LIST = LangEntry.builder("Economy.Bank.PermsList")
                        .chatMessage(GOLD.wrap("Bank perms: ") + WHITE.wrap("%perms%"));
        public static final MessageLocale BANK_INFO_APPROVAL = LangEntry.builder("Economy.Bank.Info.Approval")
                        .chatMessage(GRAY.wrap("Approval threshold: ") + WHITE.wrap("%value%"));
        public static final MessageLocale BANK_INFO_WITHDRAW_LIMIT = LangEntry
                        .builder("Economy.Bank.Info.WithdrawLimit")
                        .chatMessage(GRAY.wrap("Daily withdraw limit: ") + WHITE.wrap("%value%"));
        public static final MessageLocale BANK_INFO_DEPOSIT_LIMIT = LangEntry
                        .builder("Economy.Bank.Info.DepositLimit")
                        .chatMessage(GRAY.wrap("Daily deposit limit: ") + WHITE.wrap("%value%"));
        public static final MessageLocale BANK_INFO_PENDING = LangEntry.builder("Economy.Bank.Info.Pending")
                        .chatMessage(GRAY.wrap("Pending requests: ") + WHITE.wrap("%count%"));
        public static final MessageLocale ERROR_NO_BANK_SELECTED = LangEntry
                        .builder("Economy.Error.NoBankSelected")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("No bank selected."));
        public static final MessageLocale ERROR_NO_BANK_AVAILABLE = LangEntry
                        .builder("Economy.Error.NoBankAvailable")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("No bank available."));
        public static final MessageLocale BANK_AUDIT_EMPTY = LangEntry.builder("Economy.Bank.Audit.Empty")
                        .chatMessage(GRAY.wrap("No audit entries."));
        public static final MessageLocale BANK_DISBAND_NOT_EMPTY = LangEntry
                        .builder("Economy.Bank.DisbandNotEmpty")
                        .chatMessage(SOFT_RED.wrap("Bank must be empty before disbanding. Withdraw all funds first."));
        public static final MessageLocale BANK_ALREADY_MEMBER = LangEntry.builder("Economy.Bank.AlreadyMember")
                        .chatMessage(SOFT_RED.wrap("That player is already a member of this bank."));
        public static final MessageLocale BANK_MEMBER_LIMIT = LangEntry.builder("Economy.Bank.MemberLimit")
                        .chatMessage(SOFT_RED.wrap("This bank has reached its member limit."));
        public static final MessageLocale BANK_NO_PENDING_INVITE = LangEntry
                        .builder("Economy.Bank.NoPendingInvite")
                        .chatMessage(SOFT_RED.wrap("No pending invite for that bank."));
        public static final MessageLocale BANK_NO_PENDING_INVITES = LangEntry
                        .builder("Economy.Bank.NoPendingInvites")
                        .chatMessage(GRAY.wrap("No pending invites."));
        public static final MessageLocale BANK_DEPOSITED = LangEntry.builder("Economy.Bank.Deposited")
                        .chatMessage(Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                                        GREEN.wrap("Deposited %net% to bank %bank% (fee %fee%)."));
        public static final MessageLocale BANK_WITHDREW = LangEntry.builder("Economy.Bank.Withdrew")
                        .chatMessage(Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                                        GREEN.wrap("Withdrew %net% from bank %bank% (fee %fee%)."));
        public static final MessageLocale ERROR_NO_FUNDS_DEPOSIT = LangEntry
                        .builder("Economy.Error.NoFundsDeposit")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("You have no funds to deposit."));
        public static final MessageLocale ERROR_BANK_NO_FUNDS = LangEntry
                        .builder("Economy.Error.BankNoFunds")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("The bank has no funds to withdraw."));
        public static final MessageLocale BANK_MEMBER_ADDED = LangEntry.builder("Economy.Bank.MemberAdded")
                        .chatMessage(GREEN.wrap("Added ") + WHITE.wrap(TGT) + GREEN.wrap(" to bank ")
                                        + WHITE.wrap(BANK) + GREEN.wrap("."));
        public static final MessageLocale BANK_TARGET_NOT_MEMBER = LangEntry
                        .builder("Economy.Bank.TargetNotMember")
                        .chatMessage(SOFT_RED.wrap("That player is not a bank member."));
        public static final MessageLocale BANK_CANT_REMOVE_OWNER = LangEntry
                        .builder("Economy.Bank.CantRemoveOwner")
                        .chatMessage(SOFT_RED.wrap("You cannot remove the bank owner."));
        public static final MessageLocale BANK_MEMBER_REMOVED = LangEntry.builder("Economy.Bank.MemberRemoved")
                        .chatMessage(GREEN.wrap("Removed ") + WHITE.wrap(TGT) + GREEN.wrap(" from bank ")
                                        + WHITE.wrap(BANK) + GREEN.wrap("."));
        public static final MessageLocale BANK_MEMBERS_HEADER = LangEntry.builder("Economy.Bank.Members.Header")
                        .chatMessage(GOLD.wrap(BANK) + GRAY.wrap(" members:"));
        public static final MessageLocale BANK_MEMBERS_EMPTY = LangEntry.builder("Economy.Bank.Members.Empty")
                        .chatMessage(GRAY.wrap("No members."));
        public static final MessageLocale BANK_MEMBER_ENTRY = LangEntry.builder("Economy.Bank.Members.Entry")
                        .chatMessage(YELLOW.wrap(" %member% ") + DARK_GRAY.wrap("- ")
                                        + WHITE.wrap("%role% ") + GRAY.wrap("[%perms%]"));
        public static final MessageLocale BANK_NO_MEMBERS_REMOVE = LangEntry
                        .builder("Economy.Bank.NoMembersRemove")
                        .chatMessage(GRAY.wrap("No members to remove."));
        public static final MessageLocale BANK_MEMBERS_REMOVED_ALL = LangEntry
                        .builder("Economy.Bank.MembersRemovedAll")
                        .chatMessage(GREEN.wrap("Removed ") + WHITE.wrap("%count%") + GREEN.wrap(" member(s) from ")
                                        + WHITE.wrap(BANK) + GREEN.wrap("."));
        public static final MessageLocale BANK_OWNER_ROLE_LOCKED = LangEntry
                        .builder("Economy.Bank.OwnerRoleLocked")
                        .chatMessage(SOFT_RED.wrap("Bank owner role cannot be changed."));
        public static final MessageLocale BANK_ROLE_SET = LangEntry.builder("Economy.Bank.RoleSet")
                        .chatMessage(GREEN.wrap("Set ") + WHITE.wrap(TGT) + GREEN.wrap(" role to ")
                                        + WHITE.wrap("%role%") + GREEN.wrap(" in ") + WHITE.wrap(BANK)
                                        + GREEN.wrap("."));
        public static final MessageLocale BANK_LIMIT_WITHDRAW_SET = LangEntry
                        .builder("Economy.Bank.Limit.WithdrawSet")
                        .chatMessage(GREEN.wrap("Set bank daily withdraw limit to ") + WHITE.wrap("%value%")
                                        + GREEN.wrap("."));
        public static final MessageLocale BANK_LIMIT_DEPOSIT_SET = LangEntry
                        .builder("Economy.Bank.Limit.DepositSet")
                        .chatMessage(GREEN.wrap("Set bank daily deposit limit to ") + WHITE.wrap("%value%")
                                        + GREEN.wrap("."));
        public static final MessageLocale BANK_LIMIT_TYPE_USAGE = LangEntry
                        .builder("Economy.Bank.Limit.Usage")
                        .chatMessage(SOFT_RED.wrap("Use withdraw or deposit."));
        public static final MessageLocale BANK_LIMIT_WITHDRAW_INFO = LangEntry
                        .builder("Economy.Bank.Limit.WithdrawInfo")
                        .chatMessage(GOLD.wrap("Bank daily withdraw limit: ") + WHITE.wrap("%value%"));
        public static final MessageLocale BANK_LIMIT_DEPOSIT_INFO = LangEntry
                        .builder("Economy.Bank.Limit.DepositInfo")
                        .chatMessage(GOLD.wrap("Bank daily deposit limit: ") + WHITE.wrap("%value%"));
        public static final MessageLocale BANK_PERM_UNKNOWN = LangEntry.builder("Economy.Bank.Perm.Unknown")
                        .chatMessage(SOFT_RED.wrap("Unknown bank perm. Use: ") + WHITE.wrap("%perms%"));
        public static final MessageLocale BANK_PERM_INVALID_STATE = LangEntry
                        .builder("Economy.Bank.Perm.InvalidState")
                        .chatMessage(SOFT_RED.wrap("Use true, false, or toggle."));
        public static final MessageLocale BANK_REQUESTS_HEADER = LangEntry.builder("Economy.Bank.Requests.Header")
                        .chatMessage(GOLD.wrap("Pending withdrawal requests for ") + WHITE.wrap(BANK)
                                        + GOLD.wrap(": ") + WHITE.wrap("%count%"));
        public static final MessageLocale BANK_REQUESTS_ENTRY = LangEntry.builder("Economy.Bank.Requests.Entry")
                        .chatMessage(YELLOW.wrap(" %request_id% ") + GRAY.wrap("%account% ")
                                        + WHITE.wrap("%amount% ") + GRAY.wrap("%currency%"));
        public static final MessageLocale BANK_REQUESTS_EMPTY = LangEntry.builder("Economy.Bank.Requests.Empty")
                        .chatMessage(GRAY.wrap("No pending requests."));
        public static final MessageLocale BALTOP_HEADER = LangEntry.builder("Economy.Baltop.Header")
                        .chatMessage(GOLD.wrap("Top %currency%") + GRAY.wrap(" (baltop)"));
        public static final MessageLocale BALTOP_ENTRY = LangEntry.builder("Economy.Baltop.Entry")
                        .chatMessage(YELLOW.wrap("#%rank% ") + WHITE.wrap("%player%") + DARK_GRAY.wrap(" - ")
                                        + GREEN.wrap("%balance%"));
        public static final MessageLocale BALTOP_EMPTY = LangEntry.builder("Economy.Baltop.Empty")
                        .chatMessage(GRAY.wrap("No data available yet."));
        public static final MessageLocale ERROR_INVALID_AMOUNT_SIMPLE = LangEntry
                        .builder("Economy.Error.InvalidAmountSimple")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("Invalid amount."));
        public static final MessageLocale BANK_NO_OTHER_BANKS = LangEntry.builder("Economy.Bank.NoOtherBanks")
                        .chatMessage(GRAY.wrap("You have no other banks."));
        public static final MessageLocale ERROR_NO_FUNDS_WITHDRAW = LangEntry
                        .builder("Economy.Error.NoFundsWithdraw")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("No funds to withdraw."));
        public static final MessageLocale BANK_MEMBER_SIMPLE_ENTRY = LangEntry
                        .builder("Economy.Bank.Members.SimpleEntry")
                        .chatMessage(YELLOW.wrap(" %member% ") + DARK_GRAY.wrap("- ") + WHITE.wrap("%role%"));
        public static final MessageLocale BANK_SETTINGS_USAGE = LangEntry.builder("Economy.Bank.Settings.Usage")
                        .chatMessage(GOLD.wrap("Bank settings: ")
                                        + WHITE.wrap("/bank limits withdraw|deposit [value] [bank], /bank approval [value] [bank], /bank type <type> [bank], /bank memberlimit <member> <value> [bank]")
                                        + GRAY.wrap(" Per-bank economy values: ") + WHITE.wrap(
                                                        "/eco bank <player> <bank> upkeep|interest [percent|cap] [value], /eco bank <player> <bank> audit <on|off|toggle|info|cap|view> [value]"));
        public static final MessageLocale ERROR_BANK_OPERATION_FAILED = LangEntry
                        .builder("Economy.Error.BankOperationFailed")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("Bank operation failed."));
        public static final MessageLocale BANK_OPERATION_OK = LangEntry.builder("Economy.Bank.OperationOK")
                        .chatMessage(GREEN.wrap("%operation% OK") + GRAY.wrap(": net ") + GREEN.wrap("%net%")
                                        + GRAY.wrap(" (fee ") + SOFT_RED.wrap("%fee%") + GRAY.wrap(")."));
        public static final MessageLocale ERROR_SELECT_BOTH_CURRENCIES = LangEntry
                        .builder("Economy.Error.SelectBothCurrencies")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO,
                                        SOFT_RED.wrap("Select both FROM and TO currencies."));
        public static final MessageLocale ERROR_SELECT_DIFFERENT_CURRENCIES = LangEntry
                        .builder("Economy.Error.SelectDifferentCurrencies")
                        .chatMessage(Sound.ENTITY_VILLAGER_NO, SOFT_RED.wrap("Select different currencies."));
        public static final MessageLocale WALLET_ITEMWITHDRAW_HINT = LangEntry
                        .builder("Economy.Wallet.ItemWithdrawHint")
                        .chatMessage(YELLOW.wrap("Use: ") + WHITE.wrap("/itemwithdraw <amount> %currency%"));
        public static final MessageLocale WALLET_EXCHANGE_HINT = LangEntry.builder("Economy.Wallet.ExchangeHint")
                        .chatMessage(YELLOW.wrap("Use: ")
                                        + WHITE.wrap("/exchange %from% <toCurrency> <amount>"));
        public static final MessageLocale WALLET_PAY_HINT = LangEntry.builder("Economy.Wallet.PayHint")
                        .chatMessage(YELLOW.wrap("Use: ")
                                        + WHITE.wrap("/pay <player> <amount> %currency%"));
        public static final MessageLocale CONFIRM_SUMMARY = LangEntry.builder("Economy.Confirm.Summary")
                        .chatMessage(YELLOW.wrap("Confirm: ") + WHITE.wrap("%operation%")
                                        + GRAY.wrap(" gross ") + YELLOW.wrap("%gross%")
                                        + GRAY.wrap(" fee ") + SOFT_RED.wrap("%fee%")
                                        + GRAY.wrap(" tax ") + SOFT_RED.wrap("%tax%")
                                        + GRAY.wrap(" net ") + GREEN.wrap("%net%")
                                        + DARK_GRAY.wrap(" (/confirm)"));
}