package com.bloodwyrm.caraxes.entity.ai;

/** A short, visible action of the head and jaws, synced to clients so the model can show it. */
public enum DragonAction {
    NONE,
    /** A quick bite. */
    SNAP,
    /** Prey held in the jaws. */
    HOLD,
    /** Thrashing the head with prey in the jaws. */
    SHAKE,
    /** Flinging the prey away with a toss of the head. */
    TOSS,
    /** Head low, jaws parted, a growl: back off. */
    WARN,
    /** Head up, jaws wide: a roar. */
    ROAR;

    private static final DragonAction[] VALUES = values();

    public static DragonAction byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : NONE;
    }

    public boolean holding() {
        return this == HOLD || this == SHAKE;
    }
}
