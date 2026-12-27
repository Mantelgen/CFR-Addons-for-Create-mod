package ro.cfrsignals.railway;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;

import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackGraphHelper;
import com.simibubi.create.content.trains.graph.TrackGraphLocation;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.track.ITrackBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import ro.cfrsignals.config.SignalFacing;

/** Reads Create's railway graph without inserting a signal or splitting a signal group. */
public final class CFRLevelCrossing {
    public static final int MAX_COVERAGE_BLOCKS = 8192;
    private static final int SEARCH_DISTANCE = 6;
    private static final double MAX_ROAD_OFFSET = 12;
    private static final double CLEARANCE = 4;
    private static final double DISTANCE_EPSILON = 1e-6;
    private static final double BOUNDARY_SAMPLE_OFFSET = 0.001;
    private final TrackGraph graph;
    private final TrackNode first;
    private final TrackNode second;
    private final TrackEdge crossingEdge;
    private final double position;
    private final double distanceScale;
    private final float automaticAngle;
    private final BlockPos rail;
    private final int range;
    private Map<TrackNode, Double> distances;

    private CFRLevelCrossing(TrackGraphLocation location, TrackNode first, TrackNode second, TrackEdge edge,
            double projectedPosition, float automaticAngle, BlockPos rail, int range) {
        graph = location.graph;
        this.first = first;
        this.second = second;
        crossingEdge = edge;
        distanceScale = distanceScale(edge);
        position = projectedPosition * distanceScale;
        this.automaticAngle = automaticAngle;
        this.rail = rail;
        this.range = range;
    }

    private Map<TrackNode, Double> distances() {
        if (distances != null) {
            return distances;
        }
        // Walk outward in both directions. The distance is along the rails, including curves.
        var discovered = new HashMap<TrackNode, Double>();
        var queue = new PriorityQueue<NodeDistance>();
        queue.add(new NodeDistance(first, position));
        queue.add(new NodeDistance(second, crossingEdge.getLength() * distanceScale - position));
        while (!queue.isEmpty()) {
            var next = queue.remove();
            if (discovered.putIfAbsent(next.node, next.distance) != null) {
                continue;
            }
            var connections = graph.getConnectionsFrom(next.node);
            if (connections == null) {
                continue;
            }
            for (var entry : connections.entrySet()) {
                TrackEdge connection = entry.getValue();
                double length = next.distance + connection.getLength() * distanceScale(connection);
                if (length <= range + DISTANCE_EPSILON && !connection.isInterDimensional()
                        && !discovered.containsKey(entry.getKey())) {
                    queue.add(new NodeDistance(entry.getKey(), length));
                }
            }
        }
        distances = discovered;
        return distances;
    }

    public static List<CFRLevelCrossing> find(Level level, BlockPos post, Direction facing, SignalFacing orientation,
            List<PostOrientation> otherPosts, int range) {
        Direction back = facing.getOpposite();
        BlockPos cardinal = BlockPos.ZERO.relative(back);
        BlockPos leftDiagonal = cardinal.relative(back.getCounterClockWise());
        BlockPos rightDiagonal = cardinal.relative(back.getClockWise());
        BlockPos preferred = switch (orientation) {
            case LEFT_45 -> leftDiagonal;
            case RIGHT_45 -> rightDiagonal;
            default -> null;
        };
        if (preferred != null) {
            TrackLink match = firstTrack(level, post, facing, preferred, range);
            if (match != null) {
                return additionalTracks(level, post, facing, otherPosts, match);
            }
        }
        TrackLink nearest = null;
        for (BlockPos step : List.of(cardinal, leftDiagonal, rightDiagonal)) {
            if (step.equals(preferred)) {
                continue;
            }
            TrackLink match = firstTrack(level, post, facing, step, range);
            if (match != null && (nearest == null || match.offset() < nearest.offset())) {
                nearest = match;
            }
        }
        return nearest == null ? List.of() : additionalTracks(level, post, facing, otherPosts, nearest);
    }

    public static Vec3 frontAxis(Direction facing, SignalFacing orientation) {
        Vec3 direction = Vec3.atLowerCornerOf(facing.getNormal());
        return switch (orientation) {
            case LEFT_45 -> direction.add(Vec3.atLowerCornerOf(facing.getCounterClockWise().getNormal())).normalize();
            case RIGHT_45 -> direction.add(Vec3.atLowerCornerOf(facing.getClockWise().getNormal())).normalize();
            default -> direction;
        };
    }

