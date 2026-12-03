package com.bloodwyrm.caraxes.client.anim;

import java.util.HashMap;
import java.util.Map;

public final class AnimContext implements Molang.Context {
    public double animTime;
    public double lifeTime;
    public double targetXRotation;
    public double targetYRotation;
    public double verticalSpeed;
    public double yawSpeed;
    public double groundSpeed;
    public double modifiedDistanceMoved;
    private final Map<String, Double> variables = new HashMap<>();

    public void setVariable(String name, double value) {
        this.variables.put(name, value);
    }

    @Override
    public double get(String name) {
        return switch (name) {
            case "query.anim_time" -> this.animTime;
            case "query.life_time" -> this.lifeTime;
            case "query.target_x_rotation" -> this.targetXRotation;
            case "query.target_y_rotation" -> this.targetYRotation;
            case "query.vertical_speed" -> this.verticalSpeed;
            case "query.yaw_speed" -> this.yawSpeed;
            case "query.ground_speed" -> this.groundSpeed;
            case "query.modified_distance_moved" -> this.modifiedDistanceMoved;
            default -> this.variables.getOrDefault(name, 0.0);
        };
    }
}
