package ro.cfrsignals.railway;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import ro.cfrsignals.block.CFRStationSpeakerBlock.Station;
import ro.cfrsignals.registry.CFRBlocks;
import ro.cfrsignals.registry.CFRSounds;

public final class CFRSpeakerNetwork extends SavedData {
    public static final int MAX_SPEAKERS = 32;
    public static final int LINK_REACH = 128;
    private static final Factory<CFRSpeakerNetwork> FACTORY = new Factory<>(CFRSpeakerNetwork::new, CFRSpeakerNetwork::load);
    private static final Map<ServerLevel, CFRSpeakerNetwork> ACTIVE = new WeakHashMap<>();
    private final Map<BlockPos, List<BlockPos>> groups = new HashMap<>();
    private final CFRSpeakerQueue queue = new CFRSpeakerQueue();

    public static CFRSpeakerNetwork get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "cfr_speaker_groups");
    }

    public List<BlockPos> members(BlockPos pos) {
        var group = groups.get(pos);
        return group == null ? List.of(pos) : group;
    }

    public boolean link(BlockPos first, BlockPos second) {
        var group = members(first);
        var other = members(second);
        if (group.contains(second) || group.size() + other.size() > MAX_SPEAKERS
                || first.distSqr(second) > LINK_REACH * LINK_REACH) {
            return false;
        }
        var merged = new ArrayList<>(group);
        merged.addAll(other);
        merged.sort(BlockPos::compareTo);
        index(List.copyOf(merged));
        setDirty();
        return true;
    }

    public void unlink(BlockPos pos) {
        var group = groups.remove(pos);
        if (group != null) {
            index(group.stream().filter(member -> !member.equals(pos)).toList());
            setDirty();
        }
    }

    public void remove(BlockPos pos) {
        unlink(pos);
        queue.remove(pos);
    }

    private void index(List<BlockPos> group) {
        if (group.size() == 1) {
            groups.remove(group.getFirst());
        } else {
            for (BlockPos pos : group) {
                groups.put(pos, group);
            }
        }
    }

    public static void announce(ServerLevel level, BlockPos source, Station clip, UUID station,
            CFRStationAnnouncements.Transition transition) {
        enqueue(level, source, clip, new CFRSpeakerQueue.Event(station, transition.train(), transition.arrival()));
    }

    public static void pulse(ServerLevel level, BlockPos source, Station clip) {
        enqueue(level, source, clip, null);
    }

    private static void enqueue(ServerLevel level, BlockPos source, Station clip, CFRSpeakerQueue.Event event) {
        var network = get(level);
        network.queue.enqueue(source, clip, event, level.getGameTime(), network::members);
        if (network.queue.active()) {
            ACTIVE.put(level, network);
        }
    }

    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        var network = ACTIVE.get(level);
        if (network == null) {
            return;
        }
        for (var playback : network.queue.advance(level.getGameTime(), CFRSounds.STATION_RANGE, source ->
                network.members(source).stream().filter(pos -> level.isLoaded(pos)
                        && level.getBlockState(pos).is(CFRBlocks.STATION_SPEAKER.get())).toList())) {
            broadcast(level, playback);
        }
        if (!network.queue.active()) {
            ACTIVE.remove(level);
        }
    }

    private static void broadcast(ServerLevel level, CFRSpeakerQueue.Playback playback) {
        var sound = CFRSounds.stationSoundHolder(playback.clip());
        if (playback.speakers().size() == 1) {
            level.playSound(null, playback.speakers().getFirst(), sound.value(), SoundSource.BLOCKS, 1, 1);
            return;
        }
        long seed = level.getRandom().nextLong();
        for (var player : level.players()) {
            BlockPos nearest = nearestSpeaker(playback.speakers(), player.position(), CFRSounds.STATION_RANGE);
            if (nearest != null) {
                player.connection.send(new ClientboundSoundPacket(sound, SoundSource.BLOCKS,
                        nearest.getX() + .5, nearest.getY() + .5, nearest.getZ() + .5, 1, 1, seed));
            }
        }
    }

    static BlockPos nearestSpeaker(List<BlockPos> speakers, Vec3 listener, double range) {
        BlockPos nearest = null;
        double distance = range * range;
        for (BlockPos speaker : speakers) {
            double next = listener.distanceToSqr(Vec3.atCenterOf(speaker));
            if (next < distance) {
                nearest = speaker;
                distance = next;
            }
        }
        return nearest;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var entries = new ListTag();
        for (var group : new HashSet<>(groups.values())) {
            var entry = new CompoundTag();
            entry.putLongArray("Speakers", group.stream().mapToLong(BlockPos::asLong).toArray());
            entries.add(entry);
        }
        tag.put("Groups", entries);
        return tag;
    }

    static CFRSpeakerNetwork load(CompoundTag tag, HolderLookup.Provider registries) {
        var network = new CFRSpeakerNetwork();
        for (Tag item : tag.getList("Groups", Tag.TAG_COMPOUND)) {
            var positions = Arrays.stream(((CompoundTag) item).getLongArray("Speakers")).limit(MAX_SPEAKERS)
                    .mapToObj(BlockPos::of).distinct().filter(pos -> !network.groups.containsKey(pos)).sorted().toList();
            if (positions.size() > 1) {
                network.index(positions);
            }
        }
        return network;
    }
}
