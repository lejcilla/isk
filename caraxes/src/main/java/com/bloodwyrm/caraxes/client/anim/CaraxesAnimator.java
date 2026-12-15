package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.client.model.ModelCube;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.util.Mth;

public final class CaraxesAnimator {
    public static final String PREFIX = "animation.adult_caraxes.";
    public static final List<String> HIDDEN_BONES = List.of("teenSaddleMain", "SaddleNeck", "Saddle", "SaddleLB", "SaddleTail", "BagL", "BagR");
    public static final String IDLE = "idle";
    public static final String WALK = "walk";
    public static final String SIT = "sit";
    public static final String AIR = "air";
    private static final float LAUNCH_TIME = 1.7F;
    private static final float TOUCHDOWN_TIME = 0.6F;
    private static final double PREP_SECONDS = 2.4;
    private static final double PREP_START_PHASE = 0.6;
    private static final double PREP_FREQ = 1.3583333333333334;
    private static final float PREP_DOWN_FRACTION = 0.56F;
    private static final String[] WING_BONES = new String[]{
        "rightwing2",
        "rightwing4",
        "rightwing9",
        "rightwing13",
        "rightwing5",
        "rightwing1",
        "rightwing10",
        "leftwing2",
        "leftwing4",
        "leftwing9",
        "leftwing13",
        "leftwing5",
        "leftwing1",
        "leftwing10"
    };
    private final Map<String, BedrockAnimation> animations;
    private final AnimInput input = new AnimInput();

    public CaraxesAnimator(Map<String, BedrockAnimation> animations) {
        this.animations = animations;
    }

    public void animate(CaraxesEntity entity, BedrockModel model, float partialTicks) {
        CaraxesAnimator.State state = entity.clientAnimationState instanceof CaraxesAnimator.State s ? s : new CaraxesAnimator.State(entity.getId());
        entity.clientAnimationState = state;
        behaviourCues(entity, state, partialTicks);
        this.animate(this.input.fill(entity, partialTicks), state, model);
    }

    /** Turns what the dragon's mind does (a stretch, a sniff) and how it feels into the idle-life gestures. */
    private static void behaviourCues(CaraxesEntity entity, CaraxesAnimator.State st, float partialTicks) {
        double now = (double)((float)entity.tickCount + partialTicks) / 20.0;
        if (entity.clientEventTick != st.seenEventTick) {
            st.seenEventTick = entity.clientEventTick;
            if (entity.tickCount - entity.clientEventTick < 20) {
                String b = entity.clientEvent == CaraxesEntity.EVENT_STRETCH ? "rouse" : entity.clientEvent == CaraxesEntity.EVENT_SNIFF ? "sniff" : "look";
                st.requestBehaviour(b, now);
            }
        } else if (now >= st.nextMoodCue && !entity.isAsleep()) {
            st.nextMoodCue = now + 3.0 + st.rng.nextFloat() * 4.0;
            switch (entity.getMood()) {
                case IRRITATED, ANGRY -> st.requestBehaviour("tail", now);
                case CURIOUS -> st.requestBehaviour("sniff", now);
                case ALERT, FRIGHTENED, DEFENSIVE -> st.requestBehaviour("look", now);
                default -> {
                }
            }
        }
    }

    public Map<String, BedrockAnimation> animations() {
        return this.animations;
    }

