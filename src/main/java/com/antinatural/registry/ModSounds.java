package com.antinatural.registry;

import com.antinatural.AntiNatural;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, AntiNatural.MODID);

    public static final RegistryObject<SoundEvent> DIREWOLF_IDLE = reg("direwolf.idle");
    public static final RegistryObject<SoundEvent> DIREWOLF_GROWL = reg("direwolf.growl");
    public static final RegistryObject<SoundEvent> DIREWOLF_HOWL = reg("direwolf.howl");
    public static final RegistryObject<SoundEvent> DIREWOLF_RUN = reg("direwolf.run");
    public static final RegistryObject<SoundEvent> DIREWOLF_SLEEP = reg("direwolf.sleep");
    public static final RegistryObject<SoundEvent> DIREWOLF_FAST_BITE = reg("direwolf.fast_bite");
    public static final RegistryObject<SoundEvent> DIREWOLF_SIMPLE_BITE = reg("direwolf.simple_bite");
    public static final RegistryObject<SoundEvent> DIREWOLF_STOMP_BITE = reg("direwolf.stomp_bite");
    public static final RegistryObject<SoundEvent> DIREWOLF_SIDE_BITE = reg("direwolf.side_bite");
    public static final RegistryObject<SoundEvent> DIREWOLF_POUNCE_BITE = reg("direwolf.pounce_bite");

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(AntiNatural.id(name)));
    }
}
