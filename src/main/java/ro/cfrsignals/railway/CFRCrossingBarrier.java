package ro.cfrsignals.railway;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import ro.cfrsignals.blockentity.CFRLevelCrossingBlockEntity;
import ro.cfrsignals.config.CFRCrossingSettings;

public final class CFRCrossingBarrier {
    public static final double PIVOT_X = 15.0 / 16;
    public static final double PIVOT_Z = 10.5 / 16;
    private static final double FENCE_HEIGHT = 1.5;
    private static final double HALF_WIDTH = 1.0 / 16;
    private static final int REACH = CFRCrossingSettings.MAX_LENGTH + 2;
    private static final Map<Level, Long2ObjectMap<Set<BlockPos>>> WARNING_POSTS = new WeakHashMap<>();

    private CFRCrossingBarrier() {
    }

    public static float baseYaw(Direction facing) {
        return 180 - facing.toYRot();
    }

    public static synchronized void register(Level level, BlockPos pos) {
        WARNING_POSTS.computeIfAbsent(level, key -> new Long2ObjectOpenHashMap<>())
                .computeIfAbsent(ChunkPos.asLong(pos), key -> new HashSet<>()).add(pos);
    }

    public static synchronized void unregister(Level level, BlockPos pos) {
        var chunks = WARNING_POSTS.get(level);
        if (chunks == null) {
            return;
        }
        long chunk = ChunkPos.asLong(pos);
        var positions = chunks.get(chunk);
        if (positions != null && positions.remove(pos) && positions.isEmpty()) {
            chunks.remove(chunk);
        }
        if (chunks.isEmpty()) {
            WARNING_POSTS.remove(level);
        }
    }

    private static synchronized List<BlockPos> nearbyPosts(Level level, AABB area) {
        var chunks = WARNING_POSTS.get(level);
        if (chunks == null) {
            return List.of();
        }
        int minX = SectionPos.blockToSectionCoord(Mth.floor(area.minX - REACH));
        int maxX = SectionPos.blockToSectionCoord(Mth.floor(area.maxX + REACH));
        int minZ = SectionPos.blockToSectionCoord(Mth.floor(area.minZ - REACH));
        int maxZ = SectionPos.blockToSectionCoord(Mth.floor(area.maxZ + REACH));
        List<BlockPos> posts = null;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                var positions = chunks.get(ChunkPos.asLong(x, z));
                if (positions != null) {
                    for (BlockPos pos : positions) {
                        if (pos.getY() < area.maxY && pos.getY() + FENCE_HEIGHT > area.minY) {
                            if (posts == null) {
                                posts = new ArrayList<>();
                            }
                            posts.add(pos);
                        }
                    }
                }
            }
        }
        return posts == null ? List.of() : posts;
    }

    public static List<VoxelShape> collisions(Level level, AABB area) {
        List<BlockPos> posts = nearbyPosts(level, area);
        List<VoxelShape> collisions = null;
        VoxelShape query = null;
        for (BlockPos pos : posts) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof CFRLevelCrossingBlockEntity crossing) {
                VoxelShape fence = crossing.barrierCollision();
                if (fence.isEmpty() || !fence.bounds().intersects(area)) {
                    continue;
                }
                if (query == null) {
                    query = Shapes.create(area);
                }
                if (Shapes.joinIsNotEmpty(fence, query, BooleanOp.AND)) {
                    if (collisions == null) {
                        collisions = new ArrayList<>();
                    }
                    collisions.add(fence);
                }
            }
        }
        return collisions == null ? List.of() : collisions;
    }

    public static VoxelShape shape(BlockPos post, float yaw, boolean rightSide, int length) {
        float angle = yaw * Mth.DEG_TO_RAD;
        double direction = rightSide ? -1 : 1;
        double z = PIVOT_Z - 0.5;
        Vec3 start = new Vec3(0, 0, z).yRot(angle);
        Vec3 end = new Vec3((PIVOT_X + length - 0.5) * direction, 0, z).yRot(angle);
        start = start.add(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        end = end.add(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);

        double dx = Math.abs(end.x - start.x);
        double dz = Math.abs(end.z - start.z);
        // Join narrow boxes along diagonal arms. One large box would block the whole corner.
        int steps = Math.min(dx, dz) < 1E-4 ? 1 : Mth.ceil(Math.max(dx, dz) * 8);
        VoxelShape fence = Shapes.empty();
        Vec3 from = start;
        for (int step = 1; step <= steps; step++) {
            Vec3 to = start.lerp(end, (double) step / steps);
            VoxelShape strip = Shapes.box(
                    Math.min(from.x, to.x) - (dz > 1E-4 ? HALF_WIDTH : 0), start.y,
                    Math.min(from.z, to.z) - (dx > 1E-4 ? HALF_WIDTH : 0),
                    Math.max(from.x, to.x) + (dz > 1E-4 ? HALF_WIDTH : 0), start.y + FENCE_HEIGHT,
                    Math.max(from.z, to.z) + (dx > 1E-4 ? HALF_WIDTH : 0));
            fence = Shapes.joinUnoptimized(fence, strip, BooleanOp.OR);
            from = to;
        }
        return fence.optimize();
    }
}
