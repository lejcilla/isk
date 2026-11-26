package com.antinatural.item;

import com.antinatural.entity.DragonEgg;
import com.antinatural.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Places a dragon egg owned by the player. Owned eggs hatch in fire, or by themselves once incubated. */
public class DragonEggItem extends Item {
    public static final String TAG_INCUBATED = "Incubated";
    private final int variant;

    public DragonEggItem(Properties props, int variant) {
        super(props);
        this.variant = variant;
    }

    public int getVariant() {
        return variant;
    }

    public static boolean isIncubated(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(TAG_INCUBATED);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return InteractionResult.FAIL;
        if (level instanceof ServerLevel server) {
            DragonEgg egg = ModEntities.ROBUST_DRAGON_EGG.get().create(server);
            if (egg == null) return InteractionResult.FAIL;
            Player player = ctx.getPlayer();
            egg.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player != null ? player.getYRot() + 180 : 0, 0);
            egg.setVariant(variant);
            egg.setIncubated(isIncubated(ctx.getItemInHand()));
            if (player != null) egg.setOwnerUUID(player.getUUID());
            server.addFreshEntity(egg);
            level.gameEvent(player, GameEvent.ENTITY_PLACE, pos);
            if (player == null || !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isIncubated(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(isIncubated(stack) ? "item.antinatural.dragon_egg.incubated" : "item.antinatural.dragon_egg.desc")
                .withStyle(ChatFormatting.GRAY));
    }
}
