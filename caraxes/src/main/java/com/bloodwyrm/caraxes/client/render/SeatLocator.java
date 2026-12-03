package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class SeatLocator {
    private static final double SIT_DEPTH = 0.27;
    private static final float SMOOTH_SECONDS = 0.12F;

    private SeatLocator() {
    }

    public static void update(CaraxesEntity entity, BedrockModel model, float partialTick) {
        ModelBone torso = model.bone("drogon3");
        if (torso != null && entity.isVehicle()) {
            Matrix4f m = new Matrix4f().scale(2.0F);
            ModelSpace.applyChain(m, torso);
            Vector3f seat = model.profile.seat;
            Vector3f p = m.transformPosition(new Vector3f(seat.x / 16.0F, seat.y / 16.0F, seat.z / 16.0F));
            double forward = (double)(-p.z);
            double up = (double)p.y + 0.01 - 0.27;
            double now = ((double)entity.tickCount + (double)partialTick) / 20.0;
            if (!Double.isNaN(entity.clientSeatForward) && entity.tickCount - entity.clientSeatTick <= 10) {
                double dt = Math.max(0.0, Math.min(0.25, now - entity.clientSeatTime));
                double k = 1.0 - Math.exp(-dt / 0.12F);
                entity.clientSeatForward = entity.clientSeatForward + (forward - entity.clientSeatForward) * k;
                entity.clientSeatUp = entity.clientSeatUp + (up - entity.clientSeatUp) * k;
            } else {
                entity.clientSeatForward = forward;
                entity.clientSeatUp = up;
            }

            entity.clientSeatTime = now;
            entity.clientSeatTick = entity.tickCount;
        }
    }
}
