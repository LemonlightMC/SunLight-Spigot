package su.nightexpress.sunlight.moduleImpl.ptp;

import su.nightexpress.sunlight.user.property.UserProperty;

public class PTPProperties {

    public static final UserProperty<Boolean> TELEPORT_REQUESTS = UserProperty.create("teleport_requests",
            Boolean.class, true, true);

    public static final UserProperty<Boolean> TELEPORT_INVITES = UserProperty.create("teleport_invites",
            Boolean.class, true, true);

    public static final UserProperty<Boolean> AUTO_ACCEPT = UserProperty.create("teleport_auto_accept",
            Boolean.class, false, true);

    public static final UserProperty<String> AUTO_ACCEPT_MODE = UserProperty.create("teleport_auto_accept_mode",
            String.class, "nobody", true);
}
