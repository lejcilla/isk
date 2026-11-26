package com.antinatural.item;

import com.antinatural.entity.Incubator;
import com.antinatural.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

public class IncubatorItem extends Item {
    public IncubatorItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        if (level instanceof ServerLevel server) {
            Incubator incubator = ModEntities.INCUBATOR.get().create(server);
            if (incubator == null) return InteractionResult.FAIL;
            Player player = ctx.getPlayer();
            float yaw = player != null ? Math.round((player.getYRot() + 180f) / 90f) * 90f : 0f;
            incubator.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
            incubator.setYHeadRot(yaw);
            incubator.setYBodyRot(yaw);
            if (!server.noCollision(incubator)) return InteractionResult.FAIL;
            server.addFreshEntity(incubator);
            level.gameEvent(player, GameEvent.ENTITY_PLACE, pos);
            if (player == null || !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
