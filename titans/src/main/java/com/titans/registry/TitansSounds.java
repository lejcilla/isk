package com.titans.registry;

import com.titans.Titans;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class TitansSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Titans.MODID);

    public static final RegistryObject<SoundEvent> DRAGON_ROAR = register("dragon_roar");
    public static final RegistryObject<SoundEvent> DRAGON_IDLE = register("dragon_idle");
    public static final RegistryObject<SoundEvent> DRAGON_HURT = register("dragon_hurt");
    public static final RegistryObject<SoundEvent> DRAGON_DEATH = register("dragon_death");

    private TitansSounds() {}

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Titans.id(name)));
    }
}
