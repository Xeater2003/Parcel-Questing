package io.github.xeater2003.parcels_questing;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Our sound events. For now sounds.json builds them from vanilla sounds; new recordings only need that file. */
public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, ParcelsQuesting.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> DRONE_FLY = sound("drone_fly");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRONE_CRASH = sound("drone_crash");
    public static final DeferredHolder<SoundEvent, SoundEvent> VAN_DRIVE = sound("van_drive");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_FLY = sound("rocket_fly");
    public static final DeferredHolder<SoundEvent, SoundEvent> CASH_REGISTER = sound("cash_register");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTROCUTE = sound("electrocute");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(ParcelsQuesting.MOD_ID, name)));
    }

    static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }
}
