package ro.cfrsignals.blockentity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.simibubi.create.Create;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import ro.cfrsignals.block.CFRLevelCrossingBlock;
import ro.cfrsignals.config.CFRCrossingSettings;
import ro.cfrsignals.railway.CFRCrossingBarrier;
import ro.cfrsignals.railway.CFRCrossingCycle;
import ro.cfrsignals.railway.CFRCrossingGroups;
import ro.cfrsignals.railway.CFRRailMapIndex;
import ro.cfrsignals.railway.CFRLevelCrossing;
import ro.cfrsignals.registry.CFRBlockEntities;
import ro.cfrsignals.registry.CFRSounds;

public final class CFRLevelCrossingBlockEntity extends SmartBlockEntity {
    private static final int CLEAR_DELAY = 20;
    private static final int BELL_INTERVAL = 16;
    private final CFRCrossingGroups.Group standaloneGroup;
    private List<CFRLevelCrossing> tracks = List.of();
    private final Map<BlockPos, Set<UUID>> previouslyApproaching = new HashMap<>();
    private CFRCrossingGroups.Group scannedGroup;
    private Direction facing;
    private int graphVersion;
    private long nextScan;
    private long lastUpdate = Long.MIN_VALUE;
    private long clearAfter;
    private BlockPos legacyPartner;
    private CFRCrossingCycle cycle = CFRCrossingCycle.CLEAR;
    private boolean linked;
    private CFRCrossingSettings settings = CFRCrossingSettings.DEFAULT;
    private float automaticAngle;
    private float previousPreviewArm;
    private float previewArm;
    private CFRCrossingSettings collisionSettings;
    private float collisionYaw;
    private VoxelShape fence = Shapes.empty();
    private boolean collisionLoaded;
    private boolean collisionRegistered;

