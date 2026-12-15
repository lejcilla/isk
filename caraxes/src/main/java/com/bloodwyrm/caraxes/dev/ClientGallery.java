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
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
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
 * Dev only ({@code -Dcaraxes.gallery=true}, never set in normal play): films every dragon in turn (cruising flight,
 * breathing fire from the air, walking) as numbered screenshots {@code screenshots/g_<dragon>_<clip>_<n>.png}, then
 * quits.
 */
@EventBusSubscriber(modid = "caraxes", bus = Bus.FORGE, value = {Dist.CLIENT})
public final class ClientGallery {
    private static final boolean ENABLED = Boolean.getBoolean("caraxes.gallery");
    private static final List<String> ALL = List.of(
        "caraxes", "syrax", "drogon", "rhaegal", "viserion", "dreamfyre", "meleys", "vhagar",
        "arrax", "seasmoke", "vermax", "sunfyre", "moondancer", "tessarion", "vermithor", "silverwing", "sheepstealer",
        "grey_ghost", "cannibal", "tyraxes", "morning", "stormcloud", "shrykos", "morghul", "balerion", "meraxes"
    );
    private static final List<String> DRAGONS = System.getProperty("caraxes.gallery.only", "").isEmpty()
        ? ALL : List.of(System.getProperty("caraxes.gallery.only").split(","));
    /** Extra camera distance for the biggest models, whose wings reach far beyond their hitbox. */
    private static final double FAR = Double.parseDouble(System.getProperty("caraxes.gallery.far", "0"));
    private static final int PERIOD = 270;
    private static boolean created;
    private static int t = -1;
    private static Vec3 origin;
    private static Vec3 camPos;
    private static float camYaw;
    private static float camPitch;
    private static double s;
    private static CaraxesEntity dragon;
    private static Mob cow;

    private ClientGallery() {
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
            LevelSettings settings = new LevelSettings("cxgallery", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("cxgallery" + System.currentTimeMillis(), settings, new WorldOptions(77L, false, false),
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
            mc.options.renderDistance().set(16);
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
        int i = (t - 40) / PERIOD;
        int r = (t - 40) % PERIOD;
        if (i >= DRAGONS.size()) {
            if (r == 10) {
                mc.stop();
            }
            return;
        }
        String id = DRAGONS.get(i);
        if (r == 0) {
            EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("caraxes", id));
            EntityType<?> base = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("caraxes", "caraxes"));
            s = Math.max(0.45, type.getWidth() / base.getWidth());
            s *= Math.pow(s, FAR);
            CaraxesMod.LOGGER.info("CXGAL {} scale {}", id, s);
        }

        // cruise: flying past at a steady speed, filmed from alongside and a little above
        double cruiseY = 26.0 * Math.max(1.0, s);
        double v = 0.9 * Math.sqrt(s);
        if (r == 0) {
            spawn(id, new Vec3(origin.x, origin.y + cruiseY, origin.z - 40.0), true);
        }
        if (r >= 0 && r <= 110) {
            double z = origin.z - 40.0 + v * r;
            if (r > 0) {
                move(new Vec3(origin.x, origin.y + cruiseY, z), false);
            }
            camPos = new Vec3(origin.x + 58.0 * s, origin.y + cruiseY + 9.0 * s, z - 3.0 * s);
            camYaw = 90.0F;
            camPitch = 8.0F;
        }
        if (r >= 70 && r < 110 && r % 2 == 0) {
            shot(id, "fly", (r - 70) / 2);
        }
        if (r == 112) {
            clear();
        }

        // fire: hovering, breathing down at a cow on the ground ahead
        double hoverY = 10.0 + 9.0 * s;
        if (r == 114) {
            spawn(id, new Vec3(origin.x, origin.y + hoverY, origin.z), true);
            double ahead = 20.0 * s + 8.0;
            server(level -> {
                Mob c = EntityType.COW.create(level);
                c.moveTo(origin.x, origin.y, origin.z + ahead, 180.0F, 0.0F);
                c.setNoAi(true);
                c.setInvulnerable(true);
                level.addFreshEntity(c);
                cow = c;
            });
            Vec3 mid = new Vec3(origin.x, origin.y + hoverY * 0.5, origin.z + ahead * 0.55);
            camPos = mid.add(48.0 * s + 6.0, 4.0 + 4.0 * s, -2.0);
            look(mid);
        }
        if (r == 130) {
            server(level -> {
                if (dragon != null) {
                    dragon.breatheFire(90, cow);
                }
            });
        }
        if (r >= 130 + 12 && r < 130 + 12 + 48 && (r - 142) % 4 == 0) {
            shot(id, "fire", (r - 142) / 4);
        }
        if (r == 200) {
            clear();
        }

        // walk: on the ground, filmed from alongside at head height
        double w = 0.2 * Math.sqrt(s);
        if (r == 202) {
            spawn(id, new Vec3(origin.x, origin.y, origin.z - 8.0 * s), false);
        }
        if (r > 202 && r <= 265) {
            double z = origin.z - 8.0 * s + w * (r - 202);
            move(new Vec3(origin.x, origin.y, z), true);
            Vec3 c = new Vec3(origin.x, origin.y + 3.0 * s, z + 2.0 * s);
            camPos = c.add(36.0 * s, 4.0 * s, 0.0);
            look(c);
        }
        if (r >= 226 && r < 266 && r % 2 == 0) {
            shot(id, "walk", (r - 226) / 2);
        }
        if (r == 267) {
            clear();
        }
    }

    private static void look(Vec3 at) {
        Vec3 to = at.subtract(camPos);
        camYaw = (float)Math.toDegrees(Math.atan2(-to.x, to.z));
        camPitch = (float)Math.toDegrees(-Math.atan2(to.y, to.horizontalDistance()));
    }

    private static void shot(String id, String clip, int n) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, String.format("g_%s_%s_%02d.png", id, clip, n), mc.getMainRenderTarget(), msg -> {});
    }

    private static void spawn(String id, Vec3 at, boolean flying) {
        server(level -> {
            EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("caraxes", id));
            Entity e = type.create(level);
            if (!(e instanceof CaraxesEntity d)) {
                return;
            }
            d.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            d.setYBodyRot(0.0F);
            d.setYHeadRot(0.0F);
            d.setNoAi(true);
            if (flying) {
                d.setNoGravity(true);
                d.setFlying(true);
            }
            level.addFreshEntity(d);
            dragon = d;
        });
    }

    private static void move(Vec3 to, boolean ground) {
        server(level -> {
            if (dragon != null) {
                dragon.moveTo(to.x, to.y, to.z, 0.0F, 0.0F);
                dragon.setYBodyRot(0.0F);
                dragon.setYHeadRot(0.0F);
                if (ground) {
                    dragon.setOnGround(true);
                }
            }
        });
    }

    private static void clear() {
        Vec3 o = origin;
        server(level -> {
            dragon = null;
            cow = null;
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