    private static TrackLink firstTrack(Level level, BlockPos post, Direction facing, BlockPos step, int range) {
        int reach = (int) Math.floor(SEARCH_DISTANCE * Vec3.atLowerCornerOf(step).length());
        for (int offset = 1; offset <= reach; offset++) {
            CFRLevelCrossing track = atOffset(level, post, facing, step, offset, range);
            if (track != null) {
                return new TrackLink(step, offset, track);
            }
        }
        return null;
    }

    private static List<CFRLevelCrossing> additionalTracks(Level level, BlockPos post, Direction facing,
            List<PostOrientation> otherPosts, TrackLink firstTrack) {
        int reach = firstTrack.index();
        Vec3 road = Vec3.atLowerCornerOf(firstTrack.step());
        Vec3 roadDirection = road.normalize();
        for (PostOrientation other : otherPosts) {
            if (other.front().dot(roadDirection) <= 0.5) {
                continue;
            }
            Vec3 offset = Vec3.atLowerCornerOf(other.pos().subtract(post));
            double projection = offset.dot(road);
            if (offset.y == 0
                    && offset.subtract(road.scale(projection / road.lengthSqr())).lengthSqr() <= MAX_ROAD_OFFSET * MAX_ROAD_OFFSET) {
                reach = Math.max(reach, (int) projection - 1);
            }
        }
        var tracks = new ArrayList<CFRLevelCrossing>();
        tracks.add(firstTrack.track());
        for (int offset = firstTrack.index() + 1; offset <= reach; offset++) {
            CFRLevelCrossing next = atOffset(level, post, facing, firstTrack.step(), offset, firstTrack.track().range);
            if (next != null) {
                tracks.add(next);
            }
        }
        return tracks;
    }

    private static CFRLevelCrossing atOffset(Level level, BlockPos post, Direction facing, BlockPos step, int offset,
            int range) {
        boolean diagonal = step.getX() != 0 && step.getZ() != 0;
        BlockPos rail = post.offset(step.multiply(diagonal ? offset / 2 : offset));
        if (diagonal && offset % 2 != 0) {
            // The perpendicular from the post crosses the seam between two diagonal track tiles.
            var first = atTrack(level, post, rail.offset(step.getX(), 0, 0), facing, step, range);
            return first != null ? first : atTrack(level, post, rail.offset(0, 0, step.getZ()), facing, step, range);
        }
        return atTrack(level, post, rail, facing, step, range);
    }

    private static CFRLevelCrossing atTrack(Level level, BlockPos post, BlockPos rail, Direction facing, BlockPos step,
            int range) {
        if (!level.isLoaded(rail)) {
            return null;
        }
        var state = level.getBlockState(rail);
        if (!(state.getBlock() instanceof ITrackBlock track)) {
            return null;
        }
        var axes = track.getTrackAxes(level, rail, state);
        if (axes.size() != 1) {
            return null;
        }
        Vec3 axis = axes.getFirst();
        if (axis.y != 0 || Math.abs(axis.dot(Vec3.atLowerCornerOf(step))) > 0.01) {
            return null;
        }
        for (Direction.AxisDirection direction : Direction.AxisDirection.values()) {
            var location = TrackGraphHelper.getGraphLocationAt(level, rail, direction, axis);
            var crossing = projectOntoTrack(location, post, rail, facing, axis, range);
            if (crossing != null) {
                return crossing;
            }
        }
        return null;
    }

    private static CFRLevelCrossing projectOntoTrack(TrackGraphLocation location, BlockPos post, BlockPos rail,
            Direction facing, Vec3 axis, int range) {
        if (location == null || location.graph == null || location.edge == null) {
            return null;
        }
        var first = location.graph.locateNode(location.edge.getFirst());
        var second = location.graph.locateNode(location.edge.getSecond());
        if (first == null || second == null) {
            return null;
        }
        var connections = location.graph.getConnectionsFrom(first);
        var edge = connections == null ? null : connections.get(second);
        if (edge == null || edge.isTurn() || edge.isInterDimensional()) {
            return null;
        }
        Vec3 start = first.getLocation().getLocation();
        Vec3 end = second.getLocation().getLocation();
        double fraction = horizontalProjection(Vec3.atBottomCenterOf(post), start, end);
        if (!Double.isFinite(fraction) || fraction < -DISTANCE_EPSILON || fraction > 1 + DISTANCE_EPSILON) {
            return null;
        }
        Vec3 roadAxis = new Vec3(-axis.z, 0, axis.x);
        return new CFRLevelCrossing(location, first, second, edge, Math.clamp(fraction, 0, 1) * edge.getLength(),
                SignalFacing.AUTO.rotationDegrees(facing, roadAxis), rail, range);
    }

