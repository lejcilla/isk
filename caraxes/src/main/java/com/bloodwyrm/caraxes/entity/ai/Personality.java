package com.bloodwyrm.caraxes.entity.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * A dragon's permanent character: a handful of traits (never all of them) plus a few individual leanings. It is rolled
 * once, saved with the dragon and never re-rolled. Every value the AI reads comes from here, so two dragons in the same
 * situation weigh their options differently.
 */
public final class Personality {
    public enum Trait {
        // temperament
        AGGRESSIVE, CALM, SHORT_TEMPERED, PATIENT, SKITTISH, FEARLESS,
        // social
        SOLITARY, SOCIAL, DOMINANT, SUBMISSIVE, JEALOUS, FRIENDLY,
        // instincts
        TERRITORIAL, PROTECTIVE, CURIOUS, CAUTIOUS, STUBBORN, INDEPENDENT;

        public String label() {
            String s = this.name().toLowerCase(Locale.ROOT).replace('_', '-');
            return Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }
    }

    /** Traits that cannot be held together. */
    private static final Trait[][] OPPOSITES = {
        {Trait.AGGRESSIVE, Trait.CALM},
        {Trait.SHORT_TEMPERED, Trait.PATIENT},
        {Trait.SKITTISH, Trait.FEARLESS},
        {Trait.SOLITARY, Trait.SOCIAL},
        {Trait.DOMINANT, Trait.SUBMISSIVE},
        {Trait.FRIENDLY, Trait.AGGRESSIVE},
        {Trait.STUBBORN, Trait.SUBMISSIVE}
    };

    private final EnumSet<Trait> traits;
    /** Individual leanings in [0, 1], independent of the traits: how readily it starts an interaction, how far it likes
     * to roam, and a small personal offset on every other value. */
    private final float initiative;
    private final float wanderlust;
    private final long seed;

    private Personality(EnumSet<Trait> traits, float initiative, float wanderlust, long seed) {
        this.traits = traits;
        this.initiative = initiative;
        this.wanderlust = wanderlust;
        this.seed = seed;
    }

    /** Rolls a fresh personality: three to five compatible traits and the individual leanings. */
    public static Personality roll(RandomSource rnd) {
        List<Trait> pool = new ArrayList<>(List.of(Trait.values()));
        Collections.shuffle(pool, new java.util.Random(rnd.nextLong()));
        EnumSet<Trait> picked = EnumSet.noneOf(Trait.class);
        int count = 3 + rnd.nextInt(3);
        for (Trait t : pool) {
            if (picked.size() >= count) {
                break;
            }
            if (compatible(picked, t)) {
                picked.add(t);
            }
        }
        return build(picked, rnd.nextFloat(), rnd.nextFloat(), rnd.nextLong());
    }

    /** A personality with exactly these traits (tests and commands). */
    public static Personality of(long seed, Trait... traits) {
        EnumSet<Trait> set = EnumSet.noneOf(Trait.class);
        for (Trait t : traits) {
            if (compatible(set, t)) {
                set.add(t);
            }
        }
        java.util.Random r = new java.util.Random(seed);
        return build(set, r.nextFloat(), r.nextFloat(), seed);
    }

    private static Personality build(EnumSet<Trait> traits, float initiativeRoll, float wanderRoll, long seed) {
        float initiative = 0.25F + 0.5F * initiativeRoll;
        initiative += bias(traits, 0.2F, Trait.SOCIAL, Trait.CURIOUS, Trait.DOMINANT, Trait.AGGRESSIVE, Trait.FRIENDLY);
        initiative -= bias(traits, 0.2F, Trait.CAUTIOUS, Trait.SUBMISSIVE, Trait.SKITTISH, Trait.SOLITARY, Trait.PATIENT);
        float wander = 0.25F + 0.5F * wanderRoll;
        wander += bias(traits, 0.2F, Trait.CURIOUS, Trait.INDEPENDENT, Trait.SOLITARY);
        wander -= bias(traits, 0.2F, Trait.TERRITORIAL, Trait.CAUTIOUS, Trait.SOCIAL);
        return new Personality(traits, Mth.clamp(initiative, 0.0F, 1.0F), Mth.clamp(wander, 0.0F, 1.0F), seed);
    }

