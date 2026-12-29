package ro.cfrsignals.registry;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.block.CFRStationSpeakerBlock.Station;

public final class CFRSounds {
    public static final int STATION_RANGE = 48;
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, CFRSignals.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> CROSSING_BELL = SOUNDS.register("crossing_bell",
            () -> SoundEvent.createFixedRangeEvent(id("crossing_bell"), 32));
    public static final DeferredHolder<SoundEvent, SoundEvent> BARRIER_DRIVE = SOUNDS.register("barrier_drive",
            () -> SoundEvent.createVariableRangeEvent(id("barrier_drive")));
    public static final DeferredHolder<SoundEvent, SoundEvent> BARRIER_STOP = SOUNDS.register("barrier_stop",
            () -> SoundEvent.createVariableRangeEvent(id("barrier_stop")));
    private static final Map<Station, DeferredHolder<SoundEvent, SoundEvent>> STATION_SOUNDS = new EnumMap<>(Station.class);

    static {
        for (Station station : Station.values()) {
            if (station.clip() != station) {
                continue;
            }
            String name = "station." + station.getSerializedName();
            STATION_SOUNDS.put(station, SOUNDS.register(name, () -> SoundEvent.createFixedRangeEvent(id(name), STATION_RANGE)));
        }
    }

    private CFRSounds() {
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, name);
    }

    public static SoundEvent stationSound(Station station) {
        return stationSoundHolder(station).value();
    }

    public static Holder<SoundEvent> stationSoundHolder(Station station) {
        return STATION_SOUNDS.get(station);
    }

    public static void register(IEventBus modEventBus) {
        SOUNDS.register(modEventBus);
    }
}