    public void animate(AnimInput in, CaraxesAnimator.State st, BedrockModel model) {
        double now = (double)((float)in.tickCount + in.partialTicks) / 20.0;
        float dt = st.lastTime < 0.0 ? 0.0F : (float)Mth.clamp(now - st.lastTime, 0.0, 0.25);
        st.lastTime = now;
        boolean forced = !in.preview.isEmpty() && this.animations.containsKey("animation.adult_caraxes." + in.preview);
        boolean airborne = isAirborne(in);
        updateKinematics(in, st, dt);
        updateGroundClocks(in, st, now, dt, airborne);
        if (!st.initialized) {
            st.initialized = true;
            st.airborne = airborne;
        } else if (airborne != st.airborne) {
            st.airborne = airborne;
            if (airborne) {
                st.launchStart = now;
                if (st.prepW > 0.2F) {
                    st.flapPhase = st.prepPhase;
                    st.flapAmp = Math.max(1.0F, st.prepAmp);
                } else {
                    st.flapPhase = Math.floor(st.flapPhase) + 0.86;
                    st.flapAmp = 1.0F;
                }

                st.flapFreq = 0.75F;
                st.gliding = false;
                st.glideW = 0.0F;
            } else {
                st.touchdownStart = now;
                st.landing.touchdown(now);
            }

            st.stillTime = 0.0F;
        }

        st.landing.updateApproach(airborne, in.groundDistance, st.vy, st.speed3, dt);
        st.landing.update(now, dt, st.walkWeight(), airborne);
        String desired = forced ? in.preview : this.chooseState(st, in, airborne, dt);
        if (!desired.equals(st.candidate)) {
            st.candidate = desired;
            st.candidateSince = now;
        }

        boolean immediate = forced || st.chosen.isEmpty() || "air".equals(desired) != "air".equals(st.chosen);
        if (immediate || now - st.candidateSince >= 0.3F) {
            st.chosen = desired;
        }

        String main = st.chosen;
        if (!main.equals(st.main)) {
            float blend = st.main.isEmpty() ? 0.0F : blendDuration(st.main, main, forced);
            if ("air".equals(st.main) && st.landing.active()) {
                blend = 0.45F;
            }

            st.switchTo(main, now, blend);
        }

        st.updateWeights(dt);
        this.updateAir(in, st, now, dt, model.profile);
        this.updateIdleLife(st, now, dt);
        AnimContext ctx = new AnimContext();
        fillQueries(in, ctx);
        ctx.setVariable("variable.flap", st.flapPhase * 360.0);
        ctx.setVariable("variable.flap_amp", (double)st.flapAmp);
        ctx.setVariable("variable.bank", (double)st.bank);
        ctx.setVariable("variable.bank_tail", (double)st.bankTail);
        ctx.setVariable("variable.pitch", (double)st.pitch);
        ctx.setVariable("variable.pitch_tail", (double)st.pitchTail);
        ctx.setVariable("variable.ground", (double)st.ground);
        ctx.setVariable("variable.speed", (double)st.speed);
        ctx.setVariable("variable.breath", now * 86.0 + st.seedOffset);
        ctx.setVariable("variable.look_yaw", (double)st.lookYaw);
        ctx.setVariable("variable.look_pitch", (double)st.lookPitch);
        ctx.setVariable("variable.head_tilt", (double)st.headTilt);
        ctx.setVariable("variable.sniff", (double)st.sniff);
        ctx.setVariable("variable.tail_swish", (double)st.tailSwish);
        ctx.setVariable("variable.wing_rouse", (double)st.wingRouse);
        ctx.setVariable("variable.shift", (double)st.shift);
        ctx.setVariable("variable.tired", (double)st.tired);
        this.blendLayers(st, model, ctx, now, forced);
        scalePose(model);
        float air = 0.0F;
        float ground = 0.0F;
        float sit = 0.0F;

        for (CaraxesAnimator.Layer l : st.layers.values()) {
            if ("air".equals(l.name)) {
                air += l.eff;
            } else if ("idle".equals(l.name) || "walk".equals(l.name)) {
                ground += l.eff;
            } else if ("sit".equals(l.name)) {
                sit += l.eff;
            }
        }

        float noLook = 1.0F - st.fireW;
        this.overlay("look_at_player", now, model, ctx, air * 0.7F * noLook);
        this.overlay("look_at_playerground", now, model, ctx, ground * noLook);
        this.overlay("look_at_player_sit", now, model, ctx, sit * noLook);
        float idleLife = 0.0F;

        for (CaraxesAnimator.Layer lx : st.layers.values()) {
            if ("idle".equals(lx.name)) {
                idleLife += lx.eff;
            } else if ("sit".equals(lx.name)) {
                idleLife += 0.6F * lx.eff;
            }
        }

        GroundRig.idleLife(model, now + st.seedOffset, now * 86.0 + st.seedOffset, Math.min(1.0F, idleLife) * noLook);
        LandingRig.applyApproach(model, st.landing.approach * air, now);
        if (st.prepW > 0.001F) {
            applyTakeoffPrep(model, st, now);
        }

        FireBreathPose.apply(model, in, st, now, dt);
        BitePose.apply(model, in, st, now, dt);
        LandingRig.applyTouchdown(model, st.landing);
        applyLegMembranes(model, st, air, now);
        if (!airborne && st.tired > 0.01F) {
            applyGroundFatigue(model, st, now);
        }

        if (model.profile != null && model.profile.extraRig != null) {
            model.profile.extraRig.apply(model, st, now);
        }

        for (String name : HIDDEN_BONES) {
            ModelBone b = model.bone(name);
            if (b != null) {
                b.setHiddenRecursive(true);
            }
        }

        updateEyes(model, st, now);
    }

    private static void scalePose(BedrockModel model) {
        float k = model.profile.poseScale;
        if (k != 1.0F) {
            for (ModelBone b : model.allBones) {
                b.posX *= k;
                b.posY *= k;
                b.posZ *= k;
            }
        }
    }

    private static void updateEyes(BedrockModel model, CaraxesAnimator.State st, double now) {
        float sleeping = 0.0F;
        CaraxesAnimator.Layer sleep = st.layers.get("sleep");
        if (sleep != null) {
            sleeping = sleep.eff;
        }

        if (now >= st.nextBlink) {
            st.blinkStart = now;
            st.nextBlink = now + 2.5 + (double)(st.rng.nextFloat() * 5.0F);
        }

        boolean closed = sleeping > 0.35F || now - st.blinkStart < 0.16;
        switch (model.profile.eyes) {
            case LIDS:
                ModelBone eyesx = model.bone("drogon");
                if (eyesx != null) {
                    for (ModelCube c : eyesx.cubes) {
                        if (c.sizeY > 0.9F && c.sizeY < 1.0F) {
                            c.hidden = closed;
                        }
                    }
                }
                break;
            case OVERLAY:
                ModelBone eyes = model.bone("drogon");
                if (eyes != null) {
                    eyes.hidden = closed;
                }
                break;
            case OPEN_CLOSED:
                ModelBone open = model.bone("open_eyes");
                ModelBone shut = model.bone("closed_eyes");
                if (open != null) {
                    open.hidden = closed;
                }

                if (shut != null) {
                    shut.hidden = !closed;
                }
        }
    }