    private static float bias(Set<Trait> traits, float step, Trait... any) {
        float b = 0.0F;
        for (Trait t : any) {
            if (traits.contains(t)) {
                b += step;
            }
        }
        return b;
    }

    private static boolean compatible(Set<Trait> set, Trait t) {
        for (Trait[] pair : OPPOSITES) {
            if (pair[0] == t && set.contains(pair[1]) || pair[1] == t && set.contains(pair[0])) {
                return false;
            }
        }
        return true;
    }

    public boolean has(Trait t) {
        return this.traits.contains(t);
    }

    public Set<Trait> traits() {
        return Collections.unmodifiableSet(this.traits);
    }

    private float t(Trait trait) {
        return this.traits.contains(trait) ? 1.0F : 0.0F;
    }

    /** A small fixed personal offset (about +-0.06) so two dragons with the same traits still differ a little. */
    private float jitter(int salt) {
        long h = this.seed * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 29;
        return ((h & 0xFFFF) / 65535.0F - 0.5F) * 0.12F;
    }

    private float clamp(float v, int salt) {
        return Mth.clamp(v + this.jitter(salt), 0.0F, 1.0F);
    }

    // ---- decision modifiers ------------------------------------------------------------------------------------

    /** How readily it starts fights and escalates. */
    public float aggression() {
        return this.clamp(0.3F + 0.45F * t(Trait.AGGRESSIVE) - 0.22F * t(Trait.CALM) + 0.12F * t(Trait.DOMINANT)
            + 0.08F * t(Trait.TERRITORIAL) + 0.08F * t(Trait.SHORT_TEMPERED) - 0.1F * t(Trait.FRIENDLY) - 0.08F * t(Trait.SUBMISSIVE), 1);
    }

    /** Multiplier on how fast anger and irritation build up. */
    public float temper() {
        return Math.max(0.25F, 1.0F + 1.0F * t(Trait.SHORT_TEMPERED) - 0.5F * t(Trait.PATIENT) + 0.35F * t(Trait.AGGRESSIVE)
            - 0.35F * t(Trait.CALM) + 0.25F * t(Trait.JEALOUS) + this.jitter(2) * 2.0F);
    }

    /** Multiplier on how fast anger and irritation fade again. */
    public float composure() {
        return Math.max(0.3F, 1.0F + 0.6F * t(Trait.CALM) + 0.5F * t(Trait.PATIENT) - 0.4F * t(Trait.SHORT_TEMPERED) - 0.2F * t(Trait.AGGRESSIVE));
    }

    /** How many provocations it lets pass before it answers them. */
    public int tolerance() {
        int n = 1 + 2 * (int)t(Trait.PATIENT) + (int)t(Trait.CALM) - (int)t(Trait.SHORT_TEMPERED) - (int)t(Trait.AGGRESSIVE);
        return Math.max(0, n);
    }

    /** Willingness to stand its ground; low values retreat early. */
    public float courage() {
        return this.clamp(0.5F + 0.42F * t(Trait.FEARLESS) - 0.35F * t(Trait.SKITTISH) + 0.1F * t(Trait.DOMINANT) - 0.12F * t(Trait.SUBMISSIVE)
            - 0.08F * t(Trait.CAUTIOUS) + 0.08F * t(Trait.AGGRESSIVE), 3);
    }

    /** Multiplier on how fast fear builds up. */
    public float fearfulness() {
        return Math.max(0.15F, 1.0F + 0.9F * t(Trait.SKITTISH) - 0.75F * t(Trait.FEARLESS) + 0.3F * t(Trait.CAUTIOUS) + this.jitter(4) * 2.0F);
    }

    public float sociability() {
        return this.clamp(0.45F + 0.4F * t(Trait.SOCIAL) - 0.4F * t(Trait.SOLITARY) + 0.1F * t(Trait.FRIENDLY), 5);
    }