    static double horizontalProjection(Vec3 postCenter, Vec3 start, Vec3 end) {
        Vec3 direction = end.subtract(start).multiply(1, 0, 1);
        return postCenter.subtract(start).dot(direction) / direction.lengthSqr();
    }

    private static double distanceScale(TrackEdge edge) {
        return edge.isTurn() || edge.isInterDimensional() ? 1 : straightDistanceScale(edge.getDirection(true));
    }

    static double straightDistanceScale(Vec3 direction) {
        // A diagonal run of N track blocks spans N blocks on both horizontal axes.
        return direction.y == 0 && direction.x != 0 && direction.z != 0
                ? Math.max(Math.abs(direction.x), Math.abs(direction.z)) : 1;
    }

    public float automaticAngle() {
        return automaticAngle;
    }

    public BlockPos rail() {
        return rail;
    }

    public TrackGraph graph() {
        return graph;
    }

    public static Coverage coverage(List<CFRLevelCrossing> tracks) {
        Set<BlockPos> blocks = new HashSet<>();
        Set<BlockPos> warningStarts = new HashSet<>();
        for (var track : tracks) {
            track.addCoverage(blocks, warningStarts, tracks);
        }
        blocks.removeAll(warningStarts);
        return new Coverage(blocks.stream().sorted().toList(), warningStarts.stream().sorted().toList());
    }

    private void addCoverage(Set<BlockPos> blocks, Set<BlockPos> warningStarts, List<CFRLevelCrossing> tracks) {
        double length = crossingEdge.getLength();
        double start = (position - range) / distanceScale;
        double end = (position + range) / distanceScale;
        sampleCoverage(blocks, crossingEdge, Math.max(0, start), Math.min(length, end));
        markWarningStart(warningStarts, tracks, first, second, crossingEdge, start, 1);
        markWarningStart(warningStarts, tracks, first, second, crossingEdge, end, -1);
        for (var entry : distances().entrySet()) {
            double remaining = range - entry.getValue();
            if (remaining <= 0 || blocks.size() >= MAX_COVERAGE_BLOCKS) {
                continue;
            }
            var connections = graph.getConnectionsFrom(entry.getKey());
            if (connections == null) {
                continue;
            }
            for (var connection : connections.entrySet()) {
                TrackEdge edge = connection.getValue();
                if (!edge.isInterDimensional() && edge != crossingEdge
                        && !(entry.getKey() == second && connection.getKey() == first)) {
                    double limit = remaining / distanceScale(edge);
                    sampleCoverage(blocks, edge, 0, Math.min(edge.getLength(), limit));
                    markWarningStart(warningStarts, tracks, entry.getKey(), connection.getKey(), edge, limit, -1);
                }
            }
        }
    }

    private void markWarningStart(Set<BlockPos> warningStarts, List<CFRLevelCrossing> tracks,
            TrackNode from, TrackNode to, TrackEdge edge, double positionOnEdge, int direction) {
        double length = edge.getLength();
        if (length <= DISTANCE_EPSILON || positionOnEdge < -DISTANCE_EPSILON
                || positionOnEdge > length + DISTANCE_EPSILON || warningStarts.size() >= MAX_COVERAGE_BLOCKS) {
            return;
        }
        // Check the direction of approach on either side of the threshold. Another
        // linked post may already cover this approach before it reaches this point.
        double inside = positionOnEdge + direction * BOUNDARY_SAMPLE_OFFSET;
        double outside = positionOnEdge - direction * BOUNDARY_SAMPLE_OFFSET;
        if (!warningFor(from, to, edge, inside, direction, 0)
                || tracks.stream().anyMatch(track -> track.graph == graph
                        && track.warningFor(from, to, edge, outside, direction, 0))) {
            return;
        }
        warningStarts.add(coverageBlock(edge, Math.clamp(inside, 0, length) / length));
    }

    private void sampleCoverage(Set<BlockPos> blocks, TrackEdge edge, double start, double end) {
        double length = edge.getLength();
        if (length <= DISTANCE_EPSILON) {
            return;
        }
        int samples = Math.max(1, (int) Math.ceil((end - start) * 3));
        for (int i = 0; i <= samples && blocks.size() < MAX_COVERAGE_BLOCKS; i++) {
            double position = Math.fma(i / (double) samples, end - start, start);
            blocks.add(coverageBlock(edge, position / length));
        }
    }

    private BlockPos coverageBlock(TrackEdge edge, double fraction) {
        Vec3 point = edge.getPosition(graph, fraction);
        return BlockPos.containing(point.x, point.y + BOUNDARY_SAMPLE_OFFSET, point.z);
    }

