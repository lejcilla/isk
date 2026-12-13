package com.bloodwyrm.caraxes.entity.ai;

/** A dragon's passing emotional state, derived from its feelings each think and synced to the client. */
public enum Mood {
    RELAXED, ALERT, IRRITATED, ANGRY, FRIGHTENED, CURIOUS, DEFENSIVE, EXHAUSTED;

    private static final Mood[] VALUES = values();

    public static Mood byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : RELAXED;
    }

    public String key() {
        return "mood.caraxes." + this.name().toLowerCase(java.util.Locale.ROOT);
    }
}
