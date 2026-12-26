package ro.cfrsignals.railway;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;

import com.simibubi.create.Create;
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
    private static final int SEARCH_DISTANCE = 6;
    private static final double MAX_ROAD_OFFSET = 12;
    private static final double CLEARANCE = 4;
    private static final double DISTANCE_EPSILON = 1e-6;
    private final TrackGraph graph;
    private final TrackNode first;
    private final TrackNode second;
    private final double position;
    private final double distanceScale;
    private final float automaticAngle;
    private final BlockPos rail;
    private final int range;
    private final Map<TrackNode, Double> distances = new HashMap<>();

    private CFRLevelCrossing(TrackGraphLocation location, TrackNode first, TrackNode second, TrackEdge edge,
            double projectedPosition, float automaticAngle, BlockPos rail, int range) {
        graph = location.graph;
        this.first = first;
        this.second = second;
        distanceScale = distanceScale(edge);
        position = projectedPosition * distanceScale;
        this.automaticAngle = automaticAngle;
        this.rail = rail;
        this.range = range;
        // Walk outward in both directions. The distance is along the rails, including curves.
        var queue = new PriorityQueue<NodeDistance>();
        queue.add(new NodeDistance(first, position));
        queue.add(new NodeDistance(second, edge.getLength() * distanceScale - position));
        while (!queue.isEmpty()) {
            var next = queue.remove();
            if (distances.putIfAbsent(next.node, next.distance) != null) {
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
                        && !distances.containsKey(entry.getKey())) {
                    queue.add(new NodeDistance(entry.getKey(), length));
                }
            }
        }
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

    public Detection detect(Set<UUID> previouslyApproaching) {
        var approaching = new HashSet<UUID>();
        boolean occupied = false;
        for (Train train : Create.RAILWAYS.trains.values()) {
            if (train.graph != graph || train.derailed) {
                continue;
            }
            boolean waiting = train.speed == 0 && previouslyApproaching.contains(train.id);
            for (var carriage : train.carriages) {
                var leading = carriage.getLeadingPoint();
                var trailing = carriage.getTrailingPoint();
                double holdRadius = waiting ? range : 0;
                if (warningFor(leading, train.speed, holdRadius) || warningFor(trailing, train.speed, holdRadius)) {
                    approaching.add(train.id);
                    occupied = true;
                    break;
                }
                occupied |= warningFor(leading, 0, CLEARANCE) || warningFor(trailing, 0, CLEARANCE)
                        || crossingOffset(leading) * crossingOffset(trailing) < 0;
            }
        }
        return new Detection(approaching, occupied);
    }

    private double crossingOffset(TravellingPoint point) {
        if (point == null || point.edge == null) {
            return Double.NaN;
        }
        if (point.node1 == first && point.node2 == second) {
            return point.position * distanceScale - position;
        }
        if (point.node1 == second && point.node2 == first) {
            return (point.edge.getLength() - point.position) * distanceScale - position;
        }
        return Double.NaN;
    }

    private boolean warningFor(TravellingPoint point, double speed, double holdRadius) {
        if (point == null || point.edge == null || point.edge.isInterDimensional()) {
            return false;
        }
        double offset = crossingOffset(point);
        if (!Double.isNaN(offset)) {
            return withinWarningZone(offset, point.node1 == first ? speed : -speed, range, holdRadius);
        }
        double scale = distanceScale(point.edge);
        return withinWarningZoneOnEdge(distances.getOrDefault(point.node1, Double.POSITIVE_INFINITY),
                distances.getOrDefault(point.node2, Double.POSITIVE_INFINITY),
                point.edge.getLength() * scale, point.position * scale, speed, range, holdRadius);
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
