package ro.cfrsignals.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import ro.cfrsignals.blockentity.CFRTracksideSignBlockEntity;
import ro.cfrsignals.network.CFRNetwork;
import ro.cfrsignals.railway.CFRRailMapIndex;
import ro.cfrsignals.registry.CFRBlocks;

public final class CFRTracksideSignBlock extends BaseEntityBlock implements IWrenchable {
    public static final MapCodec<CFRTracksideSignBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            propertiesCodec(),
            StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(CFRTracksideSignBlock::kind)
    ).apply(instance, CFRTracksideSignBlock::new));
    public static final IntegerProperty ROTATION = IntegerProperty.create("rotation", 0, 7);
    public static final EnumProperty<Mount> MOUNT = EnumProperty.create("mount", Mount.class);
    private final Kind kind;
    private final VoxelShape[][] outlines = new VoxelShape[Mount.values().length][8];

    public CFRTracksideSignBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(ROTATION, 0)
                .setValue(MOUNT, kind == Kind.PLATFORM ? Mount.WALL : Mount.POST));
        for (Mount mount : Mount.values()) {
            Plate plate = kind.plate(mount);
            double front = mount.front;
            for (int rotation = 0; rotation < 8; rotation++) {
                int facing = mount.facing(rotation);
                boolean fullPanel = kind.usesExtendedClickTarget() && mount == Mount.POST;
                var panelShape = turnedBox(facing, 8 - plate.width() / 2, plate.placedBottom(), front,
                        8 + plate.width() / 2, plate.placedTop(), front + plate.depth(), fullPanel);
                VoxelShape support;
                if (mount != Mount.POST) {
                    support = turnedBox(facing, 6, plate.middle() - 1.4, 15, 10, plate.middle() + 1.4, 16);
                } else if (kind == Kind.HALT) {
                    // Keep the base clickable between the two uprights.
                    support = Shapes.or(haltPost(facing, -4.5, plate.placedBottom()),
                            haltPost(facing, 20.5, plate.placedBottom()),
                            turnedBox(facing, 0, 0, front, 16, plate.placedBottom(), front + plate.depth()));
                } else if (kind == Kind.PLATFORM) {
                    support = turnedBox(facing, 7, 0, 6.25, 9, plate.placedBottom(), 7.25);
                } else if (kind.board()) {
                    support = Shapes.or(turnedBox(facing, 0.3, 0, 6.5, 2.1, plate.placedBottom(), 8.5),
                            turnedBox(facing, 13.9, 0, 6.5, 15.7, plate.placedBottom(), 8.5));
                } else {
                    support = turnedBox(facing, kind.distance() ? 4.8 : 6.75, 0, 5.3,
                            kind.distance() ? 11.2 : 9.25, plate.placedBottom(), 10.7);
                }
                outlines[mount.ordinal()][rotation] = Shapes.or(panelShape, support);
            }
        }
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ROTATION, MOUNT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (face.getAxis().isHorizontal() && (kind.requiresSideMount() || !context.isSecondaryUseActive())) {
            BlockPos support = context.getClickedPos().relative(face.getOpposite());
            Mount mount = !kind.station() && needsExtendedBracket(context.getLevel().getBlockState(support))
                    ? Mount.MAST : Mount.WALL;
            BlockState mounted = defaultBlockState().setValue(MOUNT, mount)
                    .setValue(ROTATION, Math.floorMod(face.get2DDataValue() + 2, 4) * 2);
            if (mounted.canSurvive(context.getLevel(), context.getClickedPos())) {
                return mounted;
            }
        }
        if (kind.requiresSideMount()) {
            return null;
        }
        return defaultBlockState().setValue(ROTATION, Math.floorMod(Math.round(context.getRotation() / 45), 8));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Mount mount = state.getValue(MOUNT);
        if (mount == Mount.POST) {
            return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        }
        Direction front = Direction.from2DDataValue(state.getValue(ROTATION) / 2 + 2);
        BlockPos support = pos.relative(front.getOpposite());
        BlockState supportingState = level.getBlockState(support);
        return mount == Mount.MAST ? needsExtendedBracket(supportingState)
                : supportingState.isFaceSturdy(level, support, front);
    }

    private boolean needsExtendedBracket(BlockState state) {
        return isMast(state) || (kind == Kind.PLATFORM && (state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS)));
    }

    private static boolean isMast(BlockState state) {
        return state.is(CFRBlocks.CATENARY_MAST.get()) || state.is(CFRBlocks.CATENARY_GANTRY_COLUMN.get())
                || state.is(CFRBlocks.SIGNAL_POLE.get());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        return state.canSurvive(level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(ROTATION, rotation.rotate(state.getValue(ROTATION), 8));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(ROTATION, mirror.mirror(state.getValue(ROTATION), 8));
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (state.getValue(MOUNT) != Mount.POST) {
            return InteractionResult.PASS;
        }
        if (!context.getLevel().isClientSide) {
            var turned = state.setValue(ROTATION, (state.getValue(ROTATION) + 1) % 8);
            context.getLevel().setBlockAndUpdate(context.getClickedPos(), turned);
            IWrenchable.playRotateSound(context.getLevel(), context.getClickedPos());
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.mayBuild() || player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof CFRTracksideSignBlockEntity sign) {
            CFRNetwork.openTracksideSign(serverPlayer, sign);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CFRTracksideSignBlockEntity(pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (kind.board() && level instanceof ServerLevel serverLevel && !state.is(replacement.getBlock())) {
            CFRRailMapIndex.get(serverLevel).remove(pos);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        // Wide boards use the block entity's larger render bounds at section edges.
        return kind.hasExtendedModel(state.getValue(MOUNT)) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return outlines[state.getValue(MOUNT).ordinal()][state.getValue(ROTATION)];
    }

    private static VoxelShape haltPost(int facing, double x, double height) {
        double radians = Math.toRadians(facing * 45);
        double centerX = 8 + (x - 8) * Math.cos(radians) + 1.375 * Math.sin(radians);
        double centerZ = 8 + (x - 8) * Math.sin(radians) - 1.375 * Math.cos(radians);
        double radius = facing % 2 == 0 ? 0.5 : 0.7071;
        return box(centerX - radius, 0, centerZ - radius, centerX + radius, height, centerZ + radius);
    }

    // The visible panel extends into cells that Minecraft's normal block raycast can skip.
    public static BlockPos pickFreestandingBoard(Player player) {
        var level = player.level();
        Vec3 start = player.getEyePosition();
        Vec3 end = player.pick(player.blockInteractionRange(), 1, false).getLocation();
        var min = BlockPos.containing(Math.min(start.x, end.x), Math.min(start.y, end.y), Math.min(start.z, end.z));
        var max = BlockPos.containing(Math.max(start.x, end.x), Math.max(start.y, end.y), Math.max(start.z, end.z));
        var collision = CollisionContext.of(player);
        BlockPos nearest = null;
        double closest = start.distanceToSqr(end);
        for (var pos : BlockPos.betweenClosed(min.offset(-1, -3, -1), max.offset(1, 0, 1))) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CFRTracksideSignBlock sign) || !sign.kind.usesExtendedClickTarget()
                    || state.getValue(MOUNT) != Mount.POST) {
                continue;
            }
            var hit = state.getShape(level, pos, collision).clip(start, end, pos);
            if (hit != null && start.distanceToSqr(hit.getLocation()) < closest) {
                nearest = pos.immutable();
                closest = start.distanceToSqr(hit.getLocation());
            }
        }
        return nearest;
    }

    static VoxelShape turnedBox(int facing, double x1, double y1, double z1, double x2, double y2, double z2) {
        return turnedBox(facing, x1, y1, z1, x2, y2, z2, false);
    }

    // Approximate diagonals with narrow strips, clipping ordinary outlines to their anchor cell.
    private static VoxelShape turnedBox(int facing, double x1, double y1, double z1, double x2, double y2,
            double z2, boolean fullPanel) {
        double angle = facing * Math.PI / 4;
        double sin = Math.sin(angle), cos = Math.cos(angle);
        VoxelShape shape = Shapes.empty();
        int strips = facing % 2 == 0 ? 1 : (int) Math.ceil(x2 - x1);
        for (int i = 0; i < strips; i++) {
            double left = x1 + (x2 - x1) * i / strips - 8;
            double right = x1 + (x2 - x1) * (i + 1) / strips - 8;
            double low = z1 - 8, high = z2 - 8;
            double minX = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
            for (double x : new double[]{left, right}) {
                for (double z : new double[]{low, high}) {
                    double px = x * cos - z * sin + 8;
                    double pz = x * sin + z * cos + 8;
                    minX = Math.min(minX, px);
                    maxX = Math.max(maxX, px);
                    minZ = Math.min(minZ, pz);
                    maxZ = Math.max(maxZ, pz);
                }
            }
            if (fullPanel) {
                shape = Shapes.or(shape, box(minX, y1, minZ, maxX, y2, maxZ));
            } else if (minX < 16 && maxX > 0 && minZ < 16 && maxZ > 0) {
                shape = Shapes.or(shape, box(Math.max(0, minX), y1, Math.max(0, minZ),
                        Math.min(16, maxX), y2, Math.min(16, maxZ)));
            }
        }
        return shape;
    }

    public enum Mount implements StringRepresentable {
        POST(6), WALL(14), MAST(14);

        public final double front;

        Mount(double front) {
            this.front = front;
        }

        public int facing(int rotation) {
            return this == POST ? rotation : rotation - rotation % 2;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Kind implements StringRepresentable {
        KILOMETRE(new Plate(5, 6, 14, 4), new Plate(5, 6, 14, 1), "32", ""),
        HECTOMETRE(new Plate(5, 3, 10, 4), new Plate(5, 3, 10, 1), "32", "4"),
        GRADIENT(new Plate(10, 24.8, 32, 1, 1.25F), new Plate(10, 7, 16, 1), "8", "750"),
        SPEED(new Plate(8, 25.6, 32, 1, 1.25F), new Plate(8, 8, 16, 1), "60", "0"),
        HALT(new Plate(26, 20, 32, 1.25, 51F / 32), new Plate(46, 2, 16, 1.25),
                new Plate(14, 8, 15, 1), "NEPTUN", ""),
        STATION(new Plate(44, 23.25, 29.75, 1.25, 1.375F), new Plate(46, 3.5, 12.5, 1.25),
                new Plate(15.5, 9, 15, 1), "TIMIȘOARA EST", ""),
        STATION_BLUE(STATION.post, new Plate(46, 1, 15, 1.25), STATION.mast, "MANGALIA", ""),
        PLATFORM(new Plate(20, 21, 32, 1.25), new Plate(20, 3.5, 12.5, 1.25),
                new Plate(16, 3.5, 12.5, 1.25), "1", "0");

        public static final int MAX_TEXT = 32;
        private final Plate post;
        private final Plate wall;
        private final Plate mast;
        public final String defaultFirst;
        public final String defaultSecond;

        Kind(Plate post, Plate mounted, String defaultFirst, String defaultSecond) {
            this(post, mounted, mounted, defaultFirst, defaultSecond);
        }

        Kind(Plate post, Plate wall, Plate mast, String defaultFirst, String defaultSecond) {
            this.post = post;
            this.wall = wall;
            this.mast = mast;
            this.defaultFirst = defaultFirst;
            this.defaultSecond = defaultSecond;
        }

        public boolean board() {
            return station() || this == HALT;
        }

        public boolean station() {
            return this == STATION || this == STATION_BLUE;
        }

        private boolean requiresSideMount() {
            return station() || this == PLATFORM;
        }

        public boolean hasExtendedModel(Mount mount) {
            return board() || this == PLATFORM || plate(mount).modelScaleY() != 1;
        }

        private boolean usesExtendedClickTarget() {
            return this == HALT || this == PLATFORM;
        }

        public boolean distance() {
            return this == KILOMETRE || this == HECTOMETRE;
        }

        public boolean twoFields() {
            return this == HECTOMETRE || this == GRADIENT || this == SPEED || this == PLATFORM;
        }

        public Plate plate(Mount mount) {
            return switch (mount) {
                case POST -> post;
                case WALL -> wall;
                case MAST -> mast;
            };
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    // Scale the baked post model at render time so its elements stay within Minecraft's model bounds.
    public record Plate(double width, double bottom, double top, double depth, float modelScaleY) {
        private Plate(double width, double bottom, double top, double depth) {
            this(width, bottom, top, depth, 1);
        }

        public double placedBottom() {
            return bottom * modelScaleY;
        }

        public double placedTop() {
            return top * modelScaleY;
        }

        public double middle() {
            return (placedTop() + placedBottom()) / 2;
        }

        public double height() {
            return placedTop() - placedBottom();
        }
    }
}
