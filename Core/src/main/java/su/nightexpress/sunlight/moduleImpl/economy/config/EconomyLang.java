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
        public static final MessageLocale ERROR_COOLDOWN = LangEntry.builder("Economy.Error.Cooldown").chatMessage(
                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("Please wait before performing this operation again."));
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
                                        GRAY.wrap("Confirm: " + WHITE.wrap(OP) + " " + ORANGE.wrap(GROSS) + " " + CUR
                                                        + " (fee " + YELLOW.wrap(FEE) + ", tax " + YELLOW.wrap(TAX)
                                                        + ", net " + GREEN.wrap(NET) + "). Use /eco confirm."));
        public static final MessageLocale ERROR_OPERATION_FAILED = LangEntry.builder("Economy.Error.OperationFailed")
                        .chatMessage(
                                        Sound.ENTITY_VILLAGER_NO, GRAY.wrap("The operation could not be completed."));

        public static final MessageLocale BALANCE_SELF = LangEntry.builder("Economy.Balance.Self").chatMessage(
                        GRAY.wrap("Balance: " + GREEN.wrap(BAL) + " " + WHITE.wrap(CUR) + "."));
        public static final MessageLocale BALANCE_OTHER = LangEntry.builder("Economy.Balance.Other").chatMessage(
                        GRAY.wrap(WHITE.wrap(PLR) + "'s balance: " + GREEN.wrap(BAL) + " " + WHITE.wrap(CUR) + "."));

        public static final MessageLocale PAY_SENT = LangEntry.builder("Economy.Pay.Sent").chatMessage(
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        GRAY.wrap("You sent " + GREEN.wrap(NET) + " " + WHITE.wrap(CUR) + " to " + WHITE.wrap(TGT) + " "
                                        + DARK_GRAY.wrap("(paid " + GROSS + ", fee " + FEE + ", tax " + TAX + ")")
                                        + "."));
        public static final MessageLocale PAY_RECEIVED = LangEntry.builder("Economy.Pay.Received").chatMessage(
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        GRAY.wrap("You received " + GREEN.wrap(NET) + " " + WHITE.wrap(CUR) + " from " + WHITE.wrap(PLR)
                                        + "."));

        public static final MessageLocale EXCHANGE_DONE = LangEntry.builder("Economy.Exchange.Done").chatMessage(
                        Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                        GRAY.wrap("Exchanged " + ORANGE.wrap(GROSS) + " " + WHITE.wrap(CUR) + " -> " + GREEN.wrap(NET)
                                        + " " + WHITE.wrap(TGT)
                                        + DARK_GRAY.wrap(" (rate " + "%rate%" + ", spread " + "%spread%" + ", fee "
                                                        + FEE + ", debit " + "%debit%" + ")")
                                        + "."));

        public static final MessageLocale EXCHANGE_PREVIEW = LangEntry.builder("Economy.Exchange.Preview").chatMessage(
                        GRAY.wrap("Preview: " + ORANGE.wrap(GROSS) + " " + WHITE.wrap(CUR) + " -> " + GREEN.wrap(NET)
                                        + " " + WHITE.wrap(TGT)
                                        + DARK_GRAY.wrap(" (rate " + "%rate%" + ", spread " + "%spread%" + ", fee "
                                                        + FEE + ", debit " + "%debit%" + ")")
                                        + "."));

        public static final MessageLocale EXCHANGE_CONFIRM = LangEntry.builder("Economy.Exchange.Confirm").chatMessage(
                        GRAY.wrap("Confirm: " + ORANGE.wrap(GROSS) + " " + WHITE.wrap(CUR) + " -> " + GREEN.wrap(NET)
                                        + " " + WHITE.wrap(TGT)
                                        + DARK_GRAY.wrap(" (rate " + "%rate%" + ", spread " + "%spread%" + ", fee "
                                                        + FEE + ", debit " + "%debit%" + ")")
                                        + ". Use /eco confirm."));

        // item withdraw/redeem messages
        public static final MessageLocale ITEM_REDEEM = LangEntry.builder("Economy.Item.Redeem")
                        .chatMessage("Redeemed" + WHITE.wrap("%item_count%") + "x " + WHITE.wrap("%item_name%")
                                        + " for " + GREEN.wrap(NET) + " " + WHITE.wrap(CUR) + ".");

        public static final MessageLocale ITEM_WITHDRAW = LangEntry.builder("Economy.Item.Withdraw").chatMessage(
                        GRAY.wrap("Withdrew " + GREEN.wrap(NET) + " " + WHITE.wrap(CUR) + " for "
                                        + WHITE.wrap("%item_count%") + "x " + WHITE.wrap("%item_name%") + "."));

        public static final MessageLocale ADMIN_GIVE = LangEntry.builder("Economy.Admin.Give").chatMessage(
                        GRAY.wrap("Gave " + GREEN.wrap(AMT) + " " + WHITE.wrap(CUR) + " to " + WHITE.wrap(TGT) + "."));
        public static final MessageLocale ADMIN_TAKE = LangEntry.builder("Economy.Admin.Take").chatMessage(
                        GRAY.wrap("Took " + SOFT_RED.wrap(AMT) + " " + WHITE.wrap(CUR) + " from " + WHITE.wrap(TGT)
                                        + "."));
        public static final MessageLocale ADMIN_SET = LangEntry.builder("Economy.Admin.Set").chatMessage(
                        GRAY.wrap("Set " + WHITE.wrap(TGT) + "'s " + WHITE.wrap(CUR) + " balance to " + GREEN.wrap(AMT)
                                        + "."));

        public static final MessageLocale DAILY_REWARD = LangEntry.builder("Economy.DailyReward").chatMessage(
                        GRAY.wrap("You claimed your daily reward of " + GREEN.wrap("%amount%") + " "
                                        + WHITE.wrap("%currency%") + "."));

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
                                        + DARK_GRAY.wrap("(page " + PAGE + "/" + MAX + ")") + ":"));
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
                        GRAY.wrap("Bank " + WHITE.wrap(BANK) + " balance: " + GREEN.wrap(BAL) + " " + WHITE.wrap(CUR)
                                        + "."));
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
                                                        + ORANGE.wrap(GROSS) + " " + WHITE.wrap(CUR)
                                                        + " is pending approval in " + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_APPROVAL_APPROVED = LangEntry.builder("Economy.Bank.ApprovalApproved")
                        .chatMessage(GRAY.wrap("Approved withdrawal request " + WHITE.wrap("%request_id%") + " in "
                                        + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_APPROVAL_DENIED = LangEntry.builder("Economy.Bank.ApprovalDenied")
                        .chatMessage(GRAY.wrap("Denied withdrawal request " + WHITE.wrap("%request_id%") + " in "
                                        + WHITE.wrap(BANK) + "."));
        public static final MessageLocale BANK_DEPOSIT_ALL = LangEntry.builder("Economy.Bank.DepositAll").chatMessage(
                        GRAY.wrap("Deposited " + GREEN.wrap(NET) + " " + WHITE.wrap(CUR) + " to " + WHITE.wrap(BANK)
                                        + "."));
        public static final MessageLocale BANK_WITHDRAW_ALL = LangEntry.builder("Economy.Bank.WithdrawAll").chatMessage(
                        GRAY.wrap("Withdrew " + GREEN.wrap(NET) + " " + WHITE.wrap(CUR) + " from " + WHITE.wrap(BANK)
                                        + "."));
        public static final MessageLocale BANK_PERMISSION_SET = LangEntry.builder("Economy.Bank.PermissionSet")
                        .chatMessage(GRAY.wrap("Set " + WHITE.wrap("%perm%") + " for " + WHITE.wrap(TGT) + " in "
                                        + WHITE.wrap(BANK) + " to " + WHITE.wrap("%state%") + "."));
        public static final MessageLocale BANK_OWNER_SET = LangEntry.builder("Economy.Bank.OwnerSet").chatMessage(
                        GRAY.wrap("Transferred bank " + WHITE.wrap(BANK) + " ownership to " + WHITE.wrap(TGT) + "."));
        public static final MessageLocale BANK_OWNER_CANT_LEAVE = LangEntry.builder("Economy.Bank.OwnerCantLeave")
                        .chatMessage(RED.wrap("Owner cannot leave! Transfer ownership or disband!"));
        public static final MessageLocale BANK_ALREADY_OWNER = LangEntry.builder("Economy.Bank.NotAMember")
                        .chatMessage(RED.wrap("That player is already the owner!"));
        public static final MessageLocale BANK_NOT_A_MEMBER = LangEntry.builder("Economy.Bank.NotAMember")
                        .chatMessage(RED.wrap("You are not a member of this bank!"));

        public static final MessageLocale ECO_RESET = LangEntry.builder("Economy.Admin.Reset").chatMessage(
                        GRAY.wrap("Reset " + WHITE.wrap(TGT) + "'s " + WHITE.wrap(CUR) + " balance."));

        public static final MessageLocale ECO_RESET_ALL = LangEntry.builder("Economy.Admin.ResetAll").chatMessage(
                        GRAY.wrap("Reset all " + WHITE.wrap(TGT) + " balances."));
        public static final MessageLocale ECO_CURRENCY_DELETED = LangEntry.builder("Economy.Admin.CurrencyDeleted")
                        .chatMessage(GRAY.wrap("Deleted currency " + WHITE.wrap(CUR) + "."));
        public static final MessageLocale ECO_CURRENCY_INFO = LangEntry.builder("Economy.Admin.CurrencyInfo")
                        .chatMessage(GRAY.wrap("Currency " + WHITE.wrap(CUR) + " (" + "%currency_id%" + "), enabled "
                                        + WHITE.wrap("%enabled%") + ", primary "
                                        + WHITE.wrap("%primary%") + ", rate " + WHITE.wrap("%rate%")
                                        + ", symbol " + WHITE.wrap("%symbol%")));
        public static final MessageLocale ECO_BANK_FROZEN = LangEntry.builder("Economy.Admin.BankFrozen").chatMessage(
                        GRAY.wrap("Bank " + WHITE.wrap(BANK) + " frozen: " + WHITE.wrap("%state%") + "."));
        public static final MessageLocale PAYREQUEST_SENT = LangEntry.builder("Economy.PayRequest.Sent").chatMessage(
                        GRAY.wrap("Sent pay request to " + WHITE.wrap(TGT) + " for " + GREEN.wrap(AMT) + " "
                                        + WHITE.wrap(CUR) + " " + DARK_GRAY.wrap("(id " + "%request_id%" + ")") + "."));
        public static final MessageLocale PAYREQUEST_RECEIVED = LangEntry.builder("Economy.PayRequest.Received")
                        .chatMessage(Sound.BLOCK_NOTE_BLOCK_BELL,
                                        GRAY.wrap(WHITE.wrap(PLR) + " requested " + GREEN.wrap(AMT) + " "
                                                        + WHITE.wrap(CUR) + ". Use "
                                                        + WHITE.wrap("/payrequest accept " + "%request_id%") + " or "
                                                        + WHITE.wrap("/payrequest deny " + "%request_id%") + "."));
        public static final MessageLocale PAYREQUEST_NONE = LangEntry.builder("Economy.PayRequest.None").chatMessage(
                        GRAY.wrap("You have no pending pay requests."));
        public static final MessageLocale PAYREQUEST_LIST_HEADER = LangEntry.builder("Economy.PayRequest.List.Header")
                        .chatMessage(GRAY.wrap("Pay requests " + DARK_GRAY.wrap("(" + "%count%" + ")") + ":"));
        public static final MessageLocale PAYREQUEST_LIST_ENTRY = LangEntry.builder("Economy.PayRequest.List.Entry")
                        .chatMessage(GRAY.wrap("- " + WHITE.wrap("%request_id%") + ": " + WHITE.wrap(PLR) + " -> "
                                        + GREEN.wrap(AMT) + " " + WHITE.wrap(CUR)
                                        + DARK_GRAY.wrap(" (expires " + "%expires%" + ")")));
        public static final MessageLocale PAYREQUEST_ACCEPTED = LangEntry.builder("Economy.PayRequest.Accepted")
                        .chatMessage(GRAY.wrap("Accepted pay request " + WHITE.wrap("%request_id%") + "."));
        public static final MessageLocale PAYREQUEST_DENIED = LangEntry.builder("Economy.PayRequest.Denied")
                        .chatMessage(GRAY.wrap("Denied pay request " + WHITE.wrap("%request_id%") + "."));
        public static final MessageLocale HISTORY_USAGE = LangEntry.builder("Economy.History.Usage").chatMessage(
                        GRAY.wrap("Usage: " + WHITE.wrap(
                                        "/history [page] [player] [--currency <id>] [--bank <id>] [--payer <name>] [--receiver <name>]")
                                        + "."));
        public static final MessageLocale FEES_INFO = LangEntry.builder("Economy.Info.Fees").chatMessage(
                        GRAY.wrap("Fees: pay " + WHITE.wrap("%pay_fee%") + "% + " + WHITE.wrap("%pay_fixed%") + " tax "
                                        + WHITE.wrap("%pay_tax%") + "%, exchange " + WHITE.wrap("%exchange_fee%")
                                        + "%, bank deposit " + WHITE.wrap("%deposit_fee%") + "%, bank withdraw "
                                        + WHITE.wrap("%withdraw_fee%") + "%."));
        public static final MessageLocale LIMITS_INFO = LangEntry.builder("Economy.Info.Limits").chatMessage(
                        GRAY.wrap("Limits: pay min " + WHITE.wrap("%pay_min%") + " max " + WHITE.wrap("%pay_max%")
                                        + " daily " + WHITE.wrap("%pay_daily%") + " count " + WHITE.wrap("%pay_count%")
                                        + " cooldown " + WHITE.wrap("%pay_cooldown%") + "s, confirm >= "
                                        + WHITE.wrap("%confirm%") + "."));
}