    private String chooseState(CaraxesAnimator.State st, AnimInput in, boolean airborne, float dt) {
        boolean ridden = in.ridden;
        if (airborne) {
            st.stillTime = 0.0F;
            return "air";
        } else if (in.asleep) {
            st.stillTime = 0.0F;
            st.walking = false;
            return "sleep";
        } else {
            st.walking = st.walking ? st.speed > 0.006F : st.speed > 0.014F;
            if (st.walking) {
                st.stillTime = 0.0F;
                return "walk";
            } else if (ridden) {
                st.stillTime = 0.0F;
                return "idle";
            } else {
                st.stillTime += dt;
                return st.stillTime >= 8.0F && this.has("sit") ? "sit" : "idle";
            }
        }
    }

    private static float blendDuration(String from, String to, boolean forced) {
        if (forced) {
            return 0.5F;
        } else if ("air".equals(to)) {
            return 0.35F;
        } else if ("air".equals(from)) {
            return 0.7F;
        } else if ("sleep".equals(to)) {
            return 2.2F;
        } else if ("sleep".equals(from)) {
            return 1.4F;
        } else if ("sit".equals(to)) {
            return 1.4F;
        } else {
            return "sit".equals(from) ? 0.9F : 0.4F;
        }
    }

    private boolean has(String name) {
        return this.animations.containsKey("animation.adult_caraxes." + name);
    }

    private static boolean isAirborne(AnimInput in) {
        return !in.preview.isEmpty()
            ? !in.preview.equals("idle") && !in.preview.equals("walk") && !in.preview.equals("sit") && !in.preview.equals("land")
            : !in.onGround && !in.inWater && in.noGravity;
    }

