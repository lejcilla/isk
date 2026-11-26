package com.antinatural.entity;

/** The six growth stages of the Bedrock robust dragon ("mark_variant" 0..5). */
public enum DragonStage {
    //        health atk  scale from->to  growth secs  geo        flySpeed
    BABY(       16,  4, 0.30f, 0.72f, 12000, Geo.BABY,  0.0f),
    TODDLER(    25,  6, 0.72f, 1.50f, 18000, Geo.BABY,  0.0f),
    YOUNG(      80,  8, 0.65f, 1.30f,  8400, Geo.YOUNG, 0.55f),
    YOUNG_ADULT(150, 12, 1.30f, 2.00f, 8400, Geo.YOUNG, 0.75f),
    ADULT(     300, 16, 1.00f, 1.00f,    -1, Geo.ADULT, 1.00f),
    ELDER(     400, 20, 2.00f, 2.00f,    -1, Geo.ADULT, 1.20f);

    public enum Geo {
        // base hitbox at scale 1, seat height/forward, mouth height/forward (blocks, model already re-centred)
        BABY(1.2f, 0.7f, 0.0f, 0.0f, 0.55f, 1.0f, 8.5f),
        YOUNG(1.6f, 2.1f, 1.95f, 0.45f, 1.45f, 3.1f, 21f),
        ADULT(2.6f, 4.2f, 4.35f, 0.5f, 3.8f, 5.9f, 50f);

        public final float width, height, seatY, seatForward, mouthY, mouthForward;
        /** Shift (model units) that moves the body over the hitbox instead of the tail. */
        public final float modelOffset;

        Geo(float width, float height, float seatY, float seatForward, float mouthY, float mouthForward, float modelOffset) {
            this.width = width;
            this.height = height;
            this.seatY = seatY;
            this.seatForward = seatForward;
            this.mouthY = mouthY;
            this.mouthForward = mouthForward;
            this.modelOffset = modelOffset;
        }
    }

    public final int health, attack, growthSeconds;
    public final float scaleFrom, scaleTo, flySpeed;
    public final Geo geo;

    DragonStage(int health, int attack, float scaleFrom, float scaleTo, int growthSeconds, Geo geo, float flySpeed) {
        this.health = health;
        this.attack = attack;
        this.scaleFrom = scaleFrom;
        this.scaleTo = scaleTo;
        this.growthSeconds = growthSeconds;
        this.geo = geo;
        this.flySpeed = flySpeed;
    }

    public static DragonStage byId(int id) {
        DragonStage[] v = values();
        return v[Math.max(0, Math.min(v.length - 1, id))];
    }

    public DragonStage next() {
        return this == ELDER ? ELDER : values()[ordinal() + 1];
    }

    public boolean canFly() {
        return ordinal() >= YOUNG.ordinal();
    }

    public boolean canBeRidden() {
        return ordinal() >= YOUNG.ordinal();
    }

    /** Feeding growth per cooked meat (Bedrock: 0.1 default for babies, 0.2 for young and up). */
    public float feedGrowth() {
        return ordinal() <= TODDLER.ordinal() ? 0.1f : 0.2f;
    }
}
