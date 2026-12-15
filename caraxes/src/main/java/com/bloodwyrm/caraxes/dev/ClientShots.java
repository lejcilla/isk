package com.bloodwyrm.caraxes.dev;

import com.bloodwyrm.caraxes.CaraxesMod;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.registry.ModEntities;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

/**
 * Dev only ({@code -Dcaraxes.shots=true}, never set in normal play): creates a flat creative world, stages a few
 * fire-breathing scenes and saves screenshots of them to {@code screenshots/}, then quits.
 */
@EventBusSubscriber(modid = "caraxes", bus = Bus.FORGE, value = {Dist.CLIENT})
public final class ClientShots {
    private static final boolean ENABLED = Boolean.getBoolean("caraxes.shots");
    private static boolean created;
    private static int t = -1;
    private static Vec3 origin;
    private static Vec3 camPos;
    private static float camYaw;
    private static float camPitch;
    // server-side scene entities (touched only on the server thread)
    private static CaraxesEntity dragon;
    private static Mob cow;

    private ClientShots() {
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
            LevelSettings settings = new LevelSettings(
                "cxshots", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT
            );
            mc.createWorldOpenFlows().createFreshLevel(
                "cxshots" + System.currentTimeMillis(),
                settings,
                new WorldOptions(1234L, false, false),
                ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions()
            );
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
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            server(level -> {
                level.setDayTime(6000L);
                level.setWeatherParameters(6000, 0, false, false);
            });
        }

        if (camPos != null && !player.isPassenger()) {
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

        // scene 1: on the ground, breathing at a cow 22 blocks ahead; seen from the side
        if (t == 20) {
            stage(0.0, 22.0, 0.0);
            look(34.0, 9.0, 13.0, 4.0);
        }
        if (t == 60) {
            breathe(120);
        }
        shot(60, new int[]{10, 17, 22, 30, 45, 70}, "ground");
        if (t == 190) {
            clear();
        }

        // scene 2: hovering 16 up, breathing down at a cow 20 blocks ahead
        if (t == 200) {
            stage(16.0, 20.0, 0.0);
            look(36.0, 12.0, 12.0, 6.0);
        }
        if (t == 240) {
            breathe(120);
        }
        shot(240, new int[]{17, 24, 35, 60}, "air");
        if (t == 370) {
            clear();
        }

        // scene 3: the same from behind the dragon, the way a rider sees it
        if (t == 380) {
            stage(0.0, 24.0, 8.0);
            look(6.0, 14.0, -22.0, 10.0);
        }
        if (t == 420) {
            breathe(120);
        }
        shot(420, new int[]{20, 40}, "behind");
        if (t == 540) {
            clear();
        }

        // scene 4: cruising past at 18 blocks a second, filmed from alongside: the wingbeat and the body heave
        if (t == 560) {
            Vec3 o = origin;
            server(level -> {
                CaraxesEntity d = ModEntities.CARAXES.get().create(level);
                d.moveTo(o.x, o.y + 20.0, o.z - 40.0, 0.0F, 0.0F);
                d.setYBodyRot(0.0F);
                d.setYHeadRot(0.0F);
                d.setNoAi(true);
                d.setNoGravity(true);
                d.setFlying(true);
                level.addFreshEntity(d);
                dragon = d;
            });
        }
        if (t > 560 && t <= 700) {
            double z = -40.0 + 0.9 * (double)(t - 560);
            server(level -> {
                if (dragon != null) {
                    dragon.moveTo(dragon.getX(), dragon.getY(), origin.z + z, 0.0F, 0.0F);
                    dragon.setYBodyRot(0.0F);
                    dragon.setYHeadRot(0.0F);
                }
            });
            camPos = origin.add(58.0, 30.0, z - 4.0);
            camYaw = 90.0F;
            camPitch = 9.0F;
        }
        if (t >= 640 && t <= 680 && t % 2 == 0) {
            Screenshot.grab(mc.gameDirectory, "cx_cruise_" + (t - 640) + ".png", mc.getMainRenderTarget(), msg -> {});
        }
        if (t == 705) {
            clear();
        }

        if (t == 720) {
            mc.stop();
        }
    }

    private static void shot(int start, int[] fireTicks, String name) {
        for (int f : fireTicks) {
            if (t == start + f) {
                Minecraft mc = Minecraft.getInstance();
                Screenshot.grab(mc.gameDirectory, "cx_" + name + "_" + f + ".png", mc.getMainRenderTarget(), msg -> {});
                CaraxesMod.LOGGER.info("CXSHOT {} {}", name, f);
            }
        }
    }

    /** Camera: {@code dx, dy, dz} from the dragon, looking at a point {@code aheadZ} in front of it. */
    private static void look(double dx, double dy, double dz, double aheadZ) {
        Vec3 d = origin.add(0.0, 0.0, 10.0);
        camPos = d.add(dx, dy, dz);
        Vec3 at = d.add(0.0, 3.0, aheadZ + 6.0);
        Vec3 to = at.subtract(camPos);
        camYaw = (float)Math.toDegrees(Math.atan2(-to.x, to.z));
        camPitch = (float)Math.toDegrees(-Math.atan2(to.y, to.horizontalDistance()));
    }

    private static void stage(double up, double cowZ, double cowX) {
        Vec3 o = origin;
        server(level -> {
            BlockPos ground = level.getHeightmapPos(Types.MOTION_BLOCKING, BlockPos.containing(o.x, o.y, o.z + 10.0));
            CaraxesEntity d = ModEntities.CARAXES.get().create(level);
            d.moveTo(o.x, ground.getY() + up, o.z + 10.0, 0.0F, 0.0F);
            d.setYBodyRot(0.0F);
            d.setYHeadRot(0.0F);
            d.setNoAi(true);
            if (up > 0.0) {
                d.setNoGravity(true);
                d.setFlying(true);
            }
            level.addFreshEntity(d);
            Mob c = EntityType.COW.create(level);
            c.moveTo(o.x + cowX, ground.getY(), o.z + 10.0 + cowZ, 180.0F, 0.0F);
            c.setNoAi(true);
            c.setInvulnerable(true);
            level.addFreshEntity(c);
            dragon = d;
            cow = c;
        });
    }

    private static void breathe(int ticks) {
        server(level -> {
            if (dragon != null) {
                dragon.breatheFire(ticks, cow);
            }
        });
    }

    private static void clear() {
        Vec3 o = origin;
        server(level -> {
            if (dragon != null) {
                dragon.discard();
            }
            if (cow != null) {
                cow.discard();
            }
            dragon = null;
            cow = null;
            BlockPos c = BlockPos.containing(o.x, o.y, o.z + 30.0);
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-24, -4, -24), c.offset(24, 6, 24))) {
                if (level.getBlockState(p).is(Blocks.FIRE)) {
                    level.removeBlock(p, false);
                }
            }
            for (Entity e : level.getEntitiesOfClass(Entity.class, new net.minecraft.world.phys.AABB(c).inflate(40.0), e -> !(e instanceof ServerPlayer))) {
                e.discard();
            }
        });
    }

    private static void server(Consumer<ServerLevel> job) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> job.accept(server.overworld()));
    }
}
