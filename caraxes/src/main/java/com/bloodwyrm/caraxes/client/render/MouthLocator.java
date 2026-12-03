package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class MouthLocator {
    private MouthLocator() {
    }

    public static void update(CaraxesEntity entity, BedrockModel model, float partialTick) {
        ModelBone head = model.bone("drogon2");
        if (head != null) {
            Matrix4f m = new Matrix4f();
            float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            m.rotateY((180.0F - bodyYaw) * (float) (Math.PI / 180.0));
            float pitch = entity.getFlightPitch(partialTick);
            float roll = entity.getFlightRoll(partialTick);
            if (pitch != 0.0F || roll != 0.0F) {
                m.translate(0.0F, 4.5F, -0.5F);
                m.rotateX(-pitch * (float) (Math.PI / 180.0));
                m.rotateZ(-roll * (float) (Math.PI / 180.0));
                m.translate(0.0F, -4.5F, 0.5F);
            }

            m.translate(0.0F, 0.01F, 0.0F);
            m.scale(2.0F);
            List<ModelBone> chain = new ArrayList<>();

            for (ModelBone b = head; b != null; b = b.parent) {
                chain.add(0, b);
            }

            for (ModelBone b : chain) {
                m.translate(-b.posX / 16.0F, b.posY / 16.0F, b.posZ / 16.0F);
                m.translate(b.pivotX / 16.0F, b.pivotY / 16.0F, b.pivotZ / 16.0F);
                if (b.rotZ != 0.0F) {
                    m.rotateZ(b.rotZ);
                }

                if (b.rotY != 0.0F) {
                    m.rotateY(b.rotY);
                }

                if (b.rotX != 0.0F) {
                    m.rotateX(b.rotX);
                }

                m.scale(b.scaleX, b.scaleY, b.scaleZ);
                m.translate(-b.pivotX / 16.0F, -b.pivotY / 16.0F, -b.pivotZ / 16.0F);
            }

            Vector3f mouth = model.profile.mouth;
            Vector3f p = m.transformPosition(new Vector3f(mouth.x / 16.0F, mouth.y / 16.0F, mouth.z / 16.0F));
            double x = Mth.lerp((double)partialTick, entity.xo, entity.getX());
            double y = Mth.lerp((double)partialTick, entity.yo, entity.getY());
            double z = Mth.lerp((double)partialTick, entity.zo, entity.getZ());
            entity.clientMouth = new Vec3(x + (double)p.x, y + (double)p.y, z + (double)p.z);
            entity.clientMouthTick = entity.tickCount;
        }
    }
}