    public Detection detect(Set<UUID> previouslyApproaching, Iterable<Train> trains) {
        Set<UUID> approaching = null;
        boolean occupied = false;
        for (Train train : trains) {
            if (train.graph != graph || train.derailed) {
                continue;
            }
            boolean waiting = train.speed == 0 && previouslyApproaching.contains(train.id);
            for (var carriage : train.carriages) {
                var leading = carriage.getLeadingPoint();
                var trailing = carriage.getTrailingPoint();
                double holdRadius = waiting ? range : 0;
                if (warningFor(leading, train.speed, holdRadius) || warningFor(trailing, train.speed, holdRadius)) {
                    if (approaching == null) {
                        approaching = new HashSet<>();
                    }
                    approaching.add(train.id);
                    occupied = true;
                    break;
                }
                occupied |= warningFor(leading, 0, CLEARANCE) || warningFor(trailing, 0, CLEARANCE)
                        || crossingOffset(leading) * crossingOffset(trailing) < 0;
            }
        }
        return approaching == null ? (occupied ? Detection.OCCUPIED : Detection.CLEAR) : new Detection(approaching, true);
    }

    private double crossingOffset(TravellingPoint point) {
        if (point == null || point.edge == null) {
            return Double.NaN;
        }
        return crossingOffset(point.node1, point.node2, point.edge, point.position);
    }

    private double crossingOffset(TrackNode from, TrackNode to, TrackEdge edge, double positionOnEdge) {
        if (from == first && to == second) {
            return positionOnEdge * distanceScale - position;
        }
        if (from == second && to == first) {
            return (edge.getLength() - positionOnEdge) * distanceScale - position;
        }
        return Double.NaN;
    }

    private boolean warningFor(TravellingPoint point, double speed, double holdRadius) {
        if (point == null || point.edge == null || point.edge.isInterDimensional()) {
            return false;
        }
        return warningFor(point.node1, point.node2, point.edge, point.position, speed, holdRadius);
    }

    private boolean warningFor(TrackNode from, TrackNode to, TrackEdge edge, double positionOnEdge,
            double speed, double holdRadius) {
        double offset = crossingOffset(from, to, edge, positionOnEdge);
        if (!Double.isNaN(offset)) {
            return withinWarningZone(offset, from == first ? speed : -speed, range, holdRadius);
        }
        double scale = distanceScale(edge);
        var distances = distances();
        return withinWarningZoneOnEdge(distances.getOrDefault(from, Double.POSITIVE_INFINITY),
                distances.getOrDefault(to, Double.POSITIVE_INFINITY),
                edge.getLength() * scale, positionOnEdge * scale, speed, range, holdRadius);
    }

    static boolean withinWarningZone(double distance, double speed, int range, double holdRadius) {
        return Math.abs(distance) <= holdRadius + DISTANCE_EPSILON
                || Math.abs(distance) <= range + DISTANCE_EPSILON && distance * speed < 0;
    }

    static boolean withinWarningZoneOnEdge(double startToCrossing, double endToCrossing,
            double length, double position, double speed, int range, double holdRadius) {
        double viaStart = startToCrossing + position;
        double viaEnd = endToCrossing + (length - position);
        if (Math.min(viaStart, viaEnd) <= holdRadius + DISTANCE_EPSILON) {
            return true;
        }
        // If the far endpoint's route just returns along this edge, reaching it would
        // require the train to reverse. Equal routes through both ends used to count it twice.
        return speed > 0 && viaEnd <= range + DISTANCE_EPSILON && endToCrossing + DISTANCE_EPSILON < startToCrossing + length
                || speed < 0 && viaStart <= range + DISTANCE_EPSILON && startToCrossing + DISTANCE_EPSILON < endToCrossing + length;
    }

    public record Detection(Set<UUID> approaching, boolean occupied) {
        private static final Detection CLEAR = new Detection(Set.of(), false);
        private static final Detection OCCUPIED = new Detection(Set.of(), true);
    }

    public record Coverage(List<BlockPos> rails, List<BlockPos> warningStarts) {
    }

    public record PostOrientation(BlockPos pos, Vec3 front) {
    }

    private record TrackLink(BlockPos step, int index, CFRLevelCrossing track) {
        double offset() {
            return index / Vec3.atLowerCornerOf(step).length();
        }
    }

    private record NodeDistance(TrackNode node, double distance) implements Comparable<NodeDistance> {
        @Override
        public int compareTo(NodeDistance other) {
            return Double.compare(distance, other.distance);
        }
    }
}
