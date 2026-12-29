package ro.cfrsignals.railway;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import ro.cfrsignals.block.CFRStationSpeakerBlock.Station;

final class CFRSpeakerQueue {
    private static final int MAX_PENDING_PER_GROUP = 32;
    private final List<Request> pending = new ArrayList<>();
    private final List<Playing> playing = new ArrayList<>();
    private final Map<Key, Long> recent = new HashMap<>();

    void enqueue(BlockPos source, Station clip, Event event, long time, Function<BlockPos, List<BlockPos>> members) {
        BlockPos group = members.apply(source).getFirst();
        var key = new Key(group, event);
        if (recent.getOrDefault(key, Long.MIN_VALUE) >= time) {
            return;
        }
        int queued = 0;
        for (Request request : pending) {
            if (!members.apply(request.source()).getFirst().equals(group)) {
                continue;
            }
            if (Objects.equals(event, request.event()) || ++queued >= MAX_PENDING_PER_GROUP) {
                return;
            }
        }
        recent.put(key, time + (event == null ? 2 : 8));
        pending.add(new Request(source.immutable(), clip.clip(), event));
    }

    void remove(BlockPos pos) {
        pending.removeIf(request -> request.source().equals(pos));
    }

    boolean active() {
        return !pending.isEmpty() || !playing.isEmpty();
    }

    List<Playback> advance(long time, double range, Function<BlockPos, List<BlockPos>> audibleSpeakers) {
        recent.values().removeIf(expiry -> expiry < time);
        playing.removeIf(part -> part.until() <= time);
        List<List<BlockPos>> waiting = new ArrayList<>();
        List<Playback> ready = new ArrayList<>();
        var iterator = pending.iterator();
        double overlapDistanceSq = 4 * range * range;
        while (iterator.hasNext()) {
            Request request = iterator.next();
            List<BlockPos> speakers = audibleSpeakers.apply(request.source());
            if (speakers.isEmpty()) {
                iterator.remove();
                continue;
            }
            // Unrelated sites can play in parallel. Earlier requests keep priority in shared coverage.
            if (playing.stream().anyMatch(part -> overlaps(speakers, part.speakers(), overlapDistanceSq))
                    || waiting.stream().anyMatch(part -> overlaps(speakers, part, overlapDistanceSq))) {
                waiting.add(speakers);
                continue;
            }
            playing.add(new Playing(speakers, time + request.clip().clipDurationTicks()));
            ready.add(new Playback(speakers, request.clip()));
            iterator.remove();
        }
        return ready;
    }

    private static boolean overlaps(List<BlockPos> first, List<BlockPos> second, double distanceSq) {
        for (BlockPos a : first) {
            for (BlockPos b : second) {
                if (a.distSqr(b) < distanceSq) {
                    return true;
                }
            }
        }
        return false;
    }

    record Event(UUID station, UUID train, boolean arrival) {}
    record Playback(List<BlockPos> speakers, Station clip) {}
    private record Request(BlockPos source, Station clip, Event event) {}
    private record Playing(List<BlockPos> speakers, long until) {}
    private record Key(BlockPos group, Event event) {}
}
