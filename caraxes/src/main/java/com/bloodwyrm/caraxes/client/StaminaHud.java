package com.bloodwyrm.caraxes.client;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
    modid = "caraxes",
    bus = Bus.MOD,
    value = {Dist.CLIENT}
)
public final class StaminaHud {
    private static final int WIDTH = 182;
    private static final int HEIGHT = 5;

    private StaminaHud() {
    }

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.EXPERIENCE_BAR.id(), "dragon_stamina", StaminaHud::render);
        MinecraftForge.EVENT_BUS.addListener(StaminaHud::hideExperienceBar);
    }

    private static CaraxesEntity riddenDragon() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getVehicle() instanceof CaraxesEntity dragon ? dragon : null;
    }

    private static void hideExperienceBar(Pre event) {
        if (event.getOverlay().id().equals(VanillaGuiOverlay.EXPERIENCE_BAR.id()) && riddenDragon() != null) {
            event.setCanceled(true);
        }
    }

    private static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        CaraxesEntity dragon = riddenDragon();
        if (dragon != null && !mc.options.hideGui && mc.gameMode != null && (mc.gameMode.canHurtPlayer() || mc.player.isCreative())) {
            float frac = Mth.clamp(dragon.getStamina() / 100.0F, 0.0F, 1.0F);
            boolean exhausted = dragon.isExhausted();
            int x = screenWidth / 2 - 91;
            int y = screenHeight - 32 + 3;
            graphics.fill(x - 1, y - 1, x + 182 + 1, y + 5 + 1, -16777216);
            graphics.fill(x, y, x + 182, y + 5, -12965334);
            int color;
            if (exhausted) {
                boolean blink = mc.player.tickCount / 5 % 2 == 0;
                color = blink ? -3137504 : -8384496;
            } else if (frac > 0.5F) {
                color = -1531078;
            } else if (frac > 0.25F) {
                color = -2065882;
            } else {
                color = -3130850;
            }

            int filled = Math.round(182.0F * frac);
            graphics.fill(x, y, x + filled, y + 5, color);
            graphics.fill(x, y, x + filled, y + 1, 1090519039);
            int mark = x + Math.round(54.600002F);
            graphics.fill(mark, y - 1, mark + 1, y + 5 + 1, -1862270977);
            Font font = mc.font;
            Component label = Component.translatable("hud.caraxes.stamina", new Object[]{Math.round(frac * 100.0F)});
            int tx = screenWidth / 2 - font.width(label) / 2;
            int ty = screenHeight - 31 - 4;
            graphics.drawString(font, label, tx, ty, exhausted ? 16732240 : 16767392, true);
        }
    }
}
