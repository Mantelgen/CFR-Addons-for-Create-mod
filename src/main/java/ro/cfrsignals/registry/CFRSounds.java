package ro.cfrsignals.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import ro.cfrsignals.CFRSignals;

public final class CFRSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, CFRSignals.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> CROSSING_BELL = SOUNDS.register("crossing_bell",
            () -> SoundEvent.createFixedRangeEvent(id("crossing_bell"), 32));
    public static final DeferredHolder<SoundEvent, SoundEvent> BARRIER_DRIVE = SOUNDS.register("barrier_drive",
            () -> SoundEvent.createVariableRangeEvent(id("barrier_drive")));
    public static final DeferredHolder<SoundEvent, SoundEvent> BARRIER_STOP = SOUNDS.register("barrier_stop",
            () -> SoundEvent.createVariableRangeEvent(id("barrier_stop")));

    private CFRSounds() {
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, name);
    }

    public static void register(IEventBus modEventBus) {
        SOUNDS.register(modEventBus);
    }
}