    static float approach(float cur, float target, float dt, float tau) {
        return cur + (target - cur) * (1.0F - (float)Math.exp((double)(-dt / tau)));
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    private static void updateKinematics(AnimInput in, CaraxesAnimator.State st, float dt) {
        double dx = in.x - in.xo;
        double dz = in.z - in.zo;
        float h = (float)Math.sqrt(dx * dx + dz * dz);
        float vy = (float)(in.y - in.yo);
        float yawRate = Mth.wrapDegrees(in.yBodyRot - in.yBodyRotO);
        if (dt <= 0.0F && st.lastTime >= 0.0 && !st.kinematicsPrimed) {
            st.speed = h;
            st.speed3 = (float)Math.sqrt((double)(h * h + vy * vy));
            st.vy = vy;
            st.kinematicsPrimed = true;
        }

        st.rawSpeed = h;
        st.speed = approach(st.speed, h, dt, 0.35F);
        st.speed3 = approach(st.speed3, (float)Math.sqrt((double)(h * h + vy * vy)), dt, 0.3F);
        st.vy = approach(st.vy, vy, dt, 0.3F);
        float bankTarget = Mth.clamp(yawRate / 5.0F, -1.0F, 1.0F);
        st.bank = approach(st.bank, bankTarget, dt, 0.4F);
        st.bankTail = approach(st.bankTail, st.bank, dt, 0.6F);
        float pitchTarget = Mth.clamp(vy / 0.4F, -1.0F, 1.0F);
        st.pitch = approach(st.pitch, pitchTarget, dt, 0.45F);
        st.pitchTail = approach(st.pitchTail, st.pitch, dt, 0.7F);
        float proximity = Mth.clamp(1.0F - (in.groundDistance - 1.5F) / 9.0F, 0.0F, 1.0F);
        float descending = Mth.clamp(-st.vy / 0.08F, 0.0F, 1.0F);
        float slow = Mth.clamp(1.0F - st.speed / 0.3F, 0.0F, 1.0F);
        float approachTarget = in.onGround ? 1.0F : proximity * Math.max(descending, slow);
        st.ground = approach(st.ground, approachTarget, dt, 0.3F);
        float tiredTarget = in.exhausted ? 1.0F : Mth.clamp((0.45F - in.stamina) / 0.45F, 0.0F, 1.0F);
        st.tired = approach(st.tired, tiredTarget, dt, 1.2F);
    }

    private void updateAir(AnimInput in, CaraxesAnimator.State st, double now, float dt, DragonProfile profile) {
        FlightRig.Params p = st.air;
        float h = st.speed3;
        float vy = st.vy;
        float tired = st.tired;
        boolean exhausted = in.exhausted;
        float launch = st.launchStart < 0.0 ? 0.0F : 1.0F - smooth((float)((now - st.launchStart) / 1.7F));
        if (launch <= 0.0F) {
            st.launchStart = -1.0;
        }

        float climb = Mth.clamp(vy / 0.3F, 0.0F, 1.0F);
        float falling = Mth.clamp((-vy - 0.15F) / 0.3F, 0.0F, 1.0F);
        float slow = Mth.clamp(1.0F - h / 0.35F, 0.0F, 1.0F);
        float fast = Mth.clamp((h - 1.6F) / 1.2F, 0.0F, 1.0F);
        float hoverT = slow * (1.0F - falling) * (1.0F - launch * 0.5F);
        float sinkT = slow * falling;
        float diveT = Mth.clamp((-vy - 0.5F) / 0.6F, 0.0F, 1.0F) * Mth.clamp((h - 0.8F) / 0.6F, 0.0F, 1.0F);
        float flareT = st.airborne && launch < 0.2F ? st.ground : 0.0F;
        boolean cruising = h > 0.45F && Math.abs(vy) < 0.14F && hoverT < 0.3F;
        // the rider holds Jump: it keeps beating its wings, hard and fast, and glides only when it heads down
        float power = in.powerFlight && !exhausted ? 1.0F : 0.0F;
        float glideT;
        if (launch > 0.05F || climb > 0.3F || hoverT > 0.3F || sinkT > 0.3F || flareT > 0.3F) {
            glideT = 0.0F;
            st.gliding = false;
            st.burstEnd = Math.max(st.burstEnd, st.flapPhase + 1.0);
        } else if (vy < -0.12F && h > 0.3F && (power <= 0.0F || -vy > 0.15F * h)) {
            // heading down (with Jump held: clearly down, steeper than about 8 degrees)
            glideT = 1.0F;
        } else if (power > 0.0F) {
            glideT = 0.0F;
            st.gliding = false;
            st.burstEnd = Math.max(st.burstEnd, st.flapPhase + 1.0);
        } else if (cruising) {
            if (st.gliding) {
                if (now >= st.glideUntil) {
                    st.gliding = false;
                    // mostly it beats its wings: runs of several strokes, then a short glide
                    int beats = 4 + st.rng.nextInt(4) + (fast > 0.5F ? 2 : 0) - (tired > 0.6F ? 1 : 0);
                    st.burstEnd = Math.floor(st.flapPhase) + (double)beats + 0.35;
                }
            } else if (st.flapPhase >= st.burstEnd) {
                st.gliding = true;
                double glideFor = (fast > 0.5F ? 0.8 : 1.2) + (double)st.rng.nextFloat() * 1.4 + (double)tired * 1.5;
                st.glideUntil = now + glideFor;
            }

            glideT = st.gliding ? 1.0F : 0.0F;
        } else {
            glideT = 0.0F;
        }

        if (exhausted) {
            float struggle = 0.5F + 0.5F * (float)Math.sin(now * 1.8479956785822313 + st.seedOffset);
            glideT = 0.3F + 0.7F * smooth((0.75F - struggle) / 0.5F);
        }

        float landing = st.landing.approach;
        if (landing > 0.3F) {
            glideT = 0.0F;
            st.gliding = false;
        }

        float amp = 0.95F + 0.25F * climb + 0.15F * fast + 0.15F * hoverT + 0.3F * launch + 0.15F * flareT;
        float freq = 0.66F + 0.2F * climb + 0.14F * hoverT + 0.12F * fast + 0.3F * launch + 0.2F * flareT - 0.1F * sinkT;
        if (power > 0.0F && glideT <= 0.0F) {
            amp += 0.12F;
            freq += 0.2F;
        }

        amp *= 1.0F - 0.3F * tired;
        freq *= 1.0F - 0.3F * tired;
        amp += 0.3F * landing;
        freq += 0.15F * landing;
        if (exhausted) {
            amp = 0.75F;
            freq = 0.5F;
        }

        if (profile != null) {
            freq *= profile.flapRate;
            amp *= profile.flapPower;
        }

        amp *= 1.0F - tired * 0.15F * (0.5F + 0.5F * (float)Math.sin(now * 2.3 + st.seedOffset));
        float flapTarget = amp * (1.0F - glideT) * (1.0F - 0.85F * diveT);
        st.flapAmp = approach(st.flapAmp, flapTarget, dt, flapTarget > st.flapAmp ? 0.25F : 0.45F);
        st.flapFreq = approach(st.flapFreq, freq, dt, 0.5F);
        st.flapPhase = st.flapPhase + (double)(st.flapFreq * dt);
        if (st.flapPhase > 1000.0) {
            st.flapPhase -= 1000.0;
            st.burstEnd -= 1000.0;
        }

        st.glideW = approach(st.glideW, glideT * (1.0F - diveT), dt, 0.45F);
        st.hoverW = approach(st.hoverW, hoverT, dt, 0.4F);
        st.sinkW = approach(st.sinkW, sinkT, dt, 0.4F);
        st.diveW = approach(st.diveW, diveT, dt, 0.35F);
        st.flareW = approach(st.flareW, flareT, dt, 0.3F);
        float nearT = st.airborne ? Mth.clamp(1.0F - (in.groundDistance - 1.0F) / 12.0F, 0.0F, 1.0F) : 1.0F;
        st.nearGround = approach(st.nearGround, nearT, dt, 0.25F);
        p.phase = st.flapPhase;
        p.flap = st.flapAmp;
        p.glide = st.glideW;
        p.hover = Math.max(st.hoverW, 0.85F * landing);
        p.sink = st.sinkW * (1.0F - landing);
        p.dive = st.diveW * (1.0F - landing);
        p.flare = Math.max(st.flareW, landing);
        p.launch = launch;
        p.nearGround = st.nearGround;
        p.bank = st.bank;
        p.bankTail = st.bankTail;
        p.pitch = st.pitch;
        p.pitchTail = st.pitchTail;
        p.tired = tired;
        p.downFrac = 0.56F + 0.06F * tired;
        p.heave = profile == null ? 1.0F : profile.heave;
        p.neckSag = profile == null ? 0.0F : profile.neckSag;
        p.time = now + st.seedOffset;
    }

    private static void updateGroundClocks(AnimInput in, CaraxesAnimator.State st, double now, float dt, boolean airborne) {
        boolean prep = in.takeoffPrep && !airborne;
        if (prep && !st.takeoffPrep) {
            st.prepStart = now;
        }

        st.takeoffPrep = prep;
        st.prepW = approach(st.prepW, prep ? 1.0F : 0.0F, dt, prep ? 0.12F : 0.3F);
        if (prep) {
            float k = (float)((now - st.prepStart) / 1.6);
            st.prepPhase = 0.6 + 1.3583333333333334 * (now - st.prepStart);
            st.prepAmp = smooth(k / 0.12F) * (0.8F + 0.45F * Math.min(1.0F, k));
        } else if (st.prepW > 0.0F) {
            st.prepPhase += 1.3583333333333334 * (double)dt;
        }

        if (st.asleep && !in.asleep) {
            st.requestBehaviour("rouse", now + 0.9);
        }

        st.asleep = in.asleep;
        st.sleepW = approach(st.sleepW, in.asleep ? 1.0F : 0.0F, dt, 1.2F);
        st.sleep.update(now, st.rng, in.asleep);
    }

    private static void applyTakeoffPrep(BedrockModel model, CaraxesAnimator.State st, double now) {
        float w = smooth(st.prepW);
        float progress = (float)Mth.clamp((now - st.prepStart) / 1.6, 0.0, 1.0);
        int n = WING_BONES.length;
        if (st.wingSave.length != n * 3) {
            st.wingSave = new float[n * 3];
        }

        for (int i = 0; i < n; i++) {
            ModelBone b = model.bone(WING_BONES[i]);
            if (b != null) {
                st.wingSave[i * 3] = b.rotX;
                st.wingSave[i * 3 + 1] = b.rotY;
                st.wingSave[i * 3 + 2] = b.rotZ;
            }
        }

        GroundRig.prepWings(model, st.prepPhase, st.prepAmp, 0.56F);

        for (int ix = 0; ix < n; ix++) {
            ModelBone b = model.bone(WING_BONES[ix]);
            if (b != null) {
                b.rotX = st.wingSave[ix * 3] + (b.rotX - st.wingSave[ix * 3]) * w;
                b.rotY = st.wingSave[ix * 3 + 1] + (b.rotY - st.wingSave[ix * 3 + 1]) * w;
                b.rotZ = st.wingSave[ix * 3 + 2] + (b.rotZ - st.wingSave[ix * 3 + 2]) * w;
            }
        }

        GroundRig.takeoffPrep(model, w, progress, st.prepPhase, 0.56F);
    }

    private static void applyLegMembranes(BedrockModel model, CaraxesAnimator.State st, float airWeight, double now) {
        FlightRig.Params p = st.air;
        float hang = Math.max(Math.max(p.hover, p.launch), Math.max(p.sink, p.flare));
        float open = smooth(airWeight) * (1.0F - hang);
        st.membraneOpen = approach(st.membraneOpen, open, (float)Math.max(0.0, now - st.membraneTime), 0.35F);
        st.membraneTime = now;
        float speed = Mth.clamp(st.speed3 / 2.0F, 0.0F, 1.0F);
        double w = now * 2.0 * Math.PI * (1.4 + 1.6 * (double)speed) + st.seedOffset;
        float amp = 0.35F + 0.65F * speed;
        FlightRig.legMembrane(model, "LegMembraneR", 1.0F, st.membraneOpen, amp * (float)Math.sin(w));
        FlightRig.legMembrane(model, "LegMembraneR2", 1.0F, st.membraneOpen, amp * (float)Math.sin(w));
        FlightRig.legMembrane(model, "LegMembraneR3", 1.0F, st.membraneOpen, amp * (float)Math.sin(w));
        FlightRig.legMembrane(model, "LegMembraneL", -1.0F, st.membraneOpen, amp * (float)Math.sin(w + 1.3));
        FlightRig.legMembrane(model, "LegMembraneL2", -1.0F, st.membraneOpen, amp * (float)Math.sin(w + 1.3));
        FlightRig.legMembrane(model, "LegMembraneL3", -1.0F, st.membraneOpen, amp * (float)Math.sin(w + 1.3));
    }

    private static void applyGroundFatigue(BedrockModel model, CaraxesAnimator.State st, double now) {
        float pant = 0.5F + 0.5F * (float)Math.sin(now * 2.0 * Math.PI * 1.4);
        addRot(model, "Neck", 6.0F * st.tired);
        addRot(model, "drogon2", 5.0F * st.tired);
        addRot(model, "jaw", st.tired * (4.0F + 7.0F * pant));
    }

    private static void addRot(BedrockModel model, String bone, float degreesX) {
        ModelBone b = model.bone(bone);
        if (b != null) {
            b.rotX = b.rotX + (float)Math.toRadians((double)(-degreesX));
        }
    }

    private static float envelope(double t, double start, double duration, float rise) {
        double x = (t - start) / duration;
        if (!(x <= 0.0) && !(x >= 1.0)) {
            return x < (double)rise ? smooth((float)(x / (double)rise)) : 1.0F - smooth((float)((x - (double)rise) / (double)(1.0F - rise)));
        } else {
            return 0.0F;
        }
    }

    private void updateIdleLife(CaraxesAnimator.State st, double now, float dt) {
        float idleWeight = 0.0F;

        for (CaraxesAnimator.Layer l : st.layers.values()) {
            if ("idle".equals(l.name) || "sit".equals(l.name)) {
                idleWeight += l.eff;
            }
        }

        boolean active = idleWeight > 0.5F;
        if (!active) {
            st.event = null;
            st.nextEvent = Math.max(st.nextEvent, now + 1.5 + (double)(st.rng.nextFloat() * 2.0F));
            st.lookYawTarget = 0.0F;
            st.lookPitchTarget = 0.0F;
            st.tiltTarget = 0.0F;
            st.shiftTarget = 0.0F;
        } else if (st.event == null && now >= st.nextEvent) {
            startEvent(st, now);
        } else if (st.event != null && now >= st.eventEnd) {
            if ("look".equals(st.event)) {
                if (st.rng.nextFloat() < 0.35F) {
                    st.lookYawTarget = (st.rng.nextFloat() * 2.0F - 1.0F) * 38.0F;
                    st.lookPitchTarget = -6.0F + st.rng.nextFloat() * 16.0F;
                    st.tiltTarget = (st.rng.nextFloat() * 2.0F - 1.0F) * 9.0F;
                    st.eventEnd = now + 1.2 + (double)(st.rng.nextFloat() * 2.0F);
                    return;
                }

                st.lookYawTarget = 0.0F;
                st.lookPitchTarget = 0.0F;
                st.tiltTarget = 0.0F;
            }

            st.event = null;
            st.nextEvent = now + 2.0 + (double)(st.rng.nextFloat() * 4.5F);
        }

        st.lookYaw = approach(st.lookYaw, st.lookYawTarget, dt, 0.45F);
        st.lookPitch = approach(st.lookPitch, st.lookPitchTarget, dt, 0.5F);
        st.headTilt = approach(st.headTilt, st.tiltTarget, dt, 0.5F);
        st.shift = approach(st.shift, st.shiftTarget, dt, 0.7F);
        st.sniff = "sniff".equals(st.event) ? envelope(now, st.eventStart, st.eventEnd - st.eventStart, 0.3F) : approach(st.sniff, 0.0F, dt, 0.2F);
        st.tailSwish = "tail".equals(st.event) ? envelope(now, st.eventStart, st.eventEnd - st.eventStart, 0.25F) : approach(st.tailSwish, 0.0F, dt, 0.3F);
        st.wingRouse = "rouse".equals(st.event) ? envelope(now, st.eventStart, st.eventEnd - st.eventStart, 0.35F) : approach(st.wingRouse, 0.0F, dt, 0.25F);
        if (!active) {
            st.sniff = approach(st.sniff, 0.0F, dt, 0.2F);
            st.tailSwish = approach(st.tailSwish, 0.0F, dt, 0.2F);
            st.wingRouse = approach(st.wingRouse, 0.0F, dt, 0.2F);
        }
    }

    private static void startEvent(CaraxesAnimator.State st, double now) {
        float r = st.rng.nextFloat();
        if (st.requested != null) {
            String var4 = st.requested;

            r = switch (var4) {
                case "look" -> 0.1F;
                case "sniff" -> 0.45F;
                case "tail" -> 0.6F;
                case "rouse" -> 0.8F;
                default -> 0.95F;
            };
            st.requested = null;
        }

        st.eventStart = now;
        if (r < 0.38F) {
            st.event = "look";
            st.lookYawTarget = (float)(st.rng.nextBoolean() ? 1 : -1) * (14.0F + st.rng.nextFloat() * 26.0F);
            st.lookPitchTarget = -6.0F + st.rng.nextFloat() * 16.0F;
            st.tiltTarget = (st.rng.nextFloat() * 2.0F - 1.0F) * 9.0F;
            st.eventEnd = now + 1.6 + (double)(st.rng.nextFloat() * 2.2F);
        } else if (r < 0.54F) {
            st.event = "sniff";
            st.eventEnd = now + 2.0 + (double)(st.rng.nextFloat() * 0.8F);
        } else if (r < 0.74F) {
            st.event = "tail";
            st.eventEnd = now + 2.6 + (double)(st.rng.nextFloat() * 1.2F);
        } else if (r < 0.86F) {
            st.event = "rouse";
            st.eventEnd = now + 2.6 + (double)(st.rng.nextFloat() * 0.6F);
        } else {
            st.event = "shift";
            st.shiftTarget = st.shiftTarget > 0.0F ? -1.0F : (st.shiftTarget < 0.0F ? 1.0F : (float)(st.rng.nextBoolean() ? 1 : -1));
            if (st.rng.nextFloat() < 0.3F) {
                st.shiftTarget = 0.0F;
            }

            st.eventEnd = now + 1.8;
        }
    }

    private void blendLayers(CaraxesAnimator.State st, BedrockModel model, AnimContext ctx, double now, boolean forced) {
        List<ModelBone> bones = model.allBones;
        int n = bones.size() * 9;
        if (st.acc.length != n) {
            st.acc = new float[n];
        }

        float total = 0.0F;

        for (CaraxesAnimator.Layer l : st.layers.values()) {
            total += l.eff;
        }

        model.resetPose();
        if (st.layers.size() != 1 && !(total <= 0.0F)) {
            Arrays.fill(st.acc, 0.0F);

            for (CaraxesAnimator.Layer l : st.layers.values()) {
                if (!(l.eff <= 0.0F)) {
                    float w = l.eff / total;
                    model.resetPose();
                    this.play(st, l.name, now - l.start, model, ctx, forced);
                    int i = 0;

                    for (ModelBone b : bones) {
                        float[] a = st.acc;
                        a[i] += b.rotX * w;
                        a[i + 1] = a[i + 1] + b.rotY * w;
                        a[i + 2] = a[i + 2] + b.rotZ * w;
                        a[i + 3] = a[i + 3] + b.posX * w;
                        a[i + 4] = a[i + 4] + b.posY * w;
                        a[i + 5] = a[i + 5] + b.posZ * w;
                        a[i + 6] = a[i + 6] + b.scaleX * w;
                        a[i + 7] = a[i + 7] + b.scaleY * w;
                        a[i + 8] = a[i + 8] + b.scaleZ * w;
                        i += 9;
                    }
                }
            }

            int i = 0;

            for (ModelBone b : bones) {
                float[] a = st.acc;
                b.resetPose();
                b.rotX = a[i];
                b.rotY = a[i + 1];
                b.rotZ = a[i + 2];
                b.posX = a[i + 3];
                b.posY = a[i + 4];
                b.posZ = a[i + 5];
                b.scaleX = a[i + 6];
                b.scaleY = a[i + 7];
                b.scaleZ = a[i + 8];
                i += 9;
            }
        } else {
            CaraxesAnimator.Layer only = st.layers.get(st.main);
            if (only != null) {
                this.play(st, only.name, now - only.start, model, ctx, forced);
            }
        }
    }

    private void play(CaraxesAnimator.State st, String name, double seconds, BedrockModel model, AnimContext ctx, boolean forced) {
        if ("air".equals(name)) {
            FlightRig.apply(model, st.air);
        } else if ("sleep".equals(name)) {
            this.playClip("sit", seconds, model, ctx, false);
            GroundRig.sleep(model, st.sleep, st.lastTime, st.lastTime + st.seedOffset);
        } else if ("walk".equals(name) && !forced) {
            this.playClip("idle", seconds, model, ctx, false);
            st.stance = LocomotionRig.captureStance(model, st.stance);
            model.resetPose();
            this.playClip(name, st.loco.phase * 2.0, model, ctx, false);
            LocomotionRig.restoreStance(model, st.stance);
        } else {
            this.playClip(name, seconds, model, ctx, forced);
        }
    }

    private void playClip(String name, double seconds, BedrockModel model, AnimContext ctx, boolean forced) {
        BedrockAnimation anim = this.animations.get("animation.adult_caraxes." + name);
        if (anim != null) {
            double t = Math.max(0.0, seconds);
            if (forced && !anim.loop && !Double.isInfinite(anim.length) && anim.length > 0.0) {
                t %= anim.length + 1.0;
            }

            ctx.animTime = anim.localTime(t);
            anim.apply(model, ctx, 1.0F);
        }
    }

    private void overlay(String name, double now, BedrockModel model, AnimContext ctx, float weight) {
        BedrockAnimation anim = this.animations.get("animation.adult_caraxes." + name);
        if (anim != null && !(weight <= 0.001F)) {
            ctx.animTime = anim.localTime(now);
            anim.applyAdditive(model, ctx, Math.min(1.0F, weight));
        }
    }

    private static void fillQueries(AnimInput in, AnimContext ctx) {
        float pt = in.partialTicks;
        float bodyYaw = Mth.rotLerp(pt, in.yBodyRotO, in.yBodyRot);
        float headYaw = Mth.rotLerp(pt, in.yHeadRotO, in.yHeadRot);
        ctx.targetYRotation = (double)Mth.wrapDegrees(headYaw - bodyYaw);
        ctx.targetXRotation = (double)Mth.lerp(pt, in.xRotO, in.xRot);
        ctx.verticalSpeed = (in.y - in.yo) * 20.0;
        ctx.yawSpeed = (double)Mth.wrapDegrees(in.yBodyRot - in.yBodyRotO) * 20.0;
        double dx = in.x - in.xo;
        double dz = in.z - in.zo;
        ctx.groundSpeed = Math.sqrt(dx * dx + dz * dz) * 20.0;
        ctx.lifeTime = (double)((float)in.tickCount + pt) / 20.0;
    }

    static final class Layer {
        final String name;
        double start;
        float raw;
        float rate;
        float eff;

        Layer(String name, double start) {
            this.name = name;
            this.start = start;
        }
    }

    public static final class State {
        /** Wing-beat clock in beats (the fraction is how far into the current beat), for effects timed to the wings. */
        public double wingPhase() {
            return this.air.phase;
        }

        /** How hard the wings beat: about 1 in flapping flight, near 0 while gliding. */
        public float wingFlap() {
            return this.air.flap;
        }

        /** Share of each beat taken by the downstroke. */
        public float wingDownFraction() {
            return this.air.downFrac;
        }

        public float fireW;
        int seenEventTick = -1000;
        double nextMoodCue;
        float biteW;
        int biteAction;
        float biteAge;
        public boolean fireActive;
        public double fireStart = -1.0;
        public double fireEnd = -1.0;
        public float fireAimPitch;
        public float fireAimYaw;
        final Random rng;
        final double seedOffset;
        final Map<String, CaraxesAnimator.Layer> layers = new LinkedHashMap<>();
        final FlightRig.Params air = new FlightRig.Params();
        float[] acc = new float[0];
        double lastTime = -1.0;
        boolean initialized;
        boolean airborne;
        boolean walking;
        boolean kinematicsPrimed;
        String main = "";
        String chosen = "";
        String candidate = "";
        double candidateSince;
        float stillTime;
        float speed;
        float speed3;
        float membraneOpen;
        double membraneTime;
        float rawSpeed;
        float vy;
        float bank;
        float bankTail;
        float pitch;
        float pitchTail;
        float ground;
        float tired;
        double flapPhase;
        float flapAmp;
        float flapFreq = 0.66F;
        boolean gliding;
        double glideUntil;
        double burstEnd;
        float glideW;
        float hoverW;
        float sinkW;
        float diveW;
        float flareW;
        float nearGround = 1.0F;
        double launchStart = -1.0;
        double touchdownStart = -1.0;
        String event;
        double eventStart;
        double eventEnd;
        double nextEvent = 2.5;
        float lookYaw;
        float lookPitch;
        float headTilt;
        float lookYawTarget;
        float lookPitchTarget;
        float tiltTarget;
        float sniff;
        float tailSwish;
        float wingRouse;
        float shift;
        float shiftTarget;
        String requested;
        boolean asleep;
        boolean takeoffPrep;
        float[] stance = new float[0];
        public final LocomotionRig.State loco = new LocomotionRig.State();
        double prepStart;
        double prepPhase;
        float prepAmp;
        float prepW;
        float[] wingSave = new float[0];
        float sleepW;
        double blinkStart = -10.0;
        double nextBlink = 3.0;
        final GroundRig.SleepState sleep = new GroundRig.SleepState();
        final LandingRig.State landing = new LandingRig.State();

        public boolean landingActive() {
            return this.landing.active();
        }

        public State(int seed) {
            this.rng = new Random((long)seed * 341873128712L + 132897987541L);
            this.seedOffset = (double)(seed % 1000) * 0.7;
            this.nextEvent = 1.5 + (double)(this.rng.nextFloat() * 3.0F);
        }

        void switchTo(String name, double start, float duration) {
            CaraxesAnimator.Layer target = this.layers.get(name);
            if (target == null) {
                target = new CaraxesAnimator.Layer(name, start);
                this.layers.put(name, target);
            }

            float rate = duration <= 0.0F ? 1000.0F : 1.0F / duration;

            for (CaraxesAnimator.Layer l : this.layers.values()) {
                l.rate = l == target ? rate : -rate;
            }

            if (duration <= 0.0F) {
                for (CaraxesAnimator.Layer l : this.layers.values()) {
                    l.raw = l == target ? 1.0F : 0.0F;
                }
            }

            this.main = name;
        }

        void updateWeights(float dt) {
            List<String> dead = new ArrayList<>();

            for (CaraxesAnimator.Layer l : this.layers.values()) {
                l.raw = Mth.clamp(l.raw + l.rate * dt, 0.0F, 1.0F);
                l.eff = CaraxesAnimator.smooth(l.raw);
                if (l.raw <= 0.0F && l.rate < 0.0F) {
                    dead.add(l.name);
                }
            }

            dead.forEach(this.layers::remove);
            if (this.layers.isEmpty() && !this.main.isEmpty()) {
                CaraxesAnimator.Layer lx = new CaraxesAnimator.Layer(this.main, 0.0);
                lx.raw = 1.0F;
                lx.eff = 1.0F;
                this.layers.put(this.main, lx);
            }
        }

        float layerWeight(String name) {
            CaraxesAnimator.Layer l = this.layers.get(name);
            return l == null ? 0.0F : l.eff;
        }

        float groundStanceWeight() {
            return this.airborne ? 0.0F : Math.max(0.0F, 1.0F - this.layerWeight("air"));
        }

        float walkWeight() {
            return this.layerWeight("walk");
        }

        float limbEngage(boolean front) {
            float e = front ? 1.0F - this.prepW : 1.0F;
            return Math.max(0.0F, e * this.landing.engage(front));
        }

        public void requestBehaviour(String behaviour, double atSeconds) {
            this.requested = behaviour;
            this.event = null;
            this.nextEvent = atSeconds;
        }

        public String describe() {
            StringBuilder sb = new StringBuilder();

            for (CaraxesAnimator.Layer l : this.layers.values()) {
                if (sb.length() > 0) {
                    sb.append("  ");
                }

                sb.append(l.name).append(' ').append(Math.round(l.eff * 100.0F)).append('%');
            }

            if (this.layers.containsKey("air")) {
                sb.append(
                    String.format(
                        "  [flap %.2f @%.2fHz glide %.2f hover %.2f sink %.2f dive %.2f flare %.2f]",
                        this.flapAmp,
                        this.flapFreq,
                        this.glideW,
                        this.hoverW,
                        this.sinkW,
                        this.diveW,
                        this.flareW
                    )
                );
            }

            if (this.event != null) {
                sb.append("   [").append(this.event).append(']');
            }

            return sb.toString();
        }

        public String main() {
            return this.main;
        }
    }
}