    public CFRLevelCrossingBlockEntity(BlockPos pos, BlockState state) {
        super(CFRBlockEntities.LEVEL_CROSSING.get(), pos, state);
        standaloneGroup = new CFRCrossingGroups.Group(List.of(worldPosition), CFRCrossingGroups.DEFAULT_RANGE);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemoved()) {
            collisionLoaded = true;
            updateCollisionRegistration();
            CFRRailMapIndex.record(this);
        }
    }

    @Override
    public void remove() {
        collisionLoaded = false;
        updateCollisionRegistration();
        super.remove();
    }

    @Override
    public void onChunkUnloaded() {
        CFRRailMapIndex.record(this);
        collisionLoaded = false;
        updateCollisionRegistration();
        super.onChunkUnloaded();
    }

    private void updateCollisionRegistration() {
        // Register at the start of the warning. Collision queries still check the exact arm position.
        boolean active = collisionLoaded && cycle.warning();
        if (active == collisionRegistered) {
            return;
        }
        if (active) {
            CFRCrossingBarrier.register(level, worldPosition);
        } else {
            CFRCrossingBarrier.unregister(level, worldPosition);
        }
        collisionRegistered = active;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        long time = level.getGameTime();
        if (lastUpdate == time) {
            return;
        }
        var groups = CFRCrossingGroups.get(serverLevel);
        var group = crossingGroup(serverLevel, groups);
        updateCrossing(time, groups, group, loadedMembers(serverLevel, group));
    }

    private List<CFRLevelCrossingBlockEntity> loadedMembers(ServerLevel level, CFRCrossingGroups.Group group) {
        if (group.posts().size() == 1) {
            return List.of(this);
        }
        return group.posts().stream().filter(level::isLoaded).map(level::getBlockEntity)
                .filter(CFRLevelCrossingBlockEntity.class::isInstance)
                .map(CFRLevelCrossingBlockEntity.class::cast).toList();
    }

    public CFRLevelCrossing.Coverage trackCoverage(ServerLevel level, CFRCrossingGroups.Group group) {
        var members = loadedMembers(level, group);
        for (var member : members) {
            member.refreshTracks(level.getGameTime(), group, members);
        }
        return CFRLevelCrossing.coverage(members.stream().flatMap(member -> member.tracks.stream()).toList());
    }

    private void updateCrossing(long time, CFRCrossingGroups groups, CFRCrossingGroups.Group group,
            List<CFRLevelCrossingBlockEntity> members) {
        CFRCrossingCycle current = cycle;
        boolean hasTrack = false;
        boolean occupied = false;
        long holdUntil = 0;
        for (var member : members) {
            member.lastUpdate = time;
            member.refreshTracks(time, group, members);
            hasTrack |= !member.tracks.isEmpty();
            occupied |= member.isOccupied(groups, time);
            holdUntil = Math.max(holdUntil, member.clearAfter);
            if (member.cycle.warning() && (!current.warning() || member.cycle.start() < current.start())) {
                current = member.cycle;
            }
        }
        if (occupied) {
            holdUntil = time + CLEAR_DELAY;
        }
        CFRCrossingCycle next = current.transition(hasTrack && time < holdUntil, time);
        for (var member : members) {
            member.clearAfter = holdUntil;
            member.publish(next, hasTrack, time);
        }
        if (next.warning() && (time - next.start()) % BELL_INTERVAL == 0) {
            Vec3 center = Vec3.ZERO;
            for (var member : members) {
                center = center.add(Vec3.atCenterOf(member.worldPosition));
            }
            Vec3 bell = center.scale(1.0 / members.size());
            level.playSound(null, bell.x, bell.y + 2, bell.z, CFRSounds.CROSSING_BELL.get(), SoundSource.BLOCKS,
                    0.65F, 1.65F);
        }
    }

    private void refreshTracks(long time, CFRCrossingGroups.Group group, List<CFRLevelCrossingBlockEntity> members) {
        var state = getBlockState();
        Direction direction = state.getValue(CFRLevelCrossingBlock.FACING);
        if (time >= nextScan || direction != facing || graphVersion != Create.RAILWAYS.version || !group.equals(scannedGroup)) {
            var otherPosts = members.stream().filter(member -> member != this)
                    .map(member -> new CFRLevelCrossing.PostOrientation(member.worldPosition,
                            CFRLevelCrossing.frontAxis(member.getBlockState().getValue(CFRLevelCrossingBlock.FACING),
                                    member.settings.facing())))
                    .toList();
            tracks = CFRLevelCrossing.find(level, worldPosition, direction, settings.facing(), otherPosts, group.range());
            scannedGroup = group;
            facing = direction;
            graphVersion = Create.RAILWAYS.version;
            nextScan = time + 20;
        }
    }

    private boolean isOccupied(CFRCrossingGroups groups, long time) {
        boolean occupied = false;
        for (CFRLevelCrossing track : tracks) {
            var previous = previouslyApproaching.getOrDefault(track.rail(), Set.of());
            var detection = track.detect(previous, groups.trainsOn(track.graph(), time));
            occupied |= detection.occupied();
            if (!previous.equals(detection.approaching())) {
                if (detection.approaching().isEmpty()) {
                    previouslyApproaching.remove(track.rail());
                } else {
                    previouslyApproaching.put(track.rail(), detection.approaching());
                }
                setChanged();
            }
        }
        return occupied;
    }

    private void publish(CFRCrossingCycle next, boolean hasTrack, long time) {
        var state = getBlockState();
        boolean warning = next.warning();
        boolean changed = warning != state.getValue(CFRLevelCrossingBlock.POWERED);
        if (changed) {
            level.setBlock(worldPosition, state.setValue(CFRLevelCrossingBlock.POWERED, warning), Block.UPDATE_ALL);
        }
        float angle = tracks.isEmpty() ? 0 : tracks.getFirst().automaticAngle();
        if (changed || !cycle.equals(next) || linked != hasTrack || automaticAngle != angle) {
            cycle = next;
            updateCollisionRegistration();
            linked = hasTrack;
            automaticAngle = angle;
            CFRRailMapIndex.record(this);
            notifyUpdate();
        }
        if (state.getValue(CFRLevelCrossingBlock.BARRIER)) {
            playArmSounds(next, time);
        }
    }

    private void playArmSounds(CFRCrossingCycle next, long time) {
        float target = next.warning() ? 1 : 0;
        if (time == next.motionStart() && next.initialProgress() != target) {
            level.playSound(null, worldPosition, CFRSounds.BARRIER_DRIVE.get(), SoundSource.BLOCKS,
                    0.35F, next.warning() ? 0.76F : 0.86F);
        } else if (time > next.motionStart() && next.progress(time, 0) == target
                && next.progress(time - 1, 0) != target) {
            level.playSound(null, worldPosition, CFRSounds.BARRIER_STOP.get(), SoundSource.BLOCKS, 0.45F, 0.82F);
        }
    }

    public CFRCrossingGroups.Group crossingGroup(ServerLevel serverLevel) {
        return crossingGroup(serverLevel, CFRCrossingGroups.get(serverLevel));
    }

    private CFRCrossingGroups.Group crossingGroup(ServerLevel serverLevel, CFRCrossingGroups groups) {
        if (legacyPartner != null && serverLevel.isLoaded(legacyPartner)) {
            if (serverLevel.getBlockEntity(legacyPartner) instanceof CFRLevelCrossingBlockEntity other
                    && worldPosition.equals(other.legacyPartner)
                    && groups.groupAt(worldPosition, standaloneGroup).posts().size() == 1
                    && groups.groupAt(legacyPartner, other.standaloneGroup).posts().size() == 1) {
                groups.link(worldPosition, other.worldPosition);
                other.legacyPartner = null;
                other.setChanged();
            }
            legacyPartner = null;
            setChanged();
        }
        return groups.groupAt(worldPosition, standaloneGroup);
    }

    public boolean isLinked() {
        return linked;
    }

    public CFRCrossingSettings settings() {
        return settings;
    }

    public float automaticAngle() {
        return automaticAngle;
    }

    public void configure(boolean barrier, CFRCrossingSettings settings) {
        if (this.settings.facing() != settings.facing()) {
            nextScan = 0;
        }
        this.settings = settings;
        setChanged();
        var state = getBlockState();
        if (state.getValue(CFRLevelCrossingBlock.BARRIER) != barrier) {
            level.setBlock(worldPosition, state.setValue(CFRLevelCrossingBlock.BARRIER, barrier), Block.UPDATE_ALL);
        }
        CFRRailMapIndex.record(this);
        notifyUpdate();
    }

    public float armProgress(float partialTick) {
        return cycle.progress(level.getGameTime(), partialTick);
    }

    public VoxelShape barrierCollision() {
        var state = getBlockState();
        if (isRemoved() || !state.getValue(CFRLevelCrossingBlock.BARRIER) || !cycle.warning() || armProgress(0) < 1) {
            return Shapes.empty();
        }
        float yaw = CFRCrossingBarrier.baseYaw(state.getValue(CFRLevelCrossingBlock.FACING))
                + settings.angle(automaticAngle);
        if (!settings.equals(collisionSettings) || yaw != collisionYaw) {
            fence = CFRCrossingBarrier.shape(worldPosition, yaw, settings.rightSide(), settings.length());
            collisionSettings = settings;
            collisionYaw = yaw;
        }
        return fence;
    }

    /** Ponder has no live railway graph, so its timeline supplies the arm position. */
    public void setPreviewArm(float progress) {
        // Ponder stops supplying samples when the arm reaches its endpoint.
        // Hold that endpoint instead of interpolating the final step on every frame.
        previousPreviewArm = progress <= 0 || progress >= 1 ? progress : previewArm;
        previewArm = progress;
    }

    public float previewArmProgress(float partialTick) {
        return Mth.lerp(partialTick, previousPreviewArm, previewArm);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        settings.write(tag);
        var timeline = new CompoundTag();
        cycle.write(timeline);
        tag.put("CrossingCycle", timeline);
        if (clientPacket) {
            tag.putBoolean("Linked", linked);
            tag.putFloat("AutomaticAngle", automaticAngle);
        } else {
            if (legacyPartner != null) {
                tag.putLong("Partner", legacyPartner.asLong());
            }
            var tracked = new ListTag();
            previouslyApproaching.forEach((rail, trains) -> {
                var entry = new CompoundTag();
                entry.putLong("Rail", rail.asLong());
                var ids = new ListTag();
                trains.forEach(id -> ids.add(NbtUtils.createUUID(id)));
                entry.put("Trains", ids);
                tracked.add(entry);
            });
            tag.put("Approaching", tracked);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        settings = CFRCrossingSettings.read(tag);
        cycle = CFRCrossingCycle.read(tag.getCompound("CrossingCycle"));
        if (clientPacket) {
            linked = tag.getBoolean("Linked");
            automaticAngle = tag.getFloat("AutomaticAngle");
        } else {
            legacyPartner = tag.contains("Partner", Tag.TAG_LONG) ? BlockPos.of(tag.getLong("Partner")) : null;
            previouslyApproaching.clear();
            for (Tag item : tag.getList("Approaching", Tag.TAG_COMPOUND)) {
                var entry = (CompoundTag) item;
                var ids = new HashSet<UUID>();
                for (Tag train : entry.getList("Trains", Tag.TAG_INT_ARRAY)) {
                    if (((IntArrayTag) train).size() == 4) {
                        ids.add(NbtUtils.loadUUID(train));
                    }
                }
                if (!ids.isEmpty()) {
                    previouslyApproaching.put(BlockPos.of(entry.getLong("Rail")), ids);
                }
            }
        }
        updateCollisionRegistration();
    }
}