    public float dominance() {
        return this.clamp(0.45F + 0.42F * t(Trait.DOMINANT) - 0.4F * t(Trait.SUBMISSIVE) + 0.08F * t(Trait.AGGRESSIVE), 6);
    }

    /** How warmly it treats unfamiliar dragons and players in peaceful circumstances. */
    public float friendliness() {
        return this.clamp(0.4F + 0.42F * t(Trait.FRIENDLY) - 0.15F * t(Trait.TERRITORIAL) - 0.15F * t(Trait.AGGRESSIVE)
            + 0.08F * t(Trait.SOCIAL) - 0.08F * t(Trait.SOLITARY), 7);
    }

    public float curiosity() {
        return this.clamp(0.35F + 0.5F * t(Trait.CURIOUS) - 0.1F * t(Trait.CAUTIOUS) - 0.08F * t(Trait.SKITTISH), 8);
    }

    /** Watches before it approaches; keeps a larger distance from unknowns. */
    public float caution() {
        return this.clamp(0.3F + 0.5F * t(Trait.CAUTIOUS) + 0.2F * t(Trait.SKITTISH) - 0.2F * t(Trait.FEARLESS) - 0.08F * t(Trait.AGGRESSIVE), 9);
    }

    public float territoriality() {
        return this.clamp(0.2F + 0.65F * t(Trait.TERRITORIAL) + 0.1F * t(Trait.DOMINANT) - 0.05F * t(Trait.FRIENDLY), 10);
    }

    /** How strongly it defends its owner, companions and nest. */
    public float protectiveness() {
        return this.clamp(0.35F + 0.55F * t(Trait.PROTECTIVE) + 0.05F * t(Trait.SOCIAL) + 0.05F * t(Trait.TERRITORIAL) - 0.08F * t(Trait.INDEPENDENT), 11);
    }

    /** Chance-like value of doing what it is told straight away. */
    public float obedience() {
        return this.clamp(0.9F - 0.38F * t(Trait.STUBBORN) - 0.15F * t(Trait.INDEPENDENT) + 0.08F * t(Trait.SUBMISSIVE), 12);
    }

    /** Prefers its own decisions; follows from further away and drifts off to explore. */
    public float independence() {
        return this.clamp(0.2F + 0.6F * t(Trait.INDEPENDENT) + 0.1F * t(Trait.SOLITARY) + 0.05F * t(Trait.STUBBORN), 13);
    }

    public float jealousy() {
        return this.has(Trait.JEALOUS) ? 0.85F : 0.08F;
    }

    public float initiative() {
        return this.initiative;
    }

    public float wanderlust() {
        return this.wanderlust;
    }

    /** Fraction of its time it likes to spend lying down when nothing is going on. */
    public float laziness() {
        return this.clamp(0.4F + 0.2F * t(Trait.CALM) + 0.15F * t(Trait.PATIENT) - 0.25F * this.wanderlust + 0.05F * t(Trait.SOLITARY)
            - 0.1F * t(Trait.CURIOUS), 14);
    }

    public String describe() {
        StringBuilder sb = new StringBuilder();
        for (Trait t : this.traits) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(t.label());
        }
        return sb.toString();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (Trait t : this.traits) {
            list.add(StringTag.valueOf(t.name()));
        }
        tag.put("Traits", list);
        tag.putFloat("Initiative", this.initiative);
        tag.putFloat("Wanderlust", this.wanderlust);
        tag.putLong("Seed", this.seed);
        return tag;
    }

    public static Personality load(CompoundTag tag) {
        EnumSet<Trait> set = EnumSet.noneOf(Trait.class);
        ListTag list = tag.getList("Traits", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            try {
                set.add(Trait.valueOf(list.getString(i)));
            } catch (IllegalArgumentException ignored) {
                // a trait from a newer version: skip it
            }
        }
        return new Personality(set, tag.getFloat("Initiative"), tag.getFloat("Wanderlust"), tag.getLong("Seed"));
    }
}
