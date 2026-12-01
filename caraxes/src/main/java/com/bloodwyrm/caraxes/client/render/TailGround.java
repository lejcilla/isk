package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Keeps the long tail on top of the terrain instead of sinking into the ground: each segment is pitched up
 * just enough for its end to rest on the surface below it, starting at the root so every segment accounts
 * for the ones before it. Segments the animation already holds above the ground are left alone, so the tail
 * drapes over slopes and steps and lifts back into the animated pose when the ground falls away.
 * Plants without collision (grass, flowers) are ignored. Client side only, a few block lookups per frame.
 */
public final class TailGround {
   private static final String[] TAIL = new String[]{"Tail", "Tail2", "Tail3", "Tail4", "Tail5"};
   /** End of each segment in model px: the next joint, and the tip for the last one. */
   private static final float[][] END = new float[][]{
      {0.0F, 34.46F, 85.1F}, {0.0F, 34.46F, 123.1F}, {0.0F, 35.2F, 167.1F}, {0.0F, 34.15F, 209.9F}, {0.0F, 35.15F, 249.7F}
   };
   /** Half the thickness of each segment in model px, kept clear of the ground. */
   private static final float[] RADIUS = new float[]{5.0F, 4.0F, 3.0F, 2.5F, 2.0F};
   private static final float MAX_LIFT = 70.0F;
   private static final float RAISE_SECONDS = 0.05F;
   private static final float SETTLE_SECONDS = 0.3F;

   private TailGround() {
   }

   public static void apply(CaraxesEntity entity, BedrockModel model, float partialTick) {
      ModelBone root = model.bone(TAIL[0]);
      if (root != null) {
         Level level = entity.level();
         double ex = Mth.lerp((double)partialTick, entity.xo, entity.getX());
         double ey = Mth.lerp((double)partialTick, entity.yo, entity.getY());
         double ez = Mth.lerp((double)partialTick, entity.zo, entity.getZ());
         double now = ((double)entity.tickCount + (double)partialTick) / 20.0;
         float dt = entity.clientTailTime < 0.0 ? 1.0F : (float)Math.max(0.0, Math.min(0.25, now - entity.clientTailTime));
         entity.clientTailTime = now;
         float[] lift = entity.clientTailLift;
         Matrix4f parent = ModelSpace.entityToModel(entity, partialTick);
         ModelSpace.applyChain(parent, root.parent);
         MutableBlockPos pos = new MutableBlockPos();
         Vector3f joint = new Vector3f();
         Vector3f end = new Vector3f();
         Matrix4f m = new Matrix4f();

         for (int i = 0; i < TAIL.length; i++) {
            ModelBone b = model.bone(TAIL[i]);
            if (b == null) {
               break;
            }

            float animRotX = b.rotX;
            b.rotX = animRotX - (float)Math.toRadians((double)lift[i]);
            m.set(parent);
            ModelSpace.applyBone(m, b);
            m.transformPosition(b.pivotX / 16.0F, b.pivotY / 16.0F, b.pivotZ / 16.0F, joint);
            m.transformPosition(END[i][0] / 16.0F, END[i][1] / 16.0F, END[i][2] / 16.0F, end);
            double endY = ey + (double)end.y;
            double ground = surface(level, ex + (double)end.x, endY, ez + (double)end.z, pos);
            float target = 0.0F;
            if (!Double.isNaN(ground)) {
               double clearance = (double)(RADIUS[i] * CaraxesRenderer.MODEL_SCALE / 16.0F);
               double need = ground + clearance - endY;
               double dx = (double)(end.x - joint.x);
               double dz = (double)(end.z - joint.z);
               double h = Math.max(0.05, Math.sqrt(dx * dx + dz * dz));
               double dy = (double)(end.y - joint.y);
               float extra = (float)Math.toDegrees(Math.atan2(dy + need, h) - Math.atan2(dy, h));
               target = Mth.clamp(lift[i] + extra, 0.0F, MAX_LIFT);
            }

            float tau = target > lift[i] ? RAISE_SECONDS : SETTLE_SECONDS;
            lift[i] += (target - lift[i]) * (1.0F - (float)Math.exp((double)(-dt / tau)));
            b.rotX = animRotX - (float)Math.toRadians((double)lift[i]);
            ModelSpace.applyBone(parent, b);
         }
      }
   }

   /**
    * Height of the walkable surface under (x, z) near y, or NaN if there is none within reach. Starts two
    * blocks above, skips anything solid overhead (a ceiling), then takes the first collision top below.
    */
   private static double surface(Level level, double x, double y, double z, MutableBlockPos pos) {
      int bx = Mth.floor(x);
      int bz = Mth.floor(z);
      int top = Mth.floor(y) + 2;
      boolean open = false;

      for (int by = top; by >= top - 7; by--) {
         pos.set(bx, by, bz);
         VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
         if (shape.isEmpty()) {
            open = true;
         } else if (open) {
            return (double)by + shape.max(Axis.Y);
         }
      }

      return open ? Double.NaN : (double)(top + 1);
   }
}
