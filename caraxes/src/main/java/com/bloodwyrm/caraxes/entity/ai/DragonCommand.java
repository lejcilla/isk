package com.bloodwyrm.caraxes.entity.ai;

/** What the owner told a tamed dragon to do. Wild dragons always roam free. */
public enum DragonCommand {
    FREE_ROAM, FOLLOW, STAY;

    private static final DragonCommand[] VALUES = values();

    public static DragonCommand byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : FREE_ROAM;
    }

    public DragonCommand next() {
        return VALUES[(this.ordinal() + 1) % VALUES.length];
    }

    public String key() {
        return "command.caraxes." + this.name().toLowerCase(java.util.Locale.ROOT);
    }
}
