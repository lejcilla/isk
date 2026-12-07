package com.bloodwyrm.caraxes.client.model;

import java.util.ArrayList;
import java.util.List;

public final class ModelBone {
    public final String name;
    public final ModelBone parent;
    public final List<ModelBone> children = new ArrayList<>();
    public final List<ModelCube> cubes = new ArrayList<>();
    /** Free meshes (Bedrock poly_mesh), drawn after the cubes; usually none. */
    public final List<ModelMesh> meshes = new ArrayList<>();
    public int index;
    public final float pivotX;
    public final float pivotY;
    public final float pivotZ;
    public final float restRotX;
    public final float restRotY;
    public final float restRotZ;
    public float rotX;
    public float rotY;
    public float rotZ;
    public float posX;
    public float posY;
    public float posZ;
    public float scaleX = 1.0F;
    public float scaleY = 1.0F;
    public float scaleZ = 1.0F;
    public boolean hidden;

    ModelBone(String name, ModelBone parent, float pivotX, float pivotY, float pivotZ, float restRotX, float restRotY, float restRotZ) {
        this.name = name;
        this.parent = parent;
        this.pivotX = pivotX;
        this.pivotY = pivotY;
        this.pivotZ = pivotZ;
        this.restRotX = restRotX;
        this.restRotY = restRotY;
        this.restRotZ = restRotZ;
        this.resetPose();
    }

    public void resetPose() {
        this.rotX = this.restRotX;
        this.rotY = this.restRotY;
        this.rotZ = this.restRotZ;
        this.posX = this.posY = this.posZ = 0.0F;
        this.scaleX = this.scaleY = this.scaleZ = 1.0F;
        this.hidden = false;
    }

    public void setHiddenRecursive(boolean value) {
        this.hidden = value;

        for (ModelBone c : this.children) {
            c.setHiddenRecursive(value);
        }
    }
}
