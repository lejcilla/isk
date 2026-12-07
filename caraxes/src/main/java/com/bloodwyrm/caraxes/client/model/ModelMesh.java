package com.bloodwyrm.caraxes.client.model;

/**
 * A free mesh on a bone (a Bedrock {@code poly_mesh}): smooth shapes such as horns that boxes can only stair-step.
 * Every corner carries its own normal, so the game's lighting blends smoothly across the faces. Positions are in
 * render units (blocks, x mirrored like the cubes'), UVs are fractions of the texture. Each face is four corner
 * indices into the vertex arrays (a triangle repeats its last corner).
 */
public final class ModelMesh {
    public final float[] x;
    public final float[] y;
    public final float[] z;
    public final float[] nx;
    public final float[] ny;
    public final float[] nz;
    public final float[] u;
    public final float[] v;
    public final int[] faces;
    public boolean hidden;

    ModelMesh(float[] x, float[] y, float[] z, float[] nx, float[] ny, float[] nz, float[] u, float[] v, int[] faces) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.u = u;
        this.v = v;
        this.faces = faces;
    }

    public int faceCount() {
        return this.faces.length / 4;
    }
}
