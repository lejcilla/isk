package patchtest;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Throwaway in-game checks for the patch (not shipped). */
@Mod("patchtest")
public class PatchTest {
    private ServerLevel level;
    private int t = -1;
    private CaraxesEntity a1, a2, w1, w2, c, d, e, f;
    private Pig pig;
    private Entity fsDragon;
    private CaraxesEntity fsMate;
    private FakePlayer fake;
    private float eHealth;
    private boolean overlapSeen;
    private double w2StartX;
    private final List<String> results = new ArrayList<>();

    public PatchTest() {
        MinecraftForge.EVENT_BUS.addListener(this::started);
        MinecraftForge.EVENT_BUS.addListener(this::tick);
    }

    private void started(ServerStartedEvent ev) {
        level = ev.getServer().overworld();
        t = 0;
    }

    private CaraxesEntity spawn(double x, double z) {
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("caraxes:caraxes"));
        Entity en = type.create(level);
        en.moveTo(x, -60, z, 0, 0);
        ((CaraxesEntity)en).finalizeSpawn(level, level.getCurrentDifficultyAt(en.blockPosition()), MobSpawnType.COMMAND, null, null);
        level.addFreshEntity(en);
        return (CaraxesEntity)en;
    }

    private void log(String s) {
        results.add(s);
        System.out.println("[PATCHTEST] " + s);
    }

    private void tick(TickEvent.ServerTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END || t < 0) {
            return;
        }
        t++;
        if (t == 40) {
            a1 = spawn(0.5, 0.5);
            a2 = spawn(1.5, 0.5);
            w1 = spawn(40.5, 0.5);
            w2 = spawn(50.5, 0.5);
            w2StartX = w2.getX();
            c = spawn(0.5, 40.5);
            d = spawn(-40.5, 0.5);
            e = spawn(-40.5, 18.5);
            f = spawn(0.5, -40.5);
            pig = EntityType.PIG.create(level);
            pig.moveTo(0.5, -60, -60.5, 0, 0);
            pig.setNoAi(true);
            level.addFreshEntity(pig);
            log("spawned, width=" + a1.getBbWidth() + " overlap at start=" + a1.getBoundingBox().intersects(a2.getBoundingBox()));
            fake = FakePlayerFactory.getMinecraft(level);
            fake.moveTo(0.5, -60, 34.5, 0, 0);
        }
        if (t == 41) {
            Entity fs = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("titans_fs:vhagar_hotd")).create(level);
            fs.moveTo(80.5, -60, 80.5, 0, 0);
            level.addFreshEntity(fs);
            fsDragon = fs;
            fsMate = spawn(82.5, 80.5);
            log("fs dragon spawned stage=" + ((com.titans_fs.dragons.DragonEntity)fs).getStage() + " width=" + fs.getBbWidth() + " overlap=" + fs.getBoundingBox().intersects(fsMate.getBoundingBox()));
        }
        if (t == 45 || t == 50 || t == 60 || t == 80 || t == 120) {
            log("t=" + t + " pair dist=" + String.format("%.2f", a1.distanceTo(a2)) + " y1=" + String.format("%.2f", a1.getY()) + " y2=" + String.format("%.2f", a2.getY())
                + " overlap=" + a1.getBoundingBox().deflate(0.05).intersects(a2.getBoundingBox().deflate(0.05))
                + " | fs pair dist=" + String.format("%.2f", fsDragon.distanceTo(fsMate)) + " overlap=" + fsDragon.getBoundingBox().deflate(0.05).intersects(fsMate.getBoundingBox().deflate(0.05)));
        }
        if (t > 40 && t < 400 && w1.isAlive()) {
            // walk w1 into w2 by hand
            w1.getNavigation().stop();
            w1.move(MoverType.SELF, new Vec3(0.3, 0, 0));
            if (w1.getBoundingBox().deflate(0.05).intersects(w2.getBoundingBox().deflate(0.05))) {
                overlapSeen = true;
            }
        }
        if (t == 60) {
            c.hurt(level.damageSources().playerAttack(fake), 4.0F);
            eHealth = e.getHealth();
            d.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, e.position());
            d.setYBodyRot(d.getYHeadRot());
            d.breatheFire(100, e);
            f.breatheFire(100, pig);
        }
        if (t >= 60 && t <= 160 && t % 10 == 0) {
            com.bloodwyrm.caraxes.entity.FireBreath.Jet j = com.bloodwyrm.caraxes.entity.FireBreath.jet(d, 1.0F, null);
            log("t=" + t + " d asleep=" + d.isAsleep() + " breathing=" + d.isBreathingFire() + " fireTicks=" + d.fireTicks + " aiFireTicks=" + d.aiFireTicks
                + " d-e dist=" + String.format("%.1f", d.distanceTo(e)) + " jet hits=" + (j.entity() == null ? "-" : j.entity().getType().toShortString()) + " len=" + String.format("%.1f", j.length())
                + " e hp=" + e.getHealth() + " d act=" + d.mind().activity());
        }
        if (t == 62) {
            log("wild dragon hit by player -> target=" + (c.getTarget() == fake) + " activity=" + c.mind().activity());
        }
        if (t == 200) {
            log("wild dragon 140 ticks later -> target=" + (c.getTarget() == fake) + " activity=" + c.mind().activity());
            log("dragon fire on dragon -> e health " + eHealth + " -> " + e.getHealth() + ", e targets d=" + (e.getTarget() == d)
                + " e activity=" + e.mind().activity() + " d breathing=" + d.isBreathingFire());
        }
        if (t == 300) {
            log("overlapping pair after 260 ticks: still overlapping=" + a1.getBoundingBox().deflate(0.05).intersects(a2.getBoundingBox().deflate(0.05))
                + " dist=" + String.format("%.2f", a1.distanceTo(a2)));
            int fire = 0;
            BlockPos center = pig.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(center.offset(-40, -3, -40), center.offset(40, 6, 40))) {
                if (level.getBlockState(p).getBlock() instanceof BaseFireBlock) {
                    fire++;
                }
            }
            int fire2 = 0;
            BlockPos c2 = e.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(c2.offset(-40, -3, -40), c2.offset(40, 6, 40))) {
                if (level.getBlockState(p).getBlock() instanceof BaseFireBlock) {
                    fire2++;
                }
            }
            log("fire blocks near the pig target=" + fire + ", near the dragon target=" + fire2 + ", pig alive=" + pig.isAlive());
        }
        if (t == 400) {
            log("walk-into test: w1 overlapped w2 at any time=" + overlapSeen + ", w2 pushed by " + String.format("%.2f", w2.getX() - w2StartX)
                + " blocks, w1 x=" + String.format("%.2f", w1.getX()));
            log("DONE");
            level.getServer().halt(false);
        }
    }
}
