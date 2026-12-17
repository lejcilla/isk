package patchtest;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.entity.DragonClash;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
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
    private CaraxesEntity side1, side2, w1, w2, c, fly, block;
    private FakePlayer fake, walker;
    private boolean walkOverlap;
    private int walkOverlapTicks;
    private boolean chaseFlew;
    private int chaseFireTicks;
    private double chaseMin = 1e9;
    private int chaseBites, snaps, snapAt = -100;
    private boolean wasSnap;
    private float lastHp = 1000;
    private int takeoffAt = -1;
    private double flyY0;
    private final List<String> results = new ArrayList<>();

    public PatchTest() {
        MinecraftForge.EVENT_BUS.addListener(this::started);
        MinecraftForge.EVENT_BUS.addListener(this::tick);
    }

    private void started(ServerStartedEvent ev) {
        level = ev.getServer().overworld();
        level.setDayTime(1000);
        t = 0;
    }

    private CaraxesEntity spawn(String id, double x, double z, float yaw) {
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(id));
        Entity en = type.create(level);
        en.moveTo(x, -60, z, yaw, 0);
        ((CaraxesEntity)en).finalizeSpawn(level, level.getCurrentDifficultyAt(en.blockPosition()), MobSpawnType.COMMAND, null, null);
        ((CaraxesEntity)en).setYBodyRot(yaw);
        ((CaraxesEntity)en).setYHeadRot(yaw);
        level.addFreshEntity(en);
        return (CaraxesEntity)en;
    }

    private void log(String s) {
        results.add(s);
        System.out.println("[PATCHTEST] " + s);
    }

    private static String f(double d) {
        return String.format("%.2f", d);
    }

    private void tick(TickEvent.ServerTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END || t < 0) {
            return;
        }
        t++;
        if (t == 40) {
            // two dragons side by side, facing the same way, wings overlapping
            side1 = spawn("caraxes:caraxes", 0.5, 0.5, 0);
            side2 = spawn("caraxes:caraxes", 5.0, 0.5, 0);
            // head-on walk
            w1 = spawn("caraxes:caraxes", 60.5, 0.5, -90);   // facing +x
            w2 = spawn("caraxes:caraxes", 100.5, 0.5, 0);
            for (int cz = 2; cz < 20; cz++) for (int cx = -2; cx <= 1; cx++) level.setChunkForced(cx, cz, true);
            c = spawn("caraxes:caraxes", 0.5, 80.5, 0);
            fly = spawn("caraxes:caraxes", -80.5, 0.5, 0);
            block = spawn("caraxes:caraxes", 0.5, -80.5, 0);
            block.setNoAi(true);
            AABB[] b = side1.partBoxes();
            log("parts=" + side1.getParts().length + " first part id=" + side1.getParts()[0].getId() + " dragon id=" + side1.getId()
                + " lookup=" + (level.getEntityOrPart(side1.getParts()[3].getId()) == side1.getParts()[3]));
            AABB u = b[0];
            for (AABB x : b) {
                u = u.minmax(x);
            }
            log("caraxes ground body size: " + f(u.getXsize()) + " x " + f(u.getYsize()) + " x " + f(u.getZsize()) + " (hitbox " + f(side1.getBbWidth()) + ")");
            log("side by side at start: parts overlap=" + DragonClash.overlapsOthers(side1, DragonClash.boxesOf(side1)));
            fake = FakePlayerFactory.getMinecraft(level);
            fake.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            fake.moveTo(0.5, -60, 60.5, 0, 0);
            fake.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
            fake.setHealth(1000);
            walker = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "walker"));
            walker.moveTo(-6.5, -60, -80.5, 0, 0);
        }
        if (t > 40 && t < 400) {
            // walk w1 into w2 by hand
            w1.getNavigation().stop();
            w1.move(MoverType.SELF, new Vec3(0.3, 0, 0));
            if (DragonClash.overlapsOthers(w1, DragonClash.boxesOf(w1))) {
                walkOverlap = true;
                walkOverlapTicks++;
            }
        }
        if (t > 40 && t < 100) {
            // a player walks at the side of a dragon standing still: stops at its body, cannot push it
            walker.move(MoverType.SELF, new Vec3(0.2, 0, 0));
        }
        if (t == 100) {
            AABB[] bb = block.partBoxes();
            StringBuilder sb = new StringBuilder("block onGround=" + block.onGround() + " flying=" + block.isFlying() + " spread=" + block.spreadWings() + " y=" + f(block.getY()) + " parts:");
            for (int i = 0; i < bb.length; i++) {
                sb.append(" ").append(i).append("[x ").append(f(bb[i].minX)).append("..").append(f(bb[i].maxX)).append(" y ").append(f(bb[i].minY + 60)).append("..").append(f(bb[i].maxY + 60)).append(" z ").append(f(bb[i].minZ + 80.5)).append("..").append(f(bb[i].maxZ + 80.5)).append("]");
            }
            log(sb.toString());
            log("walker y=" + f(walker.getY()) + " z=" + f(walker.getZ()) + " hcoll=" + walker.horizontalCollision);
            log("player walking into a dragon's side stopped at x=" + f(walker.getX()) + " (dragon x=" + f(block.getX()) + ", torso edge " + f(block.partBoxes()[0].minX)
                + "), dragon moved " + f(block.position().distanceTo(new Vec3(0.5, -60, -80.5))));
        }
        if (t == 60) {
            c.hurt(level.damageSources().playerAttack(fake), 4.0F);
            fly.startAiFlight(new Vec3(-80.5, -60, 120.5));
        }
        if (fly != null && takeoffAt < 0 && t > 60 && fly.isFlying()) {
            takeoffAt = t - 60;
            flyY0 = fly.getY();
        }
        if (takeoffAt > 0 && t == 60 + takeoffAt + 40) {
            log("takeoff: in the air after " + takeoffAt + " ticks, climbed " + f(fly.getY() - flyY0) + " blocks in the next 2 s");
        }
        if (t > 62 && t < 460) {
            // the player runs away (sprint speed)
            fake.setPos(fake.getX(), fake.getY(), fake.getZ() + 0.28);
            fake.xo = fake.getX();
            fake.zo = fake.getZ() - 0.28;
            if (c.isFlying()) {
                chaseFlew = true;
            }
            if (c.isBreathingFire()) {
                chaseFireTicks++;
            }
            if (c.getAction() == com.bloodwyrm.caraxes.entity.ai.DragonAction.SNAP && !wasSnap) { snapAt = t; snaps++; }
            wasSnap = c.getAction() == com.bloodwyrm.caraxes.entity.ai.DragonAction.SNAP;
            if (t == snapAt + 8) {
                double fd = Math.hypot(fake.getX() - c.getX(), fake.getZ() - c.getZ());
                if (fd <= c.biteReach(fake) * 1.1) chaseBites++;
            }
            if (t > 200) {
                chaseMin = Math.min(chaseMin, c.distanceTo(fake));
            }
        }
        if (t >= 70 && t <= 460 && t % 20 == 0) {
            log("  c t=" + t + " dist=" + f(c.distanceTo(fake)) + " v=" + f(Math.sqrt((c.getX() - c.xo) * (c.getX() - c.xo) + (c.getZ() - c.zo) * (c.getZ() - c.zo)))
                + " nav=" + c.getNavigation().isInProgress() + " fire=" + c.isBreathingFire() + " act=" + c.mind().activity() + " action=" + c.getAction()
                + " zza=" + f(c.zza) + " speed=" + f(c.getSpeed()) + " yaw=" + f(c.getYRot()) + " ground=" + c.onGround() + " asleep=" + c.isAsleep());
        }
        if (t == 140 || t == 260 || t == 380) {
            log("chase t=" + t + " dist=" + f(c.distanceTo(fake)) + " flying=" + c.isFlying() + " target=" + (c.getTarget() == fake));
        }
        if (t == 300) {
            log("side by side after 260 ticks: parts overlap=" + DragonClash.overlapsOthers(side1, DragonClash.boxesOf(side1)) + " dist=" + f(side1.distanceTo(side2)));
        }
        if (t == 460) {
            log("chase: ever flew=" + chaseFlew + ", ticks breathing fire=" + chaseFireTicks + ", closest after 7 s=" + f(chaseMin) + " snaps=" + snaps + " in reach when the jaws close=" + chaseBites);
            log("walk-into: parts overlapped=" + walkOverlap + " (" + walkOverlapTicks + " ticks), w2 moved " + f(w2.position().distanceTo(new Vec3(100.5, -60, 0.5))) + ", w1 x=" + f(w1.getX()));
            log("DONE");
            level.getServer().halt(false);
        }
    }
}
