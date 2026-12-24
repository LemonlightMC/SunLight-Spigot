package su.nightexpress.sunlight.moduleImpl.economy.config;

public final class EconomyPerms {

    public static final String MODULE = "sunlight.economy";
    public static final String COMMAND = MODULE + ".command";
    public static final String BYPASS = MODULE + ".bypass";

    public static final String COMMAND_BALANCE = COMMAND + ".balance";
    public static final String COMMAND_BALANCE_OTHERS = COMMAND + ".balance.others";
    public static final String COMMAND_WALLET = COMMAND + ".wallet";
    public static final String COMMAND_PAY = COMMAND + ".pay";
    public static final String COMMAND_PAY_TOGGLE = COMMAND + ".pay.toggle";
    public static final String COMMAND_EXCHANGE = COMMAND + ".exchange";
    public static final String COMMAND_EXCHANGE_OTHER = COMMAND + ".exchange.others";
    public static final String COMMAND_BALTOP = COMMAND + ".baltop";
    public static final String COMMAND_BALTOP_TOGGLE = COMMAND + ".baltop.toggle";
    public static final String COMMAND_HISTORY = COMMAND + ".history";
    public static final String COMMAND_HISTORY_OTHERS = COMMAND + ".history.others";
    public static final String COMMAND_PAYREQUEST = COMMAND + ".payrequest";
    public static final String COMMAND_PAYREQUEST_OTHERS = COMMAND + ".payrequest.other";
    public static final String COMMAND_FEES = COMMAND + ".fees";
    public static final String COMMAND_LIMITS = COMMAND + ".limits";
    public static final String COMMAND_ITEM_WITHDRAW = COMMAND + ".item.withdraw";
    public static final String COMMAND_ITEM_WITHDRAW_OTHERS = COMMAND + ".item.withdraw.others";
    public static final String COMMAND_ITEM_REDEEM = COMMAND + ".item.redeem";
    public static final String COMMAND_ITEM_REDEEM_OTHERS = COMMAND + ".item.redeem.others";

    // Bank commands
    public static final String COMMAND_BANK = COMMAND + ".bank";
    public static final String COMMAND_BANK_ADMIN = COMMAND + ".bank.admin";
    public static final String COMMAND_BANK_INFO = COMMAND + ".bank.info";
    public static final String COMMAND_BANK_BALANCE = COMMAND + ".bank.balance";
    public static final String COMMAND_BANK_LIST = COMMAND + ".bank.list";
    public static final String COMMAND_BANK_SELECT = COMMAND + ".bank.select";
    public static final String COMMAND_BANK_CREATE = COMMAND + ".bank.create";
    public static final String COMMAND_BANK_RENAME = COMMAND + ".bank.rename";
    public static final String COMMAND_BANK_TYPE = COMMAND + ".bank.type";
    public static final String COMMAND_BANK_APPROVAL = COMMAND + ".bank.approval";
    public static final String COMMAND_BANK_MEMBERLIMIT = COMMAND + ".bank.memberlimit";
    public static final String COMMAND_BANK_AUDIT = COMMAND + ".bank.audit";
    public static final String COMMAND_BANK_LEAVE = COMMAND + ".bank.leave";
    public static final String COMMAND_BANK_DISBAND = COMMAND + ".bank.disband";
    public static final String COMMAND_BANK_INVITE = COMMAND + ".bank.invite";
    public static final String COMMAND_BANK_DEPOSIT_ALL = COMMAND + ".bank.depositall";
    public static final String COMMAND_BANK_WITHDRAW_ALL = COMMAND + ".bank.withdrawall";
    public static final String COMMAND_BANK_SETTINGS = COMMAND + ".bank.settings";
    public static final String COMMAND_BANK_MENU = COMMAND + ".bank.menu";
    public static final String COMMAND_BANK_MEMBERS = COMMAND + ".bank.members";
    public static final String COMMAND_BANK_ROLE = COMMAND + ".bank.role";
    public static final String COMMAND_BANK_LIMITS = COMMAND + ".bank.limits";
    public static final String COMMAND_BANK_PERM = COMMAND + ".bank.perm";

    public static final String COMMAND_ECO_ADMIN = COMMAND + ".admin";
    public static final String COMMAND_ECO_CURRENCY = COMMAND_ECO_ADMIN + ".currency";
    public static final String COMMAND_ECO_GIVE = COMMAND_ECO_ADMIN + ".give";
    public static final String COMMAND_ECO_TAKE = COMMAND_ECO_ADMIN + ".take";
    public static final String COMMAND_ECO_SET = COMMAND_ECO_ADMIN + ".set";
    public static final String COMMAND_ECO_RESET = COMMAND_ECO_ADMIN + ".reset";

    public static final String COMMAND_ECO_REPORT = COMMAND_ECO_ADMIN + ".report";
    public static final String COMMAND_ECO_EXPORT = COMMAND_ECO_ADMIN + ".export";
    public static final String COMMAND_ECO_INTEGRITY = COMMAND_ECO_ADMIN + ".integrity";
    public static final String COMMAND_ECO_ACCOUNT = COMMAND_ECO_ADMIN + ".account";
    public static final String COMMAND_ECO_BANK = COMMAND_ECO_ADMIN + ".eco.bank";
    public static final String COMMAND_ECO_BALTOP_BANKS = COMMAND_ECO_ADMIN + ".baltop.banks";
    public static final String COMMAND_ECO_ITEM = COMMAND_ECO_ADMIN + ".item";
    public static final String COMMAND_ECO_SALARY = COMMAND_ECO_ADMIN + ".salary";

    public static final String BYPASS_TAX = BYPASS + ".tax";
    public static final String BYPASS_FEE = BYPASS + ".fee";
    public static final String BYPASS_CONFIRM = BYPASS + ".confirm";
    public static final String BYPASS_LIMITS = BYPASS + ".limits";
    public static final String BYPASS_COOLDOWN = BYPASS + ".cooldown";
    public static final String BYPASS_PAY_TOGGLE = BYPASS + ".paytoggle";
    public static final String BYPASS_BALTOP_HIDE = BYPASS + ".baltop.hide";
    public static final String BYPASS_SALARY = BYPASS + ".salary";

    private EconomyPerms() {
    }
}
