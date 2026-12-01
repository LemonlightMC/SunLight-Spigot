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
    public static final String COMMAND_BALTOP = COMMAND + ".baltop";
    public static final String COMMAND_BALTOP_TOGGLE = COMMAND + ".baltop.toggle";
    public static final String COMMAND_HISTORY = COMMAND + ".history";
    public static final String COMMAND_HISTORY_OTHERS = COMMAND + ".history.others";

    public static final String COMMAND_BANK = COMMAND + ".bank";
    public static final String COMMAND_BANK_ADMIN = COMMAND + ".bank.admin";

    public static final String COMMAND_ECO_ADMIN = COMMAND + ".admin";
    public static final String COMMAND_ECO_CURRENCY = COMMAND + ".currency";
    public static final String COMMAND_ECO_GIVE = COMMAND + ".give";
    public static final String COMMAND_ECO_TAKE = COMMAND + ".take";
    public static final String COMMAND_ECO_SET = COMMAND + ".set";
    public static final String COMMAND_ECO_RESET = COMMAND + ".reset";
    public static final String COMMAND_ECO_ITEM = COMMAND + ".item";
    public static final String COMMAND_ECO_ITEM_WITHDRAW = COMMAND + ".item.withdraw";
    public static final String COMMAND_ECO_REPORT = COMMAND + ".report";
    public static final String COMMAND_ECO_EXPORT = COMMAND + ".export";
    public static final String COMMAND_ECO_INTEGRITY = COMMAND + ".integrity";
    public static final String COMMAND_ECO_ACCOUNT = COMMAND + ".account";

    public static final String BYPASS_TAX = BYPASS + ".tax";
    public static final String BYPASS_FEE = BYPASS + ".fee";
    public static final String BYPASS_CONFIRM = BYPASS + ".confirm";
    public static final String BYPASS_LIMITS = BYPASS + ".limits";
    public static final String BYPASS_COOLDOWN = BYPASS + ".cooldown";
    public static final String BYPASS_PAY_TOGGLE = BYPASS + ".paytoggle";
    public static final String BYPASS_BALTOP_HIDE = BYPASS + ".baltop.hide";

    private EconomyPerms() {
    }
}
