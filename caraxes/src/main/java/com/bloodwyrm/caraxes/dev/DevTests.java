package com.bloodwyrm.caraxes.dev;

import com.bloodwyrm.caraxes.CaraxesMod;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.registry.ModEntities;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;

public final class DevTests {
    private static final List<DevTests.Run> RUNS = new ArrayList<>();
    private static MinecraftServer server;
    private static final ArrayDeque<String[]> QUEUE = new ArrayDeque<>();
    private static int idle;

    private DevTests() {
    }

    public static void init() {
        if (Boolean.getBoolean("caraxes.devtests")) {
            MinecraftForge.EVENT_BUS.addListener(DevTests::onCommands);
            MinecraftForge.EVENT_BUS.addListener(DevTests::onTick);
            MinecraftForge.EVENT_BUS.addListener(DevTests::onStarted);
            CaraxesMod.LOGGER.info("CXTEST dev tests enabled");
        }
    }

    private static void onStarted(ServerStartedEvent event) {
        server = event.getServer();
        String list = System.getProperty("caraxes.devtests.run", "");

        for (String t : list.split(",")) {
            if (!t.isBlank()) {
                QUEUE.add(t.trim().split(":"));
            }
        }
    }

    private static void onCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(
            (LiteralArgumentBuilder)Commands.literal("cxtest")
                .then(
                    Commands.argument("course", StringArgumentType.word())
                        .then(
                            Commands.argument("height", IntegerArgumentType.integer(0, 8))
                                .then(
                                    Commands.argument("mode", StringArgumentType.word())
                                        .executes(
                                            c -> start(
                                                    (CommandSourceStack)c.getSource(),
                                                    StringArgumentType.getString(c, "course"),
                                                    IntegerArgumentType.getInteger(c, "height"),
                                                    StringArgumentType.getString(c, "mode")
                                                )
                                        )
                                )
                        )
                )
        );
    }

    private static int scenarios;

    private static int start(CommandSourceStack src, String course, int h, String mode) {
        ServerLevel level = src.getLevel();
        if (course.startsWith("ai_")) {
            // behaviour scenarios: ai_<name>:0:ai
            AiScenarios.start(level, RUNS.size() + scenarios++, course.substring(3));
            return 1;
        }

        BlockPos spawn = level.getSharedSpawnPos();
        int ox = spawn.getX() + 400 * (RUNS.size() + 1);
        int oz = spawn.getZ();
        int pad = mode.equals("wander") ? 120 : 0;

        for (int cx = ox - 48 - pad >> 4; cx <= ox + 48 + pad >> 4; cx++) {
            for (int cz = oz - 32 - pad >> 4; cz <= oz + 120 + pad >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }

        int base = level.getHeight(Types.MOTION_BLOCKING, ox, oz);
        Random rnd = new Random((long)(1234 + h));
        fill(level, ox - 40, base, oz - 20, ox + 40, base + 20, oz + 110, Blocks.AIR.defaultBlockState());
        Vec3 goal = new Vec3((double)ox + 0.5, (double)base, (double)oz + 90.5);
        switch (course) {
            case "wall":
                fill(level, ox - 40, base, oz + 20, ox + 40, base + h - 1, oz + 110, Blocks.STONE.defaultBlockState());
                goal = new Vec3((double)ox + 0.5, (double)(base + h), (double)oz + 60.5);
                break;
            case "stairs":
                for (int i = 0; i < 6; i++) {
                    fill(level, ox - 40, base, oz + 20 + i * 6, ox + 40, base + (i + 1) * h - 1, oz + 110, Blocks.STONE.defaultBlockState());
                }

                goal = new Vec3((double)ox + 0.5, (double)(base + 6 * h), (double)oz + 80.5);
                break;
            case "down":
                fill(level, ox - 40, base, oz - 20, ox + 40, base + h - 1, oz + 30, Blocks.STONE.defaultBlockState());
                break;
            case "rough":
                for (int i = 0; i < 70; i++) {
                    int x = ox - 30 + rnd.nextInt(60);
                    int z = oz + 8 + rnd.nextInt(90);
                    int w = 2 + rnd.nextInt(6);
                    int bh = 1 + rnd.nextInt(Math.max(1, h));
                    fill(level, x, base, z, x + w, base + bh - 1, z + w, Blocks.STONE.defaultBlockState());
                }

                for (int i = 0; i < 25; i++) {
                    int x = ox - 30 + rnd.nextInt(60);
                    int z = oz + 8 + rnd.nextInt(90);
                    int top = level.getHeight(Types.MOTION_BLOCKING, x, z);
                    fill(level, x, top, z, x, top + 5, z, Blocks.OAK_LOG.defaultBlockState());
                    fill(level, x - 2, top + 4, z - 2, x + 2, top + 6, z + 2, Blocks.OAK_LEAVES.defaultBlockState());
                    fill(level, x, top, z, x, top + 5, z, Blocks.OAK_LOG.defaultBlockState());
                }

                fill(level, ox - 2, base, oz + 88, ox + 3, base + 8, oz + 93, Blocks.AIR.defaultBlockState());
                break;
            case "forest":
                for (int x = ox - 36; x <= ox + 36; x += 5) {
                    for (int z = oz + 10; z <= oz + 84; z += 5) {
                        int tx = x + rnd.nextInt(3);
                        int tz = z + rnd.nextInt(3);
                        int th = 4 + rnd.nextInt(3);
                        fill(level, tx - 2, base + th - 1, tz - 2, tx + 2, base + th + 1, tz + 2, Blocks.OAK_LEAVES.defaultBlockState());
                        fill(level, tx, base, tz, tx, base + th, tz, Blocks.OAK_LOG.defaultBlockState());
                    }
                }

                fill(level, ox - 3, base, oz + 86, ox + 4, base + 8, oz + 94, Blocks.AIR.defaultBlockState());
                break;
            case "trunk":
                fill(level, ox, base, oz + 20, ox, base + 6, oz + 20, Blocks.OAK_LOG.defaultBlockState());
                fill(level, ox - 4, base, oz + 40, ox - 1, base + 4, oz + 43, Blocks.STONE.defaultBlockState());
                break;
            case "cliff":
                fill(level, ox - 40, base, oz + 30, ox + 40, base + h - 1, oz + 32, Blocks.STONE.defaultBlockState());
                fill(level, ox + 28, base, oz + 30, ox + 36, base + h - 1, oz + 32, Blocks.AIR.defaultBlockState());
            case "flat":
        }

        // -Dcaraxes.devtests.entity=caraxes:vhagar runs the courses with another dragon type
        EntityType<?> type = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES
            .getValue(new net.minecraft.resources.ResourceLocation(System.getProperty("caraxes.devtests.entity", "caraxes:caraxes")));
        CaraxesEntity dragon = (CaraxesEntity)(type != null && type != EntityType.PIG ? type : (EntityType)ModEntities.CARAXES.get()).create(level);
        dragon.moveTo((double)ox + 0.5, (double)level.getHeight(Types.MOTION_BLOCKING, ox, oz), (double)oz + 0.5, 0.0F, 0.0F);
        dragon.setYBodyRot(0.0F);
        dragon.setYHeadRot(0.0F);
        dragon.debugNoWander = !mode.equals("wander");
        level.addFreshEntity(dragon);
        DevTests.Run r = new DevTests.Run();
        r.name = course + " h=" + h + " " + mode;
        r.dragon = dragon;
        r.mode = mode;
        r.goal = goal;
        r.limit = mode.equals("wander") ? 2400 : 900;
        r.startY = dragon.getY();
        r.prevY = r.startY;
        r.last = dragon.position();
        RUNS.add(r);
        CaraxesMod.LOGGER.info("CXTEST start {} ({}) at {} goal {}", new Object[]{r.name, EntityType.getKey(dragon.getType()), dragon.position(), goal});
        return 1;
    }

    private static void onTick(ServerTickEvent event) {
        if (event.phase == Phase.END && server != null) {
            long running = RUNS.stream().filter(rx -> !rx.done).count() + AiScenarios.running();
            if (running < 4L && !QUEUE.isEmpty() && ++idle > 20) {
                idle = 0;
                String[] t = QUEUE.poll();
                start(server.createCommandSourceStack(), t[0], Integer.parseInt(t[1]), t[2]);
                running = RUNS.stream().filter(rx -> !rx.done).count() + AiScenarios.running();
            }

            if (QUEUE.isEmpty() && running == 0L && (!RUNS.isEmpty() || AiScenarios.any()) && !System.getProperty("caraxes.devtests.run", "").isBlank()) {
                CaraxesMod.LOGGER.info("CXTEST ALL DONE");
                server.halt(false);
                server = null;
                return;
            }

            for (DevTests.Run r : RUNS) {
                if (!r.done) {
                    tick(r);
                }
            }

            AiScenarios.tickAll();
        }
    }

    private static void tick(DevTests.Run r) {
        CaraxesEntity d = r.dragon;
        r.ticks++;
        if (!d.isAlive()) {
            r.done = true;
            CaraxesMod.LOGGER.info("CXTEST {} RESULT dead", r.name);
        } else {
            if (r.mode.equals("drive")) {
                d.debugDrive = r.ticks > 10;
                d.setYRot(0.0F);
            } else if (r.mode.equals("ai") && r.ticks % 40 == 1) {
                d.getNavigation().moveTo(r.goal.x, r.goal.y, r.goal.z, 1.1);
            } else if (r.mode.equals("goal") && r.ticks % 40 == 1 && !d.isFlying() && !d.isPreparingTakeoff() && d.getNavigation().isDone()) {
                d.travelTo(r.goal, 1.1, CaraxesEntity.Urgency.NORMAL);
            }

            if (d.getY() > r.prevY + 0.5) {
                r.climbs++;
            }

            r.prevY = d.getY();
            if (r.ticks % 20 == 0) {
                double moved = d.position().distanceTo(r.last);
                r.stuck = moved < 0.5 && !d.isPreparingTakeoff() ? r.stuck + 20 : 0;
                r.maxStuck = Math.max(r.maxStuck, r.stuck);
                r.last = d.position();
                CaraxesMod.LOGGER
                    .info(
                        "CXTEST {} t={} pos=({}, {}, {}) ground={} hcoll={} flying={} nav={} speed={}",
                        new Object[]{
                            r.name,
                            r.ticks,
                            f(d.getX()),
                            f(d.getY()),
                            f(d.getZ()),
                            d.onGround(),
                            d.horizontalCollision,
                            d.isFlying(),
                            d.getNavigation().isDone() ? "done" : "moving",
                            f(moved)
                        }
                    );
            }

            double dist = Math.sqrt(Math.pow(d.getX() - r.goal.x, 2.0) + Math.pow(d.getZ() - r.goal.z, 2.0));
            boolean reached = !r.mode.equals("wander") && (dist < 6.0 || r.mode.equals("drive") && d.getZ() > r.goal.z - 10.0);
            reached &= !d.isFlying() && !d.isPreparingTakeoff();
            if (reached || r.ticks >= r.limit) {
                r.done = true;
                d.debugDrive = false;
                CaraxesMod.LOGGER
                    .info(
                        "CXTEST {} RESULT {} after {} ticks, climbedTo={} (start {}), maxStuck={} ticks, flying={}",
                        new Object[]{r.name, reached ? "REACHED" : "NOT_REACHED", r.ticks, f(d.getY()), f(r.startY), r.maxStuck, d.isFlying()}
                    );
            }
        }
    }

    private static String f(double v) {
        return String.format("%.2f", v);
    }

    private static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        MutableBlockPos p = new MutableBlockPos();

        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                    level.setBlock(p.set(x, y, z), state, 2);
                }
            }
        }
    }

    static final class Run {
        String name;
        CaraxesEntity dragon;
        String mode;
        Vec3 goal;
        int ticks;
        int limit;
        int stuck;
        int maxStuck;
        Vec3 last;
        double startY;
        int climbs;
        double prevY;
        boolean done;
    }
}
