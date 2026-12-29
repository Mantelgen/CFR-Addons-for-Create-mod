package ro.cfrsignals.railway;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.graph.EdgePointType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import ro.cfrsignals.config.CFRSignalConfiguration.SignalFamily;
import ro.cfrsignals.network.RailMapPayload;
import ro.cfrsignals.network.RailMapPayload.Kind;
import ro.cfrsignals.network.RailMapPayload.Marker;
import ro.cfrsignals.network.RailMapPayload.Segment;
import ro.cfrsignals.network.RailMapPayload.Status;

public final class CFRRailMap {
    private static final Map<ServerPlayer, Long> LAST_REQUEST = new WeakHashMap<>();

    private CFRRailMap() {}

    public static void send(ServerPlayer player, RailMapPayload.Request request) {
        var level = player.serverLevel();
        long time = player.server.getTickCount();
        Long previous = LAST_REQUEST.get(player);
        if (previous != null && time - previous < 20) {
            return;
        }
        LAST_REQUEST.put(player, time);

        List<Segment> rails = request.tracks() ? rails(level) : List.of();
        List<Marker> markers = CFRRailMapIndex.get(level).snapshot(level);
        for (var graph : Create.RAILWAYS.trackNetworks.values()) {
            for (var station : graph.getPoints(EdgePointType.STATION)) {
                if (level.dimension().equals(station.getBlockEntityDimension())) {
                    markers.add(place(station.getBlockEntityPos(), Kind.STATION, station.name));
                }
            }
        }
        for (var train : Create.RAILWAYS.trains.values()) {
            trainPosition(train, level).ifPresent(pos -> markers.add(new Marker(pos, Kind.TRAIN,
                    boundedName(train.name.getString()), SignalFamily.TWO_LIGHT, Status.OFF, Optional.empty(),
                    true, Optional.of(train.id))));
        }
        int size = Math.max(rails.size(), markers.size());
        int limit = RailMapPayload.PAGE_SIZE;
        for (int offset = 0; offset < Math.max(1, size); offset += limit) {
            PacketDistributor.sendToPlayer(player, new RailMapPayload.Page(request.id(), request.tracks(),
                    offset + limit >= size, page(rails, offset, limit), page(markers, offset, limit)));
        }
    }

    private static <T> List<T> page(List<T> entries, int offset, int limit) {
        return entries.subList(Math.min(offset, entries.size()), Math.min(offset + limit, entries.size()));
    }

    private static Marker place(BlockPos pos, Kind kind, String name) {
        return new Marker(pos, kind, boundedName(name), SignalFamily.TWO_LIGHT, Status.OFF, Optional.empty(), true);
    }

    private static String boundedName(String name) {
        return name == null ? "" : name.substring(0, Math.min(128, name.length()));
    }

    private static Optional<BlockPos> trainPosition(Train train, ServerLevel level) {
        if (train.graph != null && !train.derailed) {
            for (var carriage : train.carriages) {
                var point = carriage.getLeadingPoint();
                if (point.edge != null && point.node1 != null && !point.edge.isInterDimensional()
                        && level.dimension().equals(point.node1.getLocation().getDimension())) {
                    return Optional.of(BlockPos.containing(point.getPosition(train.graph)));
                }
            }
        }
        return train.getPositionInDimension(level.dimension());
    }

    private static List<Segment> rails(ServerLevel level) {
        List<Segment> result = new ArrayList<>();
        for (var graph : Create.RAILWAYS.trackNetworks.values()) {
            for (var location : graph.getNodes()) {
                if (!level.dimension().equals(location.getDimension())) {
                    continue;
                }
                var start = graph.locateNode(location);
                for (var connection : graph.getConnectionsFrom(start).entrySet()) {
                    var end = connection.getKey();
                    var edge = connection.getValue();
                    if (start.getNetId() >= end.getNetId() || edge.isInterDimensional()
                            || !level.dimension().equals(end.getLocation().getDimension())) {
                        continue;
                    }
                    int steps = edge.isTurn() ? Math.clamp((int) Math.ceil(edge.getLength() / 2), 4, 64) : 1;
                    Vec3 previous = edge.getPosition(graph, 0);
                    for (int step = 1; step <= steps; step++) {
                        Vec3 next = edge.getPosition(graph, step / (double) steps);
                        result.add(new Segment(previous.x, previous.z, next.x, next.z));
                        previous = next;
                    }
                }
            }
        }
        return result;
    }
}
