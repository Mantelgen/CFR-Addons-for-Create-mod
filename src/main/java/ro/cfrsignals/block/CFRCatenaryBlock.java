package ro.cfrsignals.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import ro.cfrsignals.blockentity.CFRCantileverBlockEntity;

public class CFRCatenaryBlock extends Block implements IWrenchable {
    public enum Part { FOOTING, MAST, CANTILEVER, DOUBLE_CANTILEVER }

    public static final IntegerProperty ROTATION = IntegerProperty.create("rotation", 0, 7);
    public static final BooleanProperty COUNTERWEIGHTED = BooleanProperty.create("counterweighted");
    public static final BooleanProperty WEIGHT_STACK = BooleanProperty.create("weight_stack");
    // Store reach in half tiles so an arm can land at a diagonal track seam.
    private static final int MIN_REACH = 1;
    private static final int MAX_REACH = 10;
    private static final int DEFAULT_REACH = 6;
    public static final IntegerProperty REACH = IntegerProperty.create("reach", MIN_REACH, MAX_REACH);
    public static final IntegerProperty OPPOSITE_REACH = IntegerProperty.create("opposite_reach", MIN_REACH, MAX_REACH);
    private static final double LOWER_MOUNT_Y = 4.8;
    private static final double BOOM_Y = 34.8;
    private static final double STEADY_ARM_Y = 17.6;
    private static final double MAST_TOP_Y = 45.8;
    private static final double MAST_HALF_WIDTH = 1.7;
    private static final VoxelShape MAST = mastShape(16);
    private static final VoxelShape CANTILEVER_COLLISION = mastShape(30);
    private static final VoxelShape CANTILEVER_MAST = mastShape(MAST_TOP_Y);
    private static final VoxelShape FOOTING = Shapes.or(MAST,
            Block.box(1.35, 0, 3.9, 14.65, 2.85, 12.1), Block.box(3.9, 0, 1.35, 12.1, 2.85, 14.65),
            Block.box(2.45, 2.85, 2.45, 13.55, 3.55, 13.55), Block.box(3.08, 3.55, 3.32, 12.92, 4.45, 12.68));
    private static final VoxelShape[][] CANTILEVERS = cantileverShapes();
    private static final VoxelShape[] UPPER_ARMS = upperArmShapes();
    private static final VoxelShape[] WEIGHTS = weightShapes();
    private static final Map<BlockState, VoxelShape> OUTLINES = new ConcurrentHashMap<>();
    private final Part part;

