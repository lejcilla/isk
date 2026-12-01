package com.bloodwyrm.caraxes.dev;

import com.bloodwyrm.caraxes.CaraxesMod;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.registry.ModEntities;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;

/**
 * Development-only movement tests (registered only when the JVM runs with -Dcaraxes.devtests=true, e.g. the
 * Gradle runServer task). Each test builds a small course next to spawn, lets Caraxes walk it (on his own AI, or
 * "driven" straight ahead like a rider holding W) and logs progress, so climbing and getting stuck can be
 * checked on a real server.
 */
public final class DevTests {
   private static final List<Run> RUNS = new ArrayList<>();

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

   private static net.minecraft.server.MinecraftServer server;
   private static final java.util.ArrayDeque<String[]> QUEUE = new java.util.ArrayDeque<>();
   private static int idle;

   /** Tests listed in -Dcaraxes.devtests.run=course:height:mode,... run on their own; the server stops after. */
   private static void onStarted(net.minecraftforge.event.server.ServerStartedEvent event) {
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
      d.register(Commands.literal("cxtest")
         .then(Commands.argument("course", StringArgumentType.word())
            .then(Commands.argument("height", IntegerArgumentType.integer(0, 8))
               .then(Commands.argument("mode", StringArgumentType.word())
                  .executes(c -> start(c.getSource(), StringArgumentType.getString(c, "course"), IntegerArgumentType.getInteger(c, "height"), StringArgumentType.getString(c, "mode")))))));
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

   private static int start(CommandSourceStack src, String course, int h, String mode) {
      ServerLevel level = src.getLevel();
      BlockPos spawn = level.getSharedSpawnPos();
      // each course gets its own patch of land far enough from the others
      int ox = spawn.getX() + 400 * (RUNS.size() + 1);
      int oz = spawn.getZ();
      int pad = mode.equals("wander") ? 120 : 0;
      for (int cx = (ox - 48 - pad) >> 4; cx <= (ox + 48 + pad) >> 4; cx++) {
         for (int cz = (oz - 32 - pad) >> 4; cz <= (oz + 120 + pad) >> 4; cz++) {
            level.setChunkForced(cx, cz, true);
            level.getChunk(cx, cz);
         }
      }

      int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING, ox, oz);
      Random rnd = new Random(1234 + h);
      fill(level, ox - 40, base, oz - 20, ox + 40, base + 20, oz + 110, Blocks.AIR.defaultBlockState());
      Vec3 goal = new Vec3(ox + 0.5, base, oz + 90.5);
      switch (course) {
         case "wall":
            // a plateau h blocks high starting 20 blocks ahead
            fill(level, ox - 40, base, oz + 20, ox + 40, base + h - 1, oz + 110, Blocks.STONE.defaultBlockState());
            goal = new Vec3(ox + 0.5, base + h, oz + 60.5);
            break;
         case "stairs":
            for (int i = 0; i < 6; i++) {
               fill(level, ox - 40, base, oz + 20 + i * 6, ox + 40, base + (i + 1) * h - 1, oz + 110, Blocks.STONE.defaultBlockState());
            }

            goal = new Vec3(ox + 0.5, base + 6 * h, oz + 80.5);
            break;
         case "down":
            fill(level, ox - 40, base, oz - 20, ox + 40, base + h - 1, oz + 30, Blocks.STONE.defaultBlockState());
            break;
         case "rough":
            // bumps 1..h high, pillars (tree trunks) and boulders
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
               int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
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
            // a single tree trunk right in his way, and a boulder slightly off-centre further on
            fill(level, ox, base, oz + 20, ox, base + 6, oz + 20, Blocks.OAK_LOG.defaultBlockState());
            fill(level, ox - 4, base, oz + 40, ox - 1, base + 4, oz + 43, Blocks.STONE.defaultBlockState());
            break;
         case "cliff":
            // a wall too high to climb: he has to find a way round (gap at x+30) or fly
            fill(level, ox - 40, base, oz + 30, ox + 40, base + h - 1, oz + 32, Blocks.STONE.defaultBlockState());
            fill(level, ox + 28, base, oz + 30, ox + 36, base + h - 1, oz + 32, Blocks.AIR.defaultBlockState());
            break;
         case "flat":
         default:
            break;
      }

      CaraxesEntity dragon = ModEntities.CARAXES.get().create(level);
      dragon.moveTo(ox + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING, ox, oz), oz + 0.5, 0.0F, 0.0F);
      dragon.setYBodyRot(0.0F);
      dragon.setYHeadRot(0.0F);
      dragon.debugNoWander = !mode.equals("wander") && !mode.equals("goal");
      level.addFreshEntity(dragon);
      Run r = new Run();
      r.name = course + " h=" + h + " " + mode;
      r.dragon = dragon;
      r.mode = mode;
      r.goal = goal;
      r.limit = mode.equals("wander") ? 2400 : 900;
      r.startY = dragon.getY();
      r.prevY = r.startY;
      r.last = dragon.position();
      RUNS.add(r);
      CaraxesMod.LOGGER.info("CXTEST start {} at {} goal {}", r.name, dragon.position(), goal);
      return 1;
   }

   private static void onTick(TickEvent.ServerTickEvent event) {
      if (event.phase == TickEvent.Phase.END && server != null) {
         // run queued tests a few at a time
         long running = RUNS.stream().filter(r -> !r.done).count();
         if (running < 4 && !QUEUE.isEmpty() && ++idle > 20) {
            idle = 0;
            String[] t = QUEUE.poll();
            start(server.createCommandSourceStack(), t[0], Integer.parseInt(t[1]), t[2]);
         }

         if (QUEUE.isEmpty() && running == 0 && !RUNS.isEmpty() && !System.getProperty("caraxes.devtests.run", "").isBlank()) {
            CaraxesMod.LOGGER.info("CXTEST ALL DONE");
            server.halt(false);
            server = null;
            return;
         }

         for (Run r : RUNS) {
            if (!r.done) {
               tick(r);
            }
         }
      }
   }

   private static void tick(Run r) {
      CaraxesEntity d = r.dragon;
      r.ticks++;
      if (!d.isAlive()) {
         r.done = true;
         CaraxesMod.LOGGER.info("CXTEST {} RESULT dead", r.name);
         return;
      }

      if (r.mode.equals("drive")) {
         d.debugDrive = r.ticks > 10;
         d.setYRot(0.0F);
      } else if (r.mode.equals("ai") && r.ticks % 40 == 1) {
         d.getNavigation().moveTo(r.goal.x, r.goal.y, r.goal.z, 1.1);
      } else if (r.mode.equals("goal") && r.ticks % 40 == 1 && !d.isFlying() && !d.isPreparingTakeoff() && d.getNavigation().isDone()) {
         d.goTo(r.goal, 1.1, true);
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
         CaraxesMod.LOGGER.info(
            "CXTEST {} t={} pos=({}, {}, {}) ground={} hcoll={} flying={} nav={} speed={}",
            r.name, r.ticks, f(d.getX()), f(d.getY()), f(d.getZ()), d.onGround(), d.horizontalCollision, d.isFlying(),
            d.getNavigation().isDone() ? "done" : "moving", f(moved)
         );
      }

      double dist = Math.sqrt(Math.pow(d.getX() - r.goal.x, 2) + Math.pow(d.getZ() - r.goal.z, 2));
      boolean reached = !r.mode.equals("wander") && (dist < 6.0 || (r.mode.equals("drive") && d.getZ() > r.goal.z - 10));
      // a flight only counts once he has landed
      reached &= !d.isFlying() && !d.isPreparingTakeoff();
      if (reached || r.ticks >= r.limit) {
         r.done = true;
         d.debugDrive = false;
         CaraxesMod.LOGGER.info(
            "CXTEST {} RESULT {} after {} ticks, climbedTo={} (start {}), maxStuck={} ticks, flying={}",
            r.name, reached ? "REACHED" : "NOT_REACHED", r.ticks, f(d.getY()), f(r.startY), r.maxStuck, d.isFlying()
         );
      }
   }

   private static String f(double v) {
      return String.format("%.2f", v);
   }

   private static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
      BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

      for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
         for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
               level.setBlock(p.set(x, y, z), state, 2);
            }
         }
      }
   }
}
