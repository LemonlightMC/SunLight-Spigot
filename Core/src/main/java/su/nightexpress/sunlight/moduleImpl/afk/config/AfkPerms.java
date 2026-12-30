package su.nightexpress.sunlight.moduleImpl.afk.config;

public final class AfkPerms {

    public static final String MODULE  = "sunlight.afk";
    public static final String COMMAND = MODULE + ".command";
    public static final String BYPASS  = MODULE + ".bypass";

    public static final String COMMAND_AFK        = COMMAND + ".afk";
    public static final String COMMAND_AFK_OTHERS = COMMAND_AFK + ".others";
    public static final String COMMAND_AFK_LIST   = COMMAND_AFK + ".list";
    public static final String COMMAND_AFK_STATUS = COMMAND_AFK + ".status";
    public static final String COMMAND_AFK_INFO   = COMMAND_AFK + ".info";
    public static final String COMMAND_AFK_KICK   = COMMAND_AFK + ".kick";
    public static final String COMMAND_AFK_GUI    = COMMAND_AFK + ".gui";

    private AfkPerms() {
    }
}
