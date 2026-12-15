package com.bloodwyrm.caraxes.dev;

import com.bloodwyrm.caraxes.CaraxesMod;
import com.bloodwyrm.caraxes.client.CaraxesKeys;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Dev only ({@code -Dcaraxes.rideshots=true}, never set in normal play): checks the rider controls through the real
 * key bindings. A dragon roars on its own (filmed close up), then the player mounts one, holds W + Space (hard
 * wingbeats, fast flight), lets go of Space (normal cruise), taps R (a roar) and holds R (fire). Speeds and states go
 * to the log as {@code CXRIDE ...}; screenshots to {@code screenshots/r_<clip>_<n>.png}. Then it quits.
 */
@EventBusSubscriber(modid = "caraxes", bus = Bus.FORGE, value = {Dist.CLIENT})
public final class ClientRideShots {
    private static final boolean ENABLED = Boolean.getBoolean("caraxes.rideshots");
    private static final String ID = System.getProperty("caraxes.rideshots.dragon", "caraxes");
    private static boolean created;
    private static int t = -1;
    private static Vec3 origin;
    private static Vec3 camPos;
    private static float camYaw;
    private static float camPitch;
    private static CaraxesEntity dragon;
    private static Vec3 lastPos;

    private ClientRideShots() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent event) {
        if (!ENABLED || event.phase != Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (mc.screen instanceof AccessibilityOnboardingScreen) {
            mc.options.onboardAccessibility = false;
            mc.setScreen(new TitleScreen(true));
            return;
        }
        if (mc.level != null && mc.screen instanceof PauseScreen) {
            mc.setScreen(null);
        }
        if (!created && mc.level == null && mc.screen instanceof TitleScreen) {
            created = true;
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            LevelSettings settings = new LevelSettings("cxride", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("cxride" + System.currentTimeMillis(), settings, new WorldOptions(77L, false, false),
                ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.screen != null) {
            return;
        }

        t++;
        if (t == 0) {
            origin = player.position();
            mc.options.hideGui = true;
            mc.options.renderDistance().set(12);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            server(level -> {
                level.setDayTime(6000L);
                level.setWeatherParameters(6000, 0, false, false);
            });
        }
        if (camPos != null) {
            player.getAbilities().flying = true;
            player.setDeltaMovement(Vec3.ZERO);
            player.setPos(camPos.x, camPos.y, camPos.z);
            player.setYRot(camYaw);
            player.setXRot(camPitch);
            player.yRotO = camYaw;
            player.xRotO = camPitch;
            player.setYHeadRot(camYaw);
            player.yHeadRotO = camYaw;
        }
        if (t < 40) {
            return;
        }
        int r = t - 40;

        // 1. a roar on its own, filmed from in front and to one side of its head
        if (r == 0) {
            spawn(new Vec3(origin.x, origin.y, origin.z), false, null);
            Vec3 head = origin.add(0.0, 5.0, 8.0);
            camPos = head.add(16.0, 3.0, 16.0);
            look(head);
        }
        if (r == 20) {
            server(level -> dragon.roar());
        }
        if (r >= 20 && r <= 74 && (r - 20) % 3 == 0) {
            shot("roar", (r - 20) / 3);
        }
        if (r == 78) {
            clear();
            camPos = null;
        }

        // 2. ride it
        if (r == 82) {
            player.getAbilities().flying = false;
            ServerPlayer sp = mc.getSingleplayerServer().getPlayerList().getPlayer(player.getUUID());
            spawn(new Vec3(origin.x, origin.y, origin.z), false, sp);
        }
        if (r >= 84 && r < 440) {
            player.setYRot(0.0F);
            player.setXRot(r < 330 ? 0.0F : 10.0F);
        }
        if (r == 90) {
            press(mc.options.keyUp, true);
            press(mc.options.keyJump, true);
        }
        if (r >= 90 && r % 10 == 0) {
            report(mc, r);
        }
        if (r >= 180 && r < 240 && r % 4 == 0) {
            shot("power", (r - 180) / 4);
        }
        if (r == 240) {
            press(mc.options.keyJump, false);
        }
        if (r >= 280 && r < 320 && r % 4 == 0) {
            shot("cruise", (r - 280) / 4);
        }
        // a tap of R: a roar
        if (r == 330) {
            press(CaraxesKeys.FIRE, true);
        }
        if (r == 332) {
            press(CaraxesKeys.FIRE, false);
        }
        if (r >= 332 && r < 380 && r % 4 == 0) {
            shot("rideroar", (r - 332) / 4);
        }
        // holding R: fire, and no roar when it is let go
        if (r == 385) {
            press(CaraxesKeys.FIRE, true);
        }
        if (r == 387 || r == 410 || r == 430 || r == 440) {
            report(mc, r);
        }
        if (r == 425) {
            press(CaraxesKeys.FIRE, false);
        }
        if (r >= 395 && r < 425 && r % 5 == 0) {
            shot("fire", (r - 395) / 5);
        }
        if (r == 450) {
            press(mc.options.keyUp, false);
        }
        if (r == 460) {
            mc.stop();
        }
    }

    private static void report(Minecraft mc, int r) {
        Entity v = mc.player.getVehicle();
        if (!(v instanceof CaraxesEntity d)) {
            CaraxesMod.LOGGER.info("CXRIDE r={} not riding", r);
            return;
        }
        Vec3 p = d.position();
        double speed = lastPos == null ? 0.0 : p.subtract(lastPos).horizontalDistance() * 2.0; // over 10 ticks
        double climb = lastPos == null ? 0.0 : (p.y - lastPos.y) * 2.0;
        lastPos = p;
        CaraxesEntity sd = dragon;
        CaraxesMod.LOGGER.info(
            "CXRIDE r={} flying={} power(client)={} power(server)={} speed={} b/s climb={} b/s action={} fire={} stamina={}",
            r, d.isFlying(), d.isPowerFlying(), sd != null && sd.isPowerFlying(), String.format("%.1f", speed), String.format("%.1f", climb),
            sd == null ? "?" : sd.getAction(), sd != null && sd.isBreathingFire(), String.format("%.0f", d.getStamina())
        );
    }

    private static void press(KeyMapping key, boolean down) {
        key.setDown(down);
    }

    private static void look(Vec3 at) {
        Vec3 to = at.subtract(camPos);
        camYaw = (float)Math.toDegrees(Math.atan2(-to.x, to.z));
        camPitch = (float)Math.toDegrees(-Math.atan2(to.y, to.horizontalDistance()));
    }

    private static void shot(String clip, int n) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, String.format("r_%s_%s_%02d.png", ID, clip, n), mc.getMainRenderTarget(), msg -> {});
    }

    private static void spawn(Vec3 at, boolean flying, ServerPlayer rider) {
        server(level -> {
            EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("caraxes", ID));
            Entity e = type.create(level);
            if (!(e instanceof CaraxesEntity d)) {
                return;
            }
            d.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            d.setYBodyRot(0.0F);
            d.setYHeadRot(0.0F);
            if (rider == null) {
                d.setNoAi(true);
            }
            if (flying) {
                d.setNoGravity(true);
                d.setFlying(true);
            }
            level.addFreshEntity(d);
            dragon = d;
            if (rider != null) {
                d.setOwnerUUID(rider.getUUID());
                rider.startRiding(d, true);
            }
        });
    }

    private static void clear() {
        Vec3 o = origin;
        server(level -> {
            dragon = null;
            for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(BlockPos.containing(o)).inflate(160.0), e -> !(e instanceof ServerPlayer))) {
                e.discard();
            }
        });
    }

    private static void server(Consumer<ServerLevel> job) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> job.accept(server.overworld()));
    }
}
