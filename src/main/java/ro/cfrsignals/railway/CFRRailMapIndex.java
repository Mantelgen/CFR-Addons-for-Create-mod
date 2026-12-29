package ro.cfrsignals.railway;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import ro.cfrsignals.block.CFRLevelCrossingBlock;
import ro.cfrsignals.blockentity.CFRLevelCrossingBlockEntity;
import ro.cfrsignals.blockentity.CFRSignalBlockEntity;
import ro.cfrsignals.blockentity.CFRTracksideSignBlockEntity;
import ro.cfrsignals.config.TracksideInscription;
import ro.cfrsignals.config.CFRSignalConfiguration.SignalFamily;
import ro.cfrsignals.network.RailMapPayload.Kind;
import ro.cfrsignals.network.RailMapPayload.Marker;
import ro.cfrsignals.network.RailMapPayload.Status;

public final class CFRRailMapIndex extends SavedData {
    private static final Factory<CFRRailMapIndex> FACTORY = new Factory<>(CFRRailMapIndex::new, CFRRailMapIndex::load);
    private final Map<BlockPos, Marker> entries = new HashMap<>();

    public static CFRRailMapIndex get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "cfr_rail_map");
    }

    public static void record(BlockEntity entity) {
        if (entity.getLevel() instanceof ServerLevel level) {
            get(level).put(describe(entity).withLive(false));
        }
    }

    public void remove(BlockPos pos) {
        if (entries.remove(pos) != null) {
            setDirty();
        }
    }

    private void put(Marker marker) {
        if (!marker.equals(entries.put(marker.pos(), marker))) {
            setDirty();
        }
    }

    public List<Marker> snapshot(ServerLevel level) {
        List<Marker> result = new ArrayList<>(entries.size());
        var iterator = entries.values().iterator();
        while (iterator.hasNext()) {
            Marker saved = iterator.next();
            if (!level.isLoaded(saved.pos())) {
                result.add(saved);
                continue;
            }
            BlockEntity entity = level.getBlockEntity(saved.pos());
            if (entity instanceof CFRSignalBlockEntity || entity instanceof CFRLevelCrossingBlockEntity
                    || entity instanceof CFRTracksideSignBlockEntity board && board.kind().board()) {
                result.add(describe(entity));
            } else {
                iterator.remove();
                setDirty();
            }
        }
        return result;
    }

    private static Marker describe(BlockEntity entity) {
        BlockPos pos = entity.getBlockPos();
        if (entity instanceof CFRSignalBlockEntity signal) {
            var configuration = signal.getConfiguration();
            String name = configuration.identificationPlateEnabled() ? configuration.identificationText() : "";
            var target = signal.hasConfiguredTrackTarget()
                    ? Optional.of(signal.getTrackTargeting().getGlobalPosition()) : Optional.<BlockPos>empty();
            return new Marker(pos, Kind.SIGNAL, name, configuration.family(), Status.valueOf(signal.getAspect().name()), target, true);
        }
        if (entity instanceof CFRTracksideSignBlockEntity board) {
            var inscription = board.inscription();
            Kind kind = board.kind().station() ? Kind.STATION_BOARD
                    : TracksideInscription.POINT_OF_STOP.equals(inscription.haltHeading()) ? Kind.POINT_OF_STOP : Kind.HALT;
            return new Marker(pos, kind, inscription.first(), SignalFamily.TWO_LIGHT, Status.OFF, Optional.empty(), true);
        }
        var crossing = (CFRLevelCrossingBlockEntity) entity;
        var state = crossing.getBlockState();
        boolean barrier = state.getValue(CFRLevelCrossingBlock.BARRIER);
        boolean warning = state.getValue(CFRLevelCrossingBlock.POWERED);
        float progress = barrier ? crossing.armProgress(0) : 0;
        Status status = warning ? (progress >= 1 ? Status.DOWN : Status.WARNING)
                : (progress > 0 ? Status.OPENING : Status.CLEAR);
        return new Marker(pos, barrier ? Kind.BARRIER : Kind.LIGHTS, "", SignalFamily.TWO_LIGHT, status,
                Optional.empty(), true);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var markers = new ListTag();
        for (Marker marker : entries.values()) {
            var entry = new CompoundTag();
            entry.putLong("Pos", marker.pos().asLong());
            entry.putString("Kind", marker.kind().name());
            entry.putString("Name", marker.name());
            entry.putString("Family", marker.family().getSerializedName());
            entry.putString("Status", marker.status().name());
            marker.track().ifPresent(pos -> entry.putLong("Track", pos.asLong()));
            markers.add(entry);
        }
        tag.put("Markers", markers);
        return tag;
    }

    private static CFRRailMapIndex load(CompoundTag tag, HolderLookup.Provider registries) {
        var index = new CFRRailMapIndex();
        for (Tag item : tag.getList("Markers", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) item;
            var pos = BlockPos.of(entry.getLong("Pos"));
            try {
                var marker = new Marker(pos, Kind.valueOf(entry.getString("Kind")), entry.getString("Name"),
                        SignalFamily.fromSerializedName(entry.getString("Family")), Status.valueOf(entry.getString("Status")),
                        entry.contains("Track") ? Optional.of(BlockPos.of(entry.getLong("Track"))) : Optional.empty(), false);
                index.entries.put(pos, marker);
            } catch (IllegalArgumentException ignored) {
                // Skip an unreadable marker while retaining the rest of the map.
            }
        }
        return index;
    }
}
