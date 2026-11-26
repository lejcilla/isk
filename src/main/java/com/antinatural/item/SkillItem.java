package com.antinatural.item;

import com.antinatural.entity.AbilityMount;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Bedrock add-on swapped these into the rider's hotbar. Here they are plain items that trigger
 * the matching ability when used while riding; the same abilities are bound to keys (R / V by default).
 */
public class SkillItem extends Item {
    public enum Skill { NONE, PRIMARY, SECONDARY, DRACARYS, ROAR, WALK, GALLOP, CRAM, KICK, HORN_CHARGE, HORN_ATTACK }

    private final Skill skill;

    public SkillItem(Properties props, Skill skill) {
        super(props);
        this.skill = skill;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (skill != Skill.NONE && player.getVehicle() instanceof AbilityMount mount) {
            if (!level.isClientSide) mount.useSkill(player, skill);
            player.getCooldowns().addCooldown(this, 20);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.antinatural.skill.desc").withStyle(ChatFormatting.GRAY));
    }
}
