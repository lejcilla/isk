package com.bloodwyrm.caraxes.dev;

import com.bloodwyrm.caraxes.CaraxesMod;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.List;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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
 * Dev only ({@code -Dcaraxes.watershots=true}, never set in normal play): floods a wide pool in a flat world and films
 * dragons over it (hovering low, skimming fast, hovering higher, a big dragon, a view from straight above) as numbered
 * screenshots {@code screenshots/w_<scene>_<n>.png}, to check the wing wind on water. Then quits.
 */
@EventBusSubscriber(modid = "caraxes", bus = Bus.FORGE, value = {Dist.CLIENT})
public final class ClientWaterShots {
    private static final boolean ENABLED = Boolean.getBoolean("caraxes.watershots");
    private static final int PERIOD = 150;
    /** Scene: name, dragon, height of its feet over the water, speed (blocks per tick, along +z), camera view. */
    private record Scene(String name, String dragon, double height, double speed, String view) {
    }

    private static final List<Scene> SCENES = List.of(
        new Scene("hover", "caraxes", 4.0, 0.0, "side"),
        new Scene("top", "caraxes", 4.0, 0.0, "top"),
        new Scene("skim", "caraxes", 2.0, 1.3, "chase"),
        new Scene("cruise", "caraxes", 7.0, 1.0, "chase"),
        new Scene("high", "caraxes", 12.0, 0.0, "side"),
        new Scene("vhagar", "vhagar", 7.0, 0.0, "side")
    );
    private static final List<String> ONLY = List.of(System.getProperty("caraxes.watershots.only", "").split(","));
    private static boolean created;
    private static int t = -1;
    private static Vec3 origin;
    private static double surface;
    private static Vec3 camPos;
    private static float camYaw;
    private static float camPitch;
    private static CaraxesEntity dragon;

    private ClientWaterShots() {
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
            LevelSettings settings = new LevelSettings("cxwater", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("cxwater" + System.currentTimeMillis(), settings, new WorldOptions(77L, false, false),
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
            // the flat world's grass is the block under the player: dig the pool two blocks deep from there
            int top = BlockPos.containing(origin).getY() - 1;
            surface = top + 8.0 / 9.0;
            mc.options.hideGui = true;
            mc.options.renderDistance().set(12);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            Vec3 o = origin;
            server(level -> {
                level.setDayTime(6000L);
                level.setWeatherParameters(6000, 0, false, false);
                BlockState water = Blocks.WATER.defaultBlockState();
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                for (int x = -70; x <= 70; x++) {
                    for (int z = -60; z <= 200; z++) {
                        for (int y = top - 1; y <= top; y++) {
                            level.setBlock(pos.set(Mth.floor(o.x) + x, y, Mth.floor(o.z) + z), water, 2 | 16);
                        }
                    }
                }
                // a small island, to check the ripples stay off land
                for (int x = 6; x <= 10; x++) {
                    for (int z = -4; z <= 2; z++) {
                        level.setBlock(pos.set(Mth.floor(o.x) + x, top, Mth.floor(o.z) + z), Blocks.GRASS_BLOCK.defaultBlockState(), 2 | 16);
                    }
                }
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
        if (t < 60) {
            return;
        }
        List<Scene> scenes = ONLY.get(0).isEmpty() ? SCENES : SCENES.stream().filter(s -> ONLY.contains(s.name())).toList();
        int i = (t - 60) / PERIOD;
        int r = (t - 60) % PERIOD;
        if (i >= scenes.size()) {
            if (r == 10) {
                mc.stop();
            }
            return;
        }
        Scene sc = scenes.get(i);
        double y = surface + sc.height();
        double z0 = sc.speed() > 0.0 ? -40.0 : 0.0;
        Vec3 at = new Vec3(origin.x, y, origin.z + z0 + sc.speed() * r);
        if (r == 0) {
            spawn(sc.dragon(), at);
            CaraxesMod.LOGGER.info("CXWATER scene {}", sc.name());
        } else if (r < PERIOD - 4) {
            move(at);
        }
        double s = sc.dragon().equals("vhagar") ? 1.6 : 1.0;
        Vec3 water = new Vec3(at.x, surface, at.z);
        switch (sc.view()) {
            case "top" -> {
                camPos = water.add(0.0, 42.0, -0.5);
                camYaw = 0.0F;
                camPitch = 90.0F;
            }
            case "chase" -> {
                camPos = water.add(26.0, 16.0 + sc.height(), -30.0);
                look(water.add(0.0, 0.0, 6.0));
            }
            default -> {
                camPos = water.add(34.0 * s, 14.0 * s + sc.height() * 0.5, -24.0 * s);
                look(water.add(0.0, sc.height() * 0.3, 0.0));
            }
        }
        if (r >= 50 && r < 140 && r % 6 == 0) {
            shot(sc.name(), (r - 50) / 6);
        }
        if (r == PERIOD - 2) {
            clear();
        }
    }

    private static void look(Vec3 target) {
        Vec3 to = target.subtract(camPos);
        camYaw = (float)Math.toDegrees(Math.atan2(-to.x, to.z));
        camPitch = (float)Math.toDegrees(-Math.atan2(to.y, to.horizontalDistance()));
    }

    private static void shot(String scene, int n) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, String.format("w_%s_%02d.png", scene, n), mc.getMainRenderTarget(), msg -> {});
    }

    private static void spawn(String id, Vec3 at) {
        server(level -> {
            EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("caraxes", id));
            Entity e = type == null ? null : type.create(level);
            if (!(e instanceof CaraxesEntity d)) {
                return;
            }
            d.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            d.setYBodyRot(0.0F);
            d.setYHeadRot(0.0F);
            d.setNoAi(true);
            d.setNoGravity(true);
            d.setFlying(true);
            level.addFreshEntity(d);
            dragon = d;
        });
    }

    private static void move(Vec3 to) {
        server(level -> {
            if (dragon != null) {
                dragon.moveTo(to.x, to.y, to.z, 0.0F, 0.0F);
                dragon.setYBodyRot(0.0F);
                dragon.setYHeadRot(0.0F);
            }
        });
    }

    private static void clear() {
        Vec3 o = origin;
        server(level -> {
            dragon = null;
            for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(BlockPos.containing(o)).inflate(260.0), e -> !(e instanceof ServerPlayer))) {
                e.discard();
            }
        });
    }

    private static void server(Consumer<ServerLevel> job) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> job.accept(server.overworld()));
    }
}
