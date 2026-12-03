package com.bloodwyrm.caraxes.client.model;

import com.bloodwyrm.caraxes.client.DragonProfile;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class BedrockModel {
    public DragonProfile profile = DragonProfile.CARAXES;
    public final String identifier;
    public final int textureWidth;
    public final int textureHeight;
    public final List<ModelBone> roots;
    public final List<ModelBone> allBones;
    private final Map<String, ModelBone> byName;

    BedrockModel(String identifier, int textureWidth, int textureHeight, List<ModelBone> roots, List<ModelBone> allBones, Map<String, ModelBone> byName) {
        this.identifier = identifier;
        this.textureWidth = textureWidth;
        this.textureHeight = textureHeight;
        this.roots = Collections.unmodifiableList(roots);
        this.allBones = Collections.unmodifiableList(allBones);
        this.byName = byName;
    }

    public ModelBone bone(String name) {
        return this.byName.get(name);
    }

    public int cubeCount() {
        int n = 0;

        for (ModelBone b : this.allBones) {
            n += b.cubes.size();
        }

        return n;
    }

    public void resetPose() {
        for (ModelBone b : this.allBones) {
            b.resetPose();
        }
    }
}
