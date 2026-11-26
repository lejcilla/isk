package com.antinatural.entity;

import com.antinatural.item.SkillItem;
import net.minecraft.world.entity.player.Player;

/** A rideable creature with abilities the rider can trigger (keybinds or skill items). */
public interface AbilityMount {
    void useSkill(Player rider, SkillItem.Skill skill);
}
