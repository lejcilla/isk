package com.bloodwyrm.caraxes.client.model;

import net.minecraft.core.Direction;

public final class ModelCube {
   public final float pivotX;
   public final float pivotY;
   public final float pivotZ;
   public final float rotX;
   public final float rotY;
   public final float rotZ;
   public final float sizeX;
   public final float sizeY;
   public final float sizeZ;
   public final ModelCube.Quad[] quads;
   /** Set per frame by the animator to skip drawing this cube (e.g. the eyes while asleep). */
   public boolean hidden;

   ModelCube(float pivotX, float pivotY, float pivotZ, float rotX, float rotY, float rotZ, float sizeX, float sizeY, float sizeZ, ModelCube.Quad[] quads) {
      this.pivotX = pivotX;
      this.pivotY = pivotY;
      this.pivotZ = pivotZ;
      this.rotX = rotX;
      this.rotY = rotY;
      this.rotZ = rotZ;
      this.sizeX = sizeX;
      this.sizeY = sizeY;
      this.sizeZ = sizeZ;
      this.quads = quads;
   }

   public boolean hasRotation() {
      return this.rotX != 0.0F || this.rotY != 0.0F || this.rotZ != 0.0F;
   }

   public boolean isFlat(Direction dir) {
      return switch (dir.getAxis()) {
         case X -> this.sizeX == 0.0F;
         case Y -> this.sizeY == 0.0F;
         case Z -> this.sizeZ == 0.0F;
         default -> throw new IncompatibleClassChangeError();
      };
   }

   public static final class Quad {
      public final float[] x = new float[4];
      public final float[] y = new float[4];
      public final float[] z = new float[4];
      public final float[] u = new float[4];
      public final float[] v = new float[4];
      public final float nx;
      public final float ny;
      public final float nz;
      public final Direction direction;

      Quad(float nx, float ny, float nz, Direction direction) {
         this.nx = nx;
         this.ny = ny;
         this.nz = nz;
         this.direction = direction;
      }
   }
}
