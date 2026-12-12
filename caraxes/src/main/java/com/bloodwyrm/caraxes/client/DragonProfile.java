package com.bloodwyrm.caraxes.client;

import com.bloodwyrm.caraxes.DragonSizes;
import com.bloodwyrm.caraxes.client.anim.SheepstealerRig;
import com.bloodwyrm.caraxes.client.anim.SunfyreRig;
import com.bloodwyrm.caraxes.client.render.CannibalWings;
import com.bloodwyrm.caraxes.client.render.SheepstealerWings;
import com.bloodwyrm.caraxes.client.render.SunfyreWings;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

public final class DragonProfile {
    /** Sunfyre's bones that carry his glow texture (a faint golden shine over the whole hide, the blue eyes). */
    private static final String[] SUNFYRE_GLOW_BONES = sunfyreGlowBones();
    public static final DragonProfile CARAXES = new DragonProfile("caraxes", "caraxes_original", "caraxes_original", "caraxes_wing_membrane")
        .scale(1.0F, 1.0F)
        .shadow(2.5F)
        .wing(128.0F, 35.75F, -34.0F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 43.0F, 29.0F, 8.5F, 41.0F, 27.0F)
        .head(31.0F, -114.0F, 35.0F, -119.5F)
        .seat(42.75F, 2.0F)
        .flank(8.78F, 39.0F, 20.6F)
        .tail(new float[][]{{34.46F, 85.1F}, {34.46F, 123.1F}, {35.2F, 167.1F}, {34.15F, 209.9F}, {35.15F, 249.7F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F)
        .eyes(DragonProfile.Eyes.LIDS);
    public static final DragonProfile SYRAX = new DragonProfile("syrax", "syrax", "syrax", "syrax_wing_membrane")
        .scale(0.65F, 0.65F)
        .shadow(1.625F)
        .wing(128.0F, 35.75F, -31.94F, 127.0F, 35.75F, -48.0F)
        .legs(8.0F, -0.54F, 31.0F, 17.0F, 9.0F, 31.0F, 17.0F)
        .head(31.38F, -69.67F, 34.65F, -75.1F)
        .seat(43.5F, -2.6F)
        .flank(8.2F, 39.0F, 16.56F)
        .tail(new float[][]{{34.46F, 68.1F}, {34.46F, 98.1F}, {34.46F, 141.1F}, {34.46F, 179.85F}, {35.45F, 208.9F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F)
        .eyes(DragonProfile.Eyes.OVERLAY)
        .tuckLegs();
    public static final DragonProfile DROGON = drogonFamily("drogon");
    public static final DragonProfile RHAEGAL = drogonFamily("rhaegal");
    public static final DragonProfile VISERION = drogonFamily("viserion");
    public static final DragonProfile DREAMFYRE = drogonFamily("dreamfyre");
    public static final DragonProfile MELEYS = new DragonProfile("meleys", "meleys", "meleys", "meleys_wing_membrane")
        .scale(0.5F, 0.833F)
        .shadow(2.3F)
        .wing(150.34F, 55.7F, -68.8F, 144.28F, 56.7F, -86.9F)
        .legs(9.0F, 0.0F, 26.9F, 8.4F, 9.0F, 26.9F, 8.4F)
        .head(47.1F, -166.3F, 54.46F, -172.64F)
        .seat(67.5F, -57.84F)
        .flank(9.8F, 63.44F, -32.9F)
        .tail(new float[][]{{56.0F, 61.0F}, {56.0F, 139.0F}, {56.0F, 225.0F}, {56.0F, 252.5F}, {56.0F, 282.0F}}, 7.8F, 4.3F, 2.1F, 1.8F, 1.5F)
        .eyes(DragonProfile.Eyes.OPEN_CLOSED)
        .tuckLegs();
    public static final DragonProfile VHAGAR = new DragonProfile("vhagar", "vhagar", "vhagar", "vhagar_wing_membrane")
        .scale(1.0F, 2.6F)
        .shadow(5.0F)
        .wing(262.0F, 130.0F, -160.0F, 252.0F, 125.0F, -216.0F)
        .legs(28.0F, 0.0F, 40.0F, -14.0F, 28.0F, 40.0F, -14.0F)
        .head(52.0F, -360.0F, 80.0F, -376.0F)   // chin: front-bottom corner of the deep lower-jaw box, her lowest point
        .seat(162.2F, -118.0F)
        .flank(24.0F, 138.0F, -52.0F)
        .tail(new float[][]{{118.0F, 100.0F}, {106.0F, 195.0F}, {94.0F, 290.0F}, {92.0F, 352.0F}, {90.0F, 420.0F}}, 28.0F, 22.0F, 14.0F, 9.0F, 6.0F)
        .eyes(DragonProfile.Eyes.OPEN_CLOSED)
        .tuckLegs()
        .flight(0.6F, 1.12F, 1.6F, 1.0F)
        .rig(com.bloodwyrm.caraxes.client.anim.VhagarRig::apply);
    public static final DragonProfile ARRAX = hotd("arrax", 0.7F, 1.69F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(31.85F, -76.34F, 35.12F, -81.79F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    public static final DragonProfile SEASMOKE = hotd("seasmoke", 1.05F, 2.6F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(28.38F, -72.67F, 33.65F, -78.12F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    public static final DragonProfile VERMAX = hotd("vermax", 0.78F, 1.95F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(31.85F, -76.34F, 35.12F, -81.79F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    /** Golden, rose-pink wings with glowing golden veins (sunfyre_build.py); legs hanging down in flight. */
    public static final DragonProfile SUNFYRE = hotd("sunfyre", 1.04F, 2.6F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(30.2F, -78.0F, 34.66F, -83.6F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F)
        .wingEdges(SunfyreWings.TIP_FREE, SunfyreWings.OUTLINE)
        .hangLegs()
        .rig(SunfyreRig::apply)
        // blinks (the eye plates are the only cubes of 'drogon'); the eyes glow blue, the gold hide a little
        .eyes(DragonProfile.Eyes.OVERLAY)
        .glow("sunfyre_glow", SUNFYRE_GLOW_BONES)
        .membraneGlow("sunfyre_wing_membrane_glow")
        // the sun shines through his wings: the upper side hardly darker than the lower
        .membraneTint(0.94F, 0.92F, 0.92F);
    public static final DragonProfile MOONDANCER = hotd("moondancer", 0.63F, 1.56F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(28.38F, -72.67F, 33.65F, -78.12F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    public static final DragonProfile TESSARION = hotd("tessarion", 0.9F, 2.21F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(28.38F, -70.67F, 33.65F, -76.12F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    public static final DragonProfile VERMITHOR = hotd("vermithor", 2.12F, 5.2F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(28.38F, -70.67F, 33.65F, -76.12F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    public static final DragonProfile SILVERWING = hotd("silverwing", 1.79F, 4.42F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(28.38F, -72.67F, 33.65F, -78.12F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    public static final DragonProfile SHEEPSTEALER = hotd("sheepstealer", 1.6F, 3.98F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(29.6F, -68.5F, 35.12F, -68.6F)
        .seat(43.6F, -4.82F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F)
        .wingEdges(SheepstealerWings.TIP_FREE, SheepstealerWings.OUTLINE)
        .hangLegs()
        .gait(2.0F, 1.35F, 2.1F, 1.9F)
        .rig(SheepstealerRig::apply);
    public static final DragonProfile GREY_GHOST = hotd("grey_ghost", 0.99F, 2.47F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(29.72F, -74.34F, 35.12F, -79.79F)
        .seat(43.6F, -4.82F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    /** Coal-black, older and bigger than Vermithor, second only to Vhagar: about 100 blocks from snout to tail. */
    public static final DragonProfile CANNIBAL = hotd("cannibal", 2.5F, 6.2F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        // a shorter neck than the shared skeleton's: the head sits 12 units nearer the chest (cannibal_build.py)
        .head(28.38F, -60.67F, 33.65F, -66.12F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F)
        // the wings' outline from the art: deep scallops, the finger ends bare past the membrane, no tears
        .wingEdges(CannibalWings.TIP_FREE, CannibalWings.OUTLINE)
        // blinks (the eye plates are the only cubes of 'drogon'); eyes and throat glow green in the dark
        .eyes(DragonProfile.Eyes.OVERLAY)
        .glow("cannibal_glow", "drogon", "tongue", "tongue2")
        // slow, heavy wingbeats with a deep heave of the body: a huge old beast, not a darting young dragon
        .flight(0.78F, 1.1F, 1.3F, 0.0F);
    public static final DragonProfile TYRAXES = hotd("tyraxes", 0.69F, 1.69F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(28.38F, -71.67F, 33.65F, -77.12F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    public static final DragonProfile MORNING = hotd("morning", 0.48F, 1.17F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(28.38F, -70.67F, 33.65F, -76.12F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    public static final DragonProfile STORMCLOUD = hotd("stormcloud", 0.58F, 1.43F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(28.38F, -70.67F, 33.65F, -76.12F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    public static final DragonProfile SHRYKOS = hotd("shrykos", 0.64F, 1.56F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(28.38F, -70.67F, 33.65F, -76.12F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    public static final DragonProfile MORGHUL = hotd("morghul", 0.63F, 1.56F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(28.38F, -72.67F, 33.65F, -78.12F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    public static final DragonProfile BALERION = hotd("balerion", 4.21F, 10.4F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(28.38F, -72.67F, 33.65F, -78.12F)
        .seat(43.4F, 1.06F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    public static final DragonProfile MERAXES = hotd("meraxes", 2.05F, 4.88F)
        .wing(128.0F, 35.75F, -33.94F, 127.0F, 35.75F, -50.0F)
        .legs(8.5F, -0.54F, 29.0F, 15.0F, 8.5F, 29.0F, 15.0F)
        .head(29.38F, -70.67F, 34.15F, -76.12F)
        .seat(43.6F, -4.82F)
        .flank(8.2F, 39.0F, 15.6F)
        .tail(new float[][]{{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}}, 5.0F, 4.0F, 3.0F, 2.5F, 2.0F);
    /** House of the Dragon and Conquest dragons (models and skins from Fire & Steel Dragons, 0.19.0). */
    public static final List<DragonProfile> HOTD = List.of(
        ARRAX, SEASMOKE, VERMAX, SUNFYRE, MOONDANCER, TESSARION, VERMITHOR, SILVERWING, SHEEPSTEALER, GREY_GHOST, CANNIBAL, TYRAXES, MORNING,
        STORMCLOUD, SHRYKOS, MORGHUL, BALERION, MERAXES
    );
    public static final List<DragonProfile> ALL = Stream.concat(Stream.of(CARAXES, SYRAX, DROGON, RHAEGAL, VISERION, DREAMFYRE, MELEYS, VHAGAR), HOTD.stream())
        .toList();
    public final String name;
    public final ResourceLocation geometry;
    public final ResourceLocation texture;
    public final ResourceLocation membraneTexture;
    public float geometryScale = 1.0F;
    public float poseScale = 1.0F;
    public float shadowRadius = 2.5F;
    public final Vector3f wingPalm = new Vector3f();
    public final Vector3f wingClaw = new Vector3f();
    public final Vector3f heelRight = new Vector3f();
    public final Vector3f toeRight = new Vector3f();
    public final Vector3f heelLeft = new Vector3f();
    public final Vector3f toeLeft = new Vector3f();
    public final Vector3f chin = new Vector3f();
    public final Vector3f mouth = new Vector3f();
    public final Vector3f seat = new Vector3f();
    public final Vector3f flankRoot = new Vector3f();
    public float[][] tailEnd = new float[0][];
    public float[] tailRadius = new float[0];
    /** Optional trailing-edge profiles of the wing membrane (lead, rear1, rear2, inner, as (t, d) pairs like the
     * shared ones in WingOutline); null = the shared profiles. */
    public float[][] wingOutline;
    /** Fraction of each wing finger left bare at the tip, poking out past the membrane (0 = none). */
    public float wingTipFree = 0.0F;
    public DragonProfile.Eyes eyes = DragonProfile.Eyes.LIDS;
    /** Optional emissive texture drawn full-bright over {@link #glowBones} (same UV layout as {@link #texture}). */
    public ResourceLocation glowTexture;
    public Set<String> glowBones = Set.of();
    /** Optional emissive texture for the wing membranes (same layout as {@link #membraneTexture}), drawn full-bright. */
    public ResourceLocation membraneGlowTexture;
    /** Optional tint of the membranes' upper side (r, g, b; the shared default darkens it to about 0.7). */
    public float[] membraneTopTint;
    public boolean tuckLegsInFlight = false;
    /** Walk: stride length multiplier (longer, slower steps). */
    public float strideScale = 1.0F;
    /** Walk: how far ahead the front feet reach, as a multiplier. */
    public float frontReach = 1.0F;
    /** Walk: how high the front feet lift (the hind feet by its square root). */
    public float frontLift = 1.0F;
    /** Walk: how much the body heaves, rolls and sways with the steps. */
    public float gaitSway = 1.0F;
    /** Wingbeat frequency multiplier (below 1 = slower, heavier beats). */
    public float flapRate = 1.0F;
    /** Wingbeat amplitude multiplier. */
    public float flapPower = 1.0F;
    /** How far the body rises and falls with each wingbeat. */
    public float heave = 1.0F;
    /** Old, heavy neck: extra droop and follow-through in flight. */
    public float neckSag = 0.0F;
    /** Optional per-dragon pose pass run after the shared animator. */
    public DragonProfile.ExtraRig extraRig;

    private DragonProfile(String name, String geometry, String texture, String membrane) {
        this.name = name;
        this.geometry = new ResourceLocation("caraxes", "geo/" + geometry + ".geo.json");
        this.texture = new ResourceLocation("caraxes", "textures/entity/" + texture + ".png");
        this.membraneTexture = new ResourceLocation("caraxes", "textures/entity/" + membrane + ".png");
    }

    private static DragonProfile drogonFamily(String name) {
        return new DragonProfile(name, name, name, name + "_wing_membrane")
            .scale(0.5F, 0.833F)
            .shadow(2.0F)
            .wing(150.34F, 55.7F, -68.8F, 144.28F, 56.7F, -86.9F)
            .legs(9.0F, 0.0F, 8.9F, -9.6F, 9.0F, 8.9F, -9.6F)
            .head(47.2F, -143.0F, 54.8F, -146.7F)
            .seat(67.5F, -57.84F)
            .flank(9.8F, 63.44F, -32.9F)
            .tail(new float[][]{{56.0F, 43.0F}, {56.0F, 121.0F}, {56.0F, 207.0F}, {56.0F, 234.5F}, {56.0F, 262.0F}}, 11.6F, 8.6F, 5.1F, 2.6F, 16.0F)
            .eyes(DragonProfile.Eyes.OPEN_CLOSED)
            .tuckLegs();
    }

    /** A Fire & Steel dragon on the shared Caraxes skeleton (0.19.0). */
    private static DragonProfile hotd(String name, float scale, float shadow) {
        return new DragonProfile(name, name, name, name + "_wing_membrane").scale(scale, scale).shadow(shadow).eyes(DragonProfile.Eyes.LIDS).tuckLegs();
    }

    public static DragonProfile byName(String name) {
        for (DragonProfile p : ALL) {
            if (p.name.equals(name)) {
                return p;
            }
        }

        return null;
    }

    private DragonProfile scale(float geometry, float pose) {
        this.geometryScale = geometry * DragonSizes.mult(this.name);
        this.poseScale = pose * DragonSizes.mult(this.name);
        return this;
    }

    private DragonProfile shadow(float radius) {
        this.shadowRadius = radius * DragonSizes.mult(this.name);
        return this;
    }

    private Vector3f s(Vector3f v, float x, float y, float z) {
        return v.set(x * this.geometryScale, y * this.geometryScale, z * this.geometryScale);
    }

    private DragonProfile wing(float palmX, float palmY, float palmZ, float clawX, float clawY, float clawZ) {
        this.s(this.wingPalm, palmX, palmY, palmZ);
        this.s(this.wingClaw, clawX, clawY, clawZ);
        return this;
    }

    private DragonProfile legs(float rightX, float y, float rightHeelZ, float rightToeZ, float leftX, float leftHeelZ, float leftToeZ) {
        this.s(this.heelRight, rightX, y, rightHeelZ);
        this.s(this.toeRight, rightX, y, rightToeZ);
        this.s(this.heelLeft, -leftX, y, leftHeelZ);
        this.s(this.toeLeft, -leftX, y, leftToeZ);
        return this;
    }

    private DragonProfile head(float chinY, float chinZ, float mouthY, float mouthZ) {
        this.s(this.chin, 0.0F, chinY, chinZ);
        this.s(this.mouth, 0.0F, mouthY, mouthZ);
        return this;
    }

    private DragonProfile seat(float y, float z) {
        this.s(this.seat, 0.0F, y, z);
        return this;
    }

    private DragonProfile flank(float x, float y, float z) {
        this.s(this.flankRoot, x, y, z);
        return this;
    }

    private DragonProfile wingEdges(float tipFree, float[][] outline) {
        this.wingTipFree = tipFree;
        this.wingOutline = outline;
        return this;
    }

    private DragonProfile tail(float[][] ends, float... radius) {
        this.tailEnd = new float[ends.length][];

        for (int i = 0; i < ends.length; i++) {
            this.tailEnd[i] = new float[]{0.0F, ends[i][0] * this.geometryScale, ends[i][1] * this.geometryScale};
        }

        this.tailRadius = new float[radius.length];

        for (int i = 0; i < radius.length; i++) {
            this.tailRadius[i] = radius[i] * this.geometryScale;
        }

        return this;
    }

    private DragonProfile eyes(DragonProfile.Eyes eyes) {
        this.eyes = eyes;
        return this;
    }

    private DragonProfile glow(String texture, String... bones) {
        this.glowTexture = new ResourceLocation("caraxes", "textures/entity/" + texture + ".png");
        this.glowBones = Set.of(bones);
        return this;
    }

    private static String[] sunfyreGlowBones() {
        List<String> out = new java.util.ArrayList<>(List.of(
            "drogon3", "Lowerbody", "Neck", "Neck2", "Neck4", "drogon2", "jaw", "drogon", "Tail", "Tail2", "Tail3", "Tail4", "Tail5"
        ));
        for (String side : new String[]{"left", "right"}) {
            for (String b : new String[]{"wing2", "wing4", "wing9", "wing14", "wing5", "wing1", "wing10", "wing13"}) {
                out.add(side + b);
            }
        }
        for (String leg : new String[]{"Legleft", "Legright"}) {
            for (String seg : new String[]{"", "2", "3", "4", "5", "6", "7", "8"}) {
                out.add(leg + seg);
            }
        }
        return out.toArray(new String[0]);
    }

    private DragonProfile membraneTint(float r, float g, float b) {
        this.membraneTopTint = new float[]{r, g, b};
        return this;
    }

    private DragonProfile membraneGlow(String texture) {
        this.membraneGlowTexture = new ResourceLocation("caraxes", "textures/entity/" + texture + ".png");
        return this;
    }

    private DragonProfile tuckLegs() {
        this.tuckLegsInFlight = true;
        return this;
    }

    /** Legs hang down in flight (the dragon's own rig poses them) instead of tucking up. */
    private DragonProfile hangLegs() {
        this.tuckLegsInFlight = false;
        return this;
    }

    private DragonProfile gait(float stride, float reach, float lift, float sway) {
        this.strideScale = stride;
        this.frontReach = reach;
        this.frontLift = lift;
        this.gaitSway = sway;
        return this;
    }

    private DragonProfile flight(float rate, float power, float heave, float neckSag) {
        this.flapRate = rate;
        this.flapPower = power;
        this.heave = heave;
        this.neckSag = neckSag;
        return this;
    }

    private DragonProfile rig(DragonProfile.ExtraRig rig) {
        this.extraRig = rig;
        return this;
    }

    @FunctionalInterface
    public interface ExtraRig {
        void apply(com.bloodwyrm.caraxes.client.model.BedrockModel model, com.bloodwyrm.caraxes.client.anim.CaraxesAnimator.State state, double now);
    }

    public static enum Eyes {
        LIDS,
        OVERLAY,
        OPEN_CLOSED;
    }
}
