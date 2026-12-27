package ro.cfrsignals.railway;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.graph.TrackGraph;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class CFRCrossingGroups extends SavedData {
    public static final int MIN_RANGE = 8;
    public static final int MAX_RANGE = 128;
    public static final int DEFAULT_RANGE = 48;
    public static final int MAX_POSTS = 16;
    public static final int MAX_SPAN = 32;
    private static final Factory<CFRCrossingGroups> FACTORY =
            new Factory<>(CFRCrossingGroups::new, CFRCrossingGroups::load);
    private final Map<BlockPos, Group> groups = new HashMap<>();
    private final Map<TrackGraph, List<Train>> trainsByGraph = new IdentityHashMap<>();
    private long trainIndexTick = Long.MIN_VALUE;

    public static CFRCrossingGroups get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "cfr_crossing_groups");
    }

    public Group groupAt(BlockPos pos) {
        Group group = groups.get(pos);
        return group == null ? new Group(List.of(pos), DEFAULT_RANGE) : group;
    }

    public Group groupAt(BlockPos pos, Group fallback) {
        return groups.getOrDefault(pos, fallback);
    }

    public Iterable<Train> trainsOn(TrackGraph graph, long time) {
        var trains = Create.RAILWAYS.trains.values();
        if (trains.size() <= 1) {
            return trains;
        }
        // Create ticks trains after the level's block entities. Share the lookup within that phase.
        if (time != trainIndexTick) {
            trainsByGraph.clear();
            for (Train train : trains) {
                if (train.graph != null && !train.derailed) {
                    trainsByGraph.computeIfAbsent(train.graph, key -> new ArrayList<>()).add(train);
                }
            }
            trainIndexTick = time;
        }
        return trainsByGraph.getOrDefault(graph, List.of());
    }

    public boolean link(BlockPos source, BlockPos target) {
        var group = groupAt(source);
        var targetGroup = groupAt(target);
        if (group.posts.contains(target) || group.posts.size() + targetGroup.posts.size() > MAX_POSTS) {
            return false;
        }
        for (BlockPos pos : group.posts) {
            if (targetGroup.posts.stream().anyMatch(member -> pos.distSqr(member) > MAX_SPAN * MAX_SPAN)) {
                return false;
            }
        }
        var members = new ArrayList<>(group.posts);
        members.addAll(targetGroup.posts);
        members.sort(BlockPos::compareTo);
        put(new Group(List.copyOf(members), group.range));
        setDirty();
        return true;
    }

    public void unlink(BlockPos pos) {
        var group = groupAt(pos);
        if (group.posts.size() > 1) {
            remove(pos);
            put(new Group(List.of(pos), group.range));
        }
    }

    public void remove(BlockPos pos) {
        Group group = groups.remove(pos);
        if (group != null) {
            var remaining = group.posts.stream().filter(member -> !member.equals(pos)).toList();
            if (!remaining.isEmpty()) {
                put(new Group(remaining, group.range));
            }
            setDirty();
        }
    }

    public void setRange(BlockPos pos, int range) {
        var group = groupAt(pos);
        range = Math.clamp(range, MIN_RANGE, MAX_RANGE);
        if (group.range != range) {
            put(new Group(group.posts, range));
            setDirty();
        }
    }

    private void put(Group group) {
        for (BlockPos pos : group.posts) {
            if (group.posts.size() == 1 && group.range == DEFAULT_RANGE) {
                groups.remove(pos);
            } else {
                groups.put(pos, group);
            }
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var entries = new ListTag();
        for (Group group : new HashSet<>(groups.values())) {
            var entry = new CompoundTag();
            entry.putLongArray("Posts", group.posts.stream().mapToLong(BlockPos::asLong).toArray());
            entry.putInt("Range", group.range);
            entries.add(entry);
        }
        tag.put("Groups", entries);
        return tag;
    }

    static CFRCrossingGroups load(CompoundTag tag, HolderLookup.Provider registries) {
        var result = new CFRCrossingGroups();
        for (Tag item : tag.getList("Groups", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) item;
            var posts = java.util.Arrays.stream(entry.getLongArray("Posts")).limit(MAX_POSTS)
                    .mapToObj(BlockPos::of).distinct().sorted().toList();
            if (!posts.isEmpty()) {
                result.put(new Group(posts, Math.clamp(entry.getInt("Range"), MIN_RANGE, MAX_RANGE)));
            }
        }
        return result;
    }

    public record Group(List<BlockPos> posts, int range) {
    }
}