    public CFRCatenaryBlock(Properties properties, Part part) {
        super(properties);
        this.part = part;
        BlockState state = defaultBlockState().setValue(ROTATION, 0).setValue(COUNTERWEIGHTED, false);
        if (state.hasProperty(REACH)) {
            state = state.setValue(REACH, DEFAULT_REACH);
        }
        if (state.hasProperty(OPPOSITE_REACH)) {
            state = state.setValue(OPPOSITE_REACH, DEFAULT_REACH);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ROTATION, COUNTERWEIGHTED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState below = context.getLevel().getBlockState(context.getClickedPos().below());
        boolean onMast = part != Part.FOOTING && below.getBlock() instanceof CFRCatenaryBlock;
        int rotation = onMast
                ? below.getValue(ROTATION) : Math.floorMod(Math.round((context.getRotation() - 270) / 45), 8);
        return defaultBlockState().setValue(ROTATION, rotation)
                .setValue(COUNTERWEIGHTED, onMast && below.getValue(COUNTERWEIGHTED));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return withRotation(state, rotation.rotate(state.getValue(ROTATION), 8));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        // Rotation zero points east. Vanilla's mirror indices start at south.
        int index = (state.getValue(ROTATION) + 6) % 8;
        return withRotation(state, (mirror.mirror(index, 8) + 2) % 8);
    }

    private static BlockState withRotation(BlockState state, int rotation) {
        BlockState rotated = state.setValue(ROTATION, rotation);
        if (rotation % 2 == 0) {
            if (rotated.hasProperty(REACH) && rotated.getValue(REACH) == MIN_REACH) {
                rotated = rotated.setValue(REACH, 2);
            }
            if (rotated.hasProperty(OPPOSITE_REACH) && rotated.getValue(OPPOSITE_REACH) == MIN_REACH) {
                rotated = rotated.setValue(OPPOSITE_REACH, 2);
            }
        }
        return rotated;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            BlockPos pos = context.getClickedPos();
            int rotation = (state.getValue(ROTATION) + 1) % 8;
            if (!turnColumn(level, pos, rotation, context.getPlayer())) {
                return InteractionResult.FAIL;
            }
            IWrenchable.playRotateSound(level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.mayBuild() || !level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        if (!state.hasProperty(REACH)) {
            return player.isShiftKeyDown() ? toggleCounterweights(level, pos, player, state) : InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            IntegerProperty property = part == Part.DOUBLE_CANTILEVER && oppositeSide(state, pos, player, hit)
                    ? OPPOSITE_REACH : REACH;
            int current = state.getValue(property);
            int direction = player.isShiftKeyDown() ? -1 : 1;
            int minimum = state.getValue(ROTATION) % 2 == 0 ? 2 : MIN_REACH;
            int reach = Math.clamp(current + direction, minimum, MAX_REACH);
            if (reach != current) {
                BlockState changed = state.setValue(property, reach);
                if (!CFRCatenaryHolderMount.adjust(level, player, pos, state, changed)) {
                    return InteractionResult.FAIL;
                }
                level.setBlock(pos, changed, Block.UPDATE_CLIENTS);
                IWrenchable.playRotateSound(level, pos);
            }
            String tiles = reach % 2 == 0 ? Integer.toString(reach / 2) : Double.toString(reach / 2.0);
            player.displayClientMessage(Component.translatable("catenary.cfrsignals.reach", tiles), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static boolean oppositeSide(BlockState state, BlockPos pos, Player player, BlockHitResult hit) {
        double angle = state.getValue(ROTATION) * Math.PI / 4;
        Vec3 arm = new Vec3(Math.cos(angle), 0, Math.sin(angle));
        Vec3 center = Vec3.atCenterOf(pos);
        double side = hit.getLocation().subtract(center).dot(arm);
        return (Math.abs(side) >= 0.06 ? side : player.position().subtract(center).dot(arm)) < 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (part == Part.CANTILEVER || part == Part.DOUBLE_CANTILEVER) {
            lines.add(Component.translatable("catenary.cfrsignals.reach_control").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("catenary.cfrsignals.auxiliary_control").withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("catenary.cfrsignals.counterweight_control").withStyle(ChatFormatting.GRAY));
        }
        if (part == Part.DOUBLE_CANTILEVER) {
            lines.add(Component.translatable("catenary.cfrsignals.side_control").withStyle(ChatFormatting.GRAY));
        }
    }

    private InteractionResult toggleCounterweights(Level level, BlockPos origin, Player player, BlockState state) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        List<BlockPos> column = column(level, origin);
        boolean weighted = !state.getValue(COUNTERWEIGHTED)
                || state.hasProperty(WEIGHT_STACK) && !state.getValue(WEIGHT_STACK);
        for (BlockPos pos : column) {
            if (!level.mayInteract(player, pos)) {
                return InteractionResult.FAIL;
            }
        }
        for (BlockPos pos : column) {
            BlockState piece = level.getBlockState(pos);
            boolean active = weighted && pos.getY() >= origin.getY();
            BlockState updated = piece.setValue(COUNTERWEIGHTED, active);
            if (updated.hasProperty(WEIGHT_STACK)) {
                updated = updated.setValue(WEIGHT_STACK, active && pos.equals(origin));
            }
            level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
        }
        player.displayClientMessage(Component.translatable(weighted ? "catenary.cfrsignals.counterweights_on"
                : "catenary.cfrsignals.counterweights_off"), true);
        IWrenchable.playRotateSound(level, origin);
        return InteractionResult.CONSUME;
    }

    private boolean turnColumn(Level level, BlockPos origin, int rotation, Player player) {
        List<BlockPos> column = column(level, origin);
        var moves = new ArrayList<CFRCatenaryHolderMount.Move>();
        for (BlockPos pos : column) {
            BlockState state = level.getBlockState(pos);
            if (state.hasProperty(REACH)
                    && !CFRCatenaryHolderMount.collectMoves(level, player, pos, state, withRotation(state, rotation),
                            moves)) {
                return false;
            }
        }
        if (!CFRCatenaryHolderMount.applyMoves(level, player, moves)) {
            return false;
        }
        for (BlockPos pos : column) {
            level.setBlock(pos, withRotation(level.getBlockState(pos), rotation), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    private List<BlockPos> column(Level level, BlockPos origin) {
        var column = new ArrayList<BlockPos>();
        column.add(origin);
        collectColumn(level, origin, Direction.UP, column);
        if (part != Part.FOOTING) {
            collectColumn(level, origin, Direction.DOWN, column);
        }
        return column;
    }

    private static void collectColumn(Level level, BlockPos origin, Direction direction, List<BlockPos> column) {
        for (BlockPos pos = origin.relative(direction); !level.isOutsideBuildHeight(pos); pos = pos.relative(direction)) {
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CFRCatenaryBlock piece)
                    || direction == Direction.UP && piece.part == Part.FOOTING) {
                break;
            }
            column.add(pos);
            if (piece.part == Part.FOOTING) {
                break;
            }
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (part) {
            case FOOTING -> footingShape(state);
            case MAST -> mastShape(state);
            case CANTILEVER, DOUBLE_CANTILEVER ->
                    OUTLINES.computeIfAbsent(state.setValue(COUNTERWEIGHTED, false), CFRCatenaryBlock::outline);
        };
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (part) {
            case FOOTING -> footingShape(state);
            case MAST -> mastShape(state);
            case CANTILEVER, DOUBLE_CANTILEVER -> CANTILEVER_COLLISION;
        };
    }

    private static VoxelShape footingShape(BlockState state) {
        return state.getValue(COUNTERWEIGHTED) ? Shapes.or(FOOTING, WEIGHTS[state.getValue(ROTATION)]) : FOOTING;
    }

    private static VoxelShape mastShape(BlockState state) {
        return state.getValue(WEIGHT_STACK) ? Shapes.or(MAST, WEIGHTS[state.getValue(ROTATION)]) : MAST;
    }

    private static VoxelShape[] weightShapes() {
        VoxelShape[] shapes = new VoxelShape[8];
        for (int rotation = 0; rotation < shapes.length; rotation++) {
            // The tensioning gear runs along the track, clear of the second boom on a double cantilever.
            double angle = (rotation + 2) * Math.PI / 4;
            var shorter = weightShape(angle, 4.65, 1.1, 12.1);
            var taller = weightShape(angle, 11.35, 2.5, 14.6);
            shapes[rotation] = Shapes.or(shorter, taller);
        }
        return shapes;
    }

    private static VoxelShape weightShape(double angle, double z, double bottom, double top) {
        double x = -7.5;
        double depth = z - 8;
        double cx = 8 + x * Math.cos(angle) - depth * Math.sin(angle);
        double cz = 8 + x * Math.sin(angle) + depth * Math.cos(angle);
        double radius = 2.6;
        return Block.box(cx - radius, bottom, cz - radius, cx + radius, top, cz + radius);
    }

    private static VoxelShape cantileverShape(int reach, int rotation) {
        int effectiveReach = rotation % 2 == 0 ? Math.max(2, reach) : reach;
        return CANTILEVERS[effectiveReach - MIN_REACH][rotation];
    }

    public static boolean isUpperArm(BlockState state, BlockHitResult hit) {
        return UPPER_ARMS[state.getValue(ROTATION)].bounds().move(hit.getBlockPos())
                .inflate(0.001).contains(hit.getLocation());
    }

    private static VoxelShape outline(BlockState state) {
        int rotation = state.getValue(ROTATION);
        VoxelShape arm = cantileverShape(state.getValue(REACH), rotation);
        if (state.hasProperty(OPPOSITE_REACH)) {
            VoxelShape opposite = cantileverShape(state.getValue(OPPOSITE_REACH), (rotation + 4) % 8);
            arm = Shapes.joinUnoptimized(arm, opposite, BooleanOp.OR);
        }
        return Shapes.joinUnoptimized(arm, UPPER_ARMS[rotation], BooleanOp.OR);
    }

    private static VoxelShape[] upperArmShapes() {
        VoxelShape[] shapes = new VoxelShape[8];
        for (int rotation = 0; rotation < shapes.length; rotation++) {
            double angle = rotation * Math.PI / 4;
            // The one short support is opposite the primary boom, including on double cantilevers.
            int segments = rotation % 2 == 0 ? 1 : 6;
            VoxelShape arm = Shapes.empty();
            for (int segment = 0; segment < segments; segment++) {
                double start = 1.6 + 14.7 * segment / segments;
                double end = 1.6 + 14.7 * (segment + 1) / segments;
                arm = Shapes.joinUnoptimized(arm, armSection(-Math.cos(angle), -Math.sin(angle), start, end,
                        40.7, 42.7, 0.85), BooleanOp.OR);
            }
            shapes[rotation] = arm.optimize();
        }
        return shapes;
    }

    private static VoxelShape[][] cantileverShapes() {
        VoxelShape[][] shapes = new VoxelShape[MAX_REACH - MIN_REACH + 1][];
        for (int reach = MIN_REACH; reach <= MAX_REACH; reach++) {
            shapes[reach - MIN_REACH] = cantileverShapes(reach);
        }
        return shapes;
    }

    private static VoxelShape[] cantileverShapes(int reach) {
        VoxelShape[] shapes = new VoxelShape[8];
        for (int rotation = 0; rotation < shapes.length; rotation++) {
            double angle = rotation * Math.PI / 4;
            // Count diagonal tiles along both horizontal axes, as in the baked model.
            double dx = reach / 2.0 * Math.round(Math.cos(angle));
            double dz = reach / 2.0 * Math.round(Math.sin(angle));
            double armLength = Math.hypot(dx, dz);
            double mount = MAST_HALF_WIDTH / armLength;
            double segmentLength = (16 - mount) / 8;
            double braceAnchor = 1.5 / armLength;
            double braceEnd = 16 - Math.min(4.2 / armLength, (16 - braceAnchor) * 0.135);
            double braceSpan = braceEnd - braceAnchor;
            double braceRise = BOOM_Y - LOWER_MOUNT_Y;
            double steadyStart = braceAnchor + braceSpan * (STEADY_ARM_Y - LOWER_MOUNT_Y) / braceRise;
            VoxelShape shape = CANTILEVER_MAST;
            for (int segment = 0; segment < 8; segment++) {
                double start = mount + segment * segmentLength;
                double end = start + segmentLength;
                shape = Shapes.joinUnoptimized(shape,
                        armSection(dx, dz, start, end, BOOM_Y - 1.6, BOOM_Y + 1.6, 1.9), BooleanOp.OR);
                if (start < braceEnd) {
                    double braceBottom = LOWER_MOUNT_Y + braceRise * (start - braceAnchor) / braceSpan;
                    double braceTop = LOWER_MOUNT_Y + braceRise * (Math.min(end, braceEnd) - braceAnchor) / braceSpan;
                    shape = Shapes.joinUnoptimized(shape, armSection(dx, dz, start, Math.min(end, braceEnd),
                            braceBottom - 1.9, braceTop + 1.9, 1.9), BooleanOp.OR);
                }
                if (end > steadyStart) {
                    shape = Shapes.joinUnoptimized(shape, armSection(dx, dz, Math.max(start, steadyStart), end,
                            STEADY_ARM_Y - 1.2, STEADY_ARM_Y + 1.2, 1.2), BooleanOp.OR);
                }
            }
            shape = Shapes.joinUnoptimized(shape,
                    armSection(dx, dz, 15, 17, 15.65, STEADY_ARM_Y + 1, 2), BooleanOp.OR);
            shapes[rotation] = Shapes.joinUnoptimized(shape,
                    armSection(dx, dz, 15, 17, BOOM_Y - 1.6, 41.4, 2), BooleanOp.OR).optimize();
        }
        return shapes;
    }

    private static VoxelShape mastShape(double height) {
        return Block.box(8 - MAST_HALF_WIDTH, 0, 8 - MAST_HALF_WIDTH,
                8 + MAST_HALF_WIDTH, height, 8 + MAST_HALF_WIDTH);
    }

    private static VoxelShape armSection(double dx, double dz, double start, double end,
            double minY, double maxY, double halfWidth) {
        double startX = 8 + dx * start;
        double startZ = 8 + dz * start;
        double endX = 8 + dx * end;
        double endZ = 8 + dz * end;
        return Block.box(Math.min(startX, endX) - halfWidth, minY, Math.min(startZ, endZ) - halfWidth,
                Math.max(startX, endX) + halfWidth, maxY, Math.max(startZ, endZ) + halfWidth);
    }

    public static final class Mast extends CFRCatenaryBlock {
        public Mast(Properties properties) {
            super(properties, Part.MAST);
            registerDefaultState(defaultBlockState().setValue(WEIGHT_STACK, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(WEIGHT_STACK);
        }
    }

    public static class Cantilever extends CFRCatenaryBlock implements EntityBlock {
        public Cantilever(Properties properties) {
            this(properties, Part.CANTILEVER);
        }

        protected Cantilever(Properties properties, Part part) {
            super(properties, part);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new CFRCantileverBlockEntity(pos, state);
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
            if (!state.is(replacement.getBlock()) && !level.isClientSide
                    && level.getBlockEntity(pos) instanceof CFRCantileverBlockEntity arm) {
                arm.disconnect();
            }
            super.onRemove(state, level, pos, replacement, moving);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(REACH);
        }
    }

    public static final class DoubleCantilever extends Cantilever {
        public DoubleCantilever(Properties properties) {
            super(properties, Part.DOUBLE_CANTILEVER);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(OPPOSITE_REACH);
        }
    }
}
