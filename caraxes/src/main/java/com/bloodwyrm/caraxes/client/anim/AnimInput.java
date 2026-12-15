package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

public final class AnimInput {
    public static final int GROUND_SCAN = 14;
    public int entityId;
    public int tickCount;
    public float partialTicks;
    public double x;
    public double y;
    public double z;
    public double xo;
    public double yo;
    public double zo;
    public float yBodyRot;
    public float yBodyRotO;
    public float yHeadRot;
    public float yHeadRotO;
    public float xRot;
    public float xRotO;
    public boolean onGround;
    public boolean inWater;
    public boolean noGravity;
    public boolean ridden;
    public float groundDistance = 14.0F;
    public String preview = "";
    public float stamina = 1.0F;
    public boolean exhausted;
    public boolean asleep;
    public boolean takeoffPrep;
    /** The rider holds Jump in flight: hard, continuous wingbeats unless it heads down. */
    public boolean powerFlight;
    public int fireTicks;
    public float aimPitch;
    public float aimYaw;
    /** The head/jaw action (see DragonAction) and how long ago it started, in seconds. */
    public int action;
    public float actionAge;

    public AnimInput fill(CaraxesEntity e, float partialTicks) {
        this.entityId = e.getId();
        this.tickCount = e.tickCount;
        this.partialTicks = partialTicks;
        this.x = e.getX();
        this.y = e.getY();
        this.z = e.getZ();
        this.xo = e.xo;
        this.yo = e.yo;
        this.zo = e.zo;
        this.yBodyRot = e.yBodyRot;
        this.yBodyRotO = e.yBodyRotO;
        this.yHeadRot = e.yHeadRot;
        this.yHeadRotO = e.yHeadRotO;
        this.xRot = e.getXRot();
        this.xRotO = e.xRotO;
        this.onGround = e.onGround();
        this.inWater = e.isInWater();
        this.noGravity = e.isNoGravity();
        this.ridden = e.isVehicle();
        this.preview = e.getPreviewAnimation();
        this.stamina = e.getStamina() / 100.0F;
        this.exhausted = e.isExhausted();
        this.asleep = e.isAsleep();
        this.takeoffPrep = e.isPreparingTakeoff();
        this.powerFlight = e.isPowerFlying();
        this.fireTicks = e.fireTicks;
        LivingEntity rider = e.getControllingPassenger();
        if (e.fireTicks > 0 && e.clientFireDir != null) {
            // breathing fire: the head points along the jet, which converges on the point under the crosshair
            Vec3 dir = e.clientFireDir;
            float pitch = (float)Math.toDegrees(-Math.asin(Mth.clamp(dir.y, -1.0, 1.0)));
            float yaw = (float)Math.toDegrees(Mth.atan2(-dir.x, dir.z));
            this.aimPitch = pitch - e.getFlightPitch(partialTicks);
            this.aimYaw = Mth.wrapDegrees(yaw - Mth.rotLerp(partialTicks, e.yBodyRotO, e.yBodyRot));
        } else if (rider != null) {
            this.aimPitch = rider.getViewXRot(partialTicks) - e.getFlightPitch(partialTicks);
            this.aimYaw = Mth.wrapDegrees(rider.getViewYRot(partialTicks) - Mth.rotLerp(partialTicks, e.yBodyRotO, e.yBodyRot));
        } else if (e.fireTicks > 0) {
            // breathing fire on its own: the flame follows where its head looks
            this.aimPitch = e.getViewXRot(partialTicks) - e.getFlightPitch(partialTicks);
            this.aimYaw = Mth.wrapDegrees(e.getViewYRot(partialTicks) - Mth.rotLerp(partialTicks, e.yBodyRotO, e.yBodyRot));
        } else {
            this.aimPitch = 0.0F;
            this.aimYaw = 0.0F;
        }

        this.action = e.getAction().ordinal();
        this.actionAge = Math.max(0.0F, (e.tickCount - e.clientActionTick + partialTicks) / 20.0F);

        this.groundDistance = this.onGround ? 0.0F : scanGround(e.level(), e.getX(), e.getY(), e.getZ());
        return this;
    }

    private static float scanGround(Level level, double x, double y, double z) {
        MutableBlockPos pos = new MutableBlockPos();
        int baseY = (int)Math.floor(y);

        for (int i = 0; i < 14; i++) {
            pos.set(Math.floor(x), (double)(baseY - i), Math.floor(z));
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return (float)Math.max(0.0, y - (double)(baseY - i + 1));
            }
        }

        return 14.0F;
    }
}
