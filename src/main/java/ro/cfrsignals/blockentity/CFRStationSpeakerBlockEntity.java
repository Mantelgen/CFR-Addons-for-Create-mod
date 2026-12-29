package ro.cfrsignals.blockentity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.station.GlobalStation;
import com.simibubi.create.content.trains.station.StationBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import ro.cfrsignals.block.CFRStationSpeakerBlock;
import ro.cfrsignals.network.StationSpeakerPayload;
import ro.cfrsignals.network.StationSpeakerPayload.Option;
import ro.cfrsignals.network.StationSpeakerPayload.Settings;
import ro.cfrsignals.railway.CFRStationAnnouncements;
import ro.cfrsignals.railway.CFRStationAnnouncements.Mode;
import ro.cfrsignals.railway.CFRSpeakerNetwork;
import ro.cfrsignals.registry.CFRBlockEntities;

public final class CFRStationSpeakerBlockEntity extends BlockEntity {
    private static final int LINK_RANGE = 64;
    private final CFRStationAnnouncements announcements = new CFRStationAnnouncements();
    private Settings settings = new Settings(Optional.empty(), Mode.BOTH);
    private BlockPos stationPos;

    public CFRStationSpeakerBlockEntity(BlockPos pos, BlockState state) {
        super(CFRBlockEntities.STATION_SPEAKER.get(), pos, state);
    }

    public Settings settings() {
        return settings;
    }

    public List<Option> nearbyStations(ServerLevel level) {
        List<Option> options = new ArrayList<>();
        for (var graph : Create.RAILWAYS.trackNetworks.values()) {
            for (GlobalStation station : graph.getPoints(EdgePointType.STATION)) {
                if (withinRange(level, station)) {
                    String name = station.name == null ? "" : station.name;
                    options.add(new Option(station.getId(), station.getBlockEntityPos(),
                            name.substring(0, Math.min(128, name.length()))));
                }
            }
        }
        return options.stream()
                .sorted(Comparator.comparingDouble((Option option) -> option.pos().distSqr(worldPosition)).thenComparing(Option::name))
                .limit(StationSpeakerPayload.MAX_STATIONS).toList();
    }

    public boolean configure(ServerLevel level, Settings next) {
        BlockPos target = null;
        if (next.station().isPresent()) {
            UUID id = next.station().get();
            if (next.station().equals(settings.station())) {
                target = stationPos;
            } else {
                for (var graph : Create.RAILWAYS.trackNetworks.values()) {
                    var station = graph.getPoint(EdgePointType.STATION, id);
                    if (station != null && withinRange(level, station)) {
                        target = station.getBlockEntityPos().immutable();
                        break;
                    }
                }
            }
            if (target == null) {
                return false;
            }
        }
        if (!next.station().equals(settings.station())) {
            announcements.reset();
        }
        settings = next;
        stationPos = target;
        setChanged();
        return true;
    }

    private boolean withinRange(ServerLevel level, GlobalStation station) {
        BlockPos pos = station.getBlockEntityPos();
        return pos != null && level.dimension().equals(station.getBlockEntityDimension())
                && pos.distSqr(worldPosition) <= LINK_RANGE * LINK_RANGE
                && stationAt(level, pos, station.getId()) == station;
    }

    private static GlobalStation stationAt(ServerLevel level, BlockPos pos, UUID id) {
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof StationBlockEntity block)) {
            return null;
        }
        GlobalStation station = block.getStation();
        return station != null && id.equals(station.getId()) ? station : null;
    }

    public static void tick(ServerLevel level, BlockPos pos, BlockState state, CFRStationSpeakerBlockEntity speaker) {
        if (speaker.stationPos != null && (level.getGameTime() + pos.asLong()) % 5 == 0) {
            speaker.checkStation(level, state);
        }
    }

    private void checkStation(ServerLevel level, BlockState state) {
        GlobalStation station = stationAt(level, stationPos, settings.station().orElseThrow());
        if (station == null) {
            announcements.reset();
            return;
        }
        var train = station.getPresentTrain();
        var transition = announcements.sample(train == null ? null : train.id, settings.mode());
        if (transition != null) {
            CFRSpeakerNetwork.announce(level, worldPosition, state.getValue(CFRStationSpeakerBlock.STATION), station.getId(), transition);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        settings.station().ifPresent(id -> {
            tag.putUUID("Station", id);
            tag.putLong("StationPos", stationPos.asLong());
        });
        tag.putString("Mode", settings.mode().name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        boolean linked = tag.hasUUID("Station") && tag.contains("StationPos", Tag.TAG_LONG);
        stationPos = linked ? BlockPos.of(tag.getLong("StationPos")) : null;
        var id = linked ? Optional.of(tag.getUUID("Station")) : Optional.<UUID>empty();
        Mode mode = switch (tag.getString("Mode")) {
            case "ARRIVALS" -> Mode.ARRIVALS;
            case "DEPARTURES" -> Mode.DEPARTURES;
            default -> Mode.BOTH;
        };
        settings = new Settings(id, mode);
        announcements.reset();
    }
}
