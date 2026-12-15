package com.bloodwyrm.caraxes.entity;

import com.bloodwyrm.caraxes.config.CaraxesConfig;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class FlightControl {
    public static final float TIRED_FRACTION = 0.25F;
    public static final int GROUND_SCAN = 64;
    private static final double LANDING_BRAKE = 0.35;
    private static final double DIVE_START_DEG = 25.0;
    private static final double DIVE_FULL_DEG = 70.0;
    private static final double HOVER_CLIMB_FRACTION = 0.55;

    private FlightControl() {
    }

    public static Vec3 riderFlight(
        Vec3 cur,
        double forward,
        double strafe,
        float riderPitch,
        float yawDeg,
        boolean ascend,
        boolean descend,
        boolean boost,
        float stamina,
        boolean exhausted,
        float groundDistance,
        FlightControl.FlightState state
    ) {
        return riderFlight(cur, forward, strafe, riderPitch, yawDeg, ascend, descend, boost, stamina, exhausted, groundDistance, state, 1.0, 1.0);
    }

    /** As above, with a per-dragon multiplier on flight speeds and on agility (how quickly it changes course). */
    public static Vec3 riderFlight(
        Vec3 cur,
        double forward,
        double strafe,
        float riderPitch,
        float yawDeg,
        boolean ascend,
        boolean descend,
        boolean boost,
        float stamina,
        boolean exhausted,
        float groundDistance,
        FlightControl.FlightState state,
        double speedScale,
        double agilityScale
    ) {
        double cruise = CaraxesConfig.cruiseSpeed() * speedScale;
        double sprint = CaraxesConfig.sprintSpeed() * speedScale;
        double diveMax = CaraxesConfig.maxDiveSpeed() * speedScale;
        double diveAccel = CaraxesConfig.diveAcceleration();
        double agility = CaraxesConfig.agility() * agilityScale;
        float vigor = exhausted ? 0.0F : Mth.clamp(stamina / 0.25F, 0.0F, 1.0F);
        double strength = exhausted ? 0.6 : 0.8 + 0.2 * (double)vigor;
        boolean sprinting = boost && !exhausted;
        boolean up = ascend && !exhausted;
        boolean hasForward = forward > 0.01;
        // holding Jump while flying forward: hard wingbeats, the fastest level flight (Sprint on top adds 20%)
        boolean power = up && hasForward;
        double top = power ? Math.max(sprint, CaraxesConfig.powerSpeed() * speedScale) * (sprinting ? 1.2 : 1.0) : sprint;
        double base = (sprinting || power ? Mth.lerp((double)vigor, cruise + (top - cruise) * 0.35, top) : cruise) * strength;
        double climbCap = CaraxesConfig.climbSpeed() * speedScale * (sprinting || power ? 1.25 : 1.0) * strength;
        float yawRad = yawDeg * (float) (Math.PI / 180.0);
        Vec3 left = new Vec3((double)Mth.cos(yawRad), 0.0, (double)Mth.sin(yawRad));
        Vec3 dir;
        if (hasForward) {
            Vec3 look = Vec3.directionFromRotation(Mth.clamp(riderPitch, -90.0F, 90.0F), yawDeg);
            dir = look.scale(forward);
            if (strafe != 0.0) {
                dir = dir.add(left.scale(strafe * 0.5));
            }

            if (up) {
                // a gentle climb: speed goes into flying forward, look up to climb steeply
                dir = dir.add(0.0, 0.25, 0.0);
            }

            if (descend) {
                dir = dir.add(0.0, -0.8, 0.0);
            }
        } else {
            dir = Vec3.ZERO;
            if (forward < -0.01) {
                dir = dir.add(Vec3.directionFromRotation(0.0F, yawDeg).scale(forward * 0.35));
            }

            if (strafe != 0.0) {
                dir = dir.add(left.scale(strafe * 0.5));
            }

            if (up) {
                dir = dir.add(0.0, 1.0, 0.0);
            }

            if (descend) {
                dir = dir.add(0.0, -1.0, 0.0);
            }
        }

        double len = dir.length();
        if (len > 1.0) {
            dir = dir.scale(1.0 / len);
            len = 1.0;
        }

        boolean moving = len > 0.05;
        double intensity = 0.0;
        if (moving && dir.y < 0.0 && !exhausted) {
            double downDeg = Math.toDegrees(Math.asin(Mth.clamp(-dir.y / len, 0.0, 1.0)));
            intensity = Mth.clamp((downDeg - 25.0) / 45.0, 0.0, 1.0);
        }

        boolean diving = intensity > 0.0;
        double t = state.throttle;
        if (moving) {
            if (t < base) {
                t = Math.min(base, t + (base - t) * 0.2 + 0.02);
            }

            if (diving) {
                double cap = Mth.lerp(intensity, base, diveMax);
                if (t < cap) {
                    t = Math.min(cap, t + diveAccel * intensity * (sprinting ? 1.3 : 1.0));
                } else if (t > cap) {
                    t = Math.max(cap, t - 0.04);
                }
            } else if (t > base) {
                double bleed = 0.05 + (dir.y > 0.0 ? 0.2 * dir.y / len : 0.0);
                t = Math.max(base, t - bleed);
            }
        } else {
            t = Math.max(0.0, t * 0.9 - 0.02);
        }

        state.throttle = t;
        Vec3 target = dir.scale(t);
        double momentum = Math.max(0.0, t - base);
        double upCap = (hasForward ? climbCap : climbCap * 0.55) + momentum;
        if (target.y > upCap) {
            target = new Vec3(target.x, upCap, target.z);
        }

        if (exhausted) {
            target = new Vec3(target.x, Math.min(target.y, -0.22), target.z);
        }

        Vec3 next;
        if (!moving && !exhausted) {
            next = new Vec3(cur.x * 0.93, cur.y * 0.85, cur.z * 0.93);
            if (next.lengthSqr() < 1.0E-4) {
                next = Vec3.ZERO;
            }
        } else {
            next = steer(cur, target, agility);
        }

        next = softLanding(next, groundDistance);
        if (!diving && state.throttle > base) {
            state.throttle = Math.min(state.throttle, Math.max(base, next.length() + 0.3));
        }

        return next;
    }

    static Vec3 steer(Vec3 cur, Vec3 target, double agility) {
        Vec3 blended = cur.add(target.subtract(cur).scale(agility));
        double curSpeed = cur.length();
        double targetSpeed = target.length();
        if (curSpeed > 0.3 && targetSpeed > 0.3 && blended.lengthSqr() > 1.0E-6) {
            double cos = cur.dot(target) / (curSpeed * targetSpeed);
            if (cos > -0.2) {
                double rate = targetSpeed > curSpeed ? agility : agility * 0.5;
                double speed = curSpeed + (targetSpeed - curSpeed) * rate;
                return blended.normalize().scale(speed);
            }
        }

        return blended;
    }

    public static Vec3 bodyOffset(double forward, double up, float yawDeg, float pitchDeg, float rollDeg, double pivotForward, double pivotUp) {
        float yaw = yawDeg * (float) (Math.PI / 180.0);
        float pitch = pitchDeg * (float) (Math.PI / 180.0);
        float roll = rollDeg * (float) (Math.PI / 180.0);
        Vec3 f = new Vec3((double)(-Mth.sin(yaw)), 0.0, (double)Mth.cos(yaw));
        Vec3 u = new Vec3(0.0, 1.0, 0.0);
        Vec3 r = new Vec3((double)(-Mth.cos(yaw)), 0.0, (double)(-Mth.sin(yaw)));
        Vec3 f1 = f.scale((double)Mth.cos(pitch)).subtract(u.scale((double)Mth.sin(pitch)));
        Vec3 u1 = u.scale((double)Mth.cos(pitch)).add(f.scale((double)Mth.sin(pitch)));
        Vec3 u2 = u1.scale((double)Mth.cos(roll)).add(r.scale((double)Mth.sin(roll)));
        Vec3 pivot = u.scale(pivotUp).add(f.scale(pivotForward));
        return pivot.add(f1.scale(forward - pivotForward)).add(u2.scale(up - pivotUp));
    }

    public static Vec3 riderlessDescent(Vec3 cur, float groundDistance) {
        return softLanding(new Vec3(cur.x * 0.9, Math.max(-0.35, cur.y * 0.9 - 0.03), cur.z * 0.9), groundDistance);
    }

    static Vec3 softLanding(Vec3 m, float groundDistance) {
        if (m.y < 0.0 && groundDistance < 64.0F) {
            double d = (double)groundDistance;
            double limit = d <= 6.0 ? 0.12 + d * 0.06 : 0.48 + Math.sqrt(0.7 * (d - 6.0));
            if (m.y < -limit) {
                m = new Vec3(m.x, -limit, m.z);
            }

            if (d < 4.0 && m.y < -0.05) {
                m = new Vec3(m.x * 0.88, m.y, m.z * 0.88);
            }
        }

        return m;
    }

    public static float groundDistance(Level level, double x, double y, double z) {
        MutableBlockPos pos = new MutableBlockPos();
        int baseY = Mth.floor(y);

        for (int i = 0; i < 64; i++) {
            pos.set(Mth.floor(x), baseY - i, Mth.floor(z));
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() || !level.getFluidState(pos).isEmpty()) {
                return (float)Math.max(0.0, y - (double)(baseY - i + 1));
            }
        }

        return 64.0F;
    }

    public static float staminaDelta(boolean flying, boolean inWater, double horizontal, double vertical) {
        if (flying) {
            if (vertical < -0.12) {
                return -0.006F;
            } else {
                float drain = 0.022F;
                if (vertical > 0.02) {
                    drain += (float)Math.min(vertical, 1.6) * 0.15F;
                }

                double fast = CaraxesConfig.cruiseSpeed() * 1.05;
                if (horizontal > fast) {
                    drain += (float)Math.min(0.03, (horizontal - fast) * 0.03);
                }

                if (horizontal < 0.25 && Math.abs(vertical) < 0.1) {
                    drain += 0.02F;
                }

                return -drain;
            }
        } else if (inWater) {
            return 0.03F;
        } else {
            return horizontal > 0.05 ? 0.07F : 0.13F;
        }
    }

    public static final class FlightState {
        public double throttle;

        public void reset() {
            this.throttle = 0.0;
        }
    }
}
