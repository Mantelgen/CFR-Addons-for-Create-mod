package ro.cfrsignals.block;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CFRCatenaryGantryBlock extends Block implements IWrenchable {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    protected static final BooleanProperty SUPPORTED = BooleanProperty.create("supported");
    private static final BooleanProperty MIRRORED = BooleanProperty.create("mirrored");
    private static final double BEAM_TOP = 31.45;
    private static final double BEAM_BOTTOM = 12.8;
    private static final double BEAM_EDGE = 4.1;
    private static final double HANGER_LENGTH_SCALE = 2.15;
    private static final double HANGER_WIDTH_SCALE = 1.22;
    private static final VoxelShape BEAM_X = box(0, BEAM_BOTTOM, BEAM_EDGE, 16, BEAM_TOP, 16 - BEAM_EDGE);
    private static final VoxelShape BEAM_Z = box(BEAM_EDGE, BEAM_BOTTOM, 0, 16 - BEAM_EDGE, BEAM_TOP, 16);
    private static final VoxelShape HANGER_EAST = hangerShape(Direction.EAST);
    private static final VoxelShape HANGER_SOUTH = hangerShape(Direction.SOUTH);
    private static final VoxelShape HANGER_WEST = hangerShape(Direction.WEST);
    private static final VoxelShape HANGER_NORTH = hangerShape(Direction.NORTH);
    private static final VoxelShape MAST_NECK = box(6.3, 0, 6.56, 9.7, 11.5, 9.44);
    private static final VoxelShape SHOE = Shapes.or(MAST_NECK, box(4.1, 11.5, 4.1, 11.9, BEAM_BOTTOM, 11.9));
    private static final VoxelShape SUPPORTED_X = Shapes.or(BEAM_X, SHOE);
    private static final VoxelShape SUPPORTED_Z = Shapes.or(BEAM_Z, SHOE);
    private final boolean hanger;

    protected CFRCatenaryGantryBlock(Properties properties) {
        this(properties, false);
    }

    private CFRCatenaryGantryBlock(Properties properties, boolean hanger) {
        super(properties);
        this.hanger = hanger;
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.X).setValue(SUPPORTED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, SUPPORTED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction.Axis axis = context.getClickedFace().getAxis();
        BlockState below = context.getLevel().getBlockState(context.getClickedPos().below());
        if (axis.isVertical()) {
            axis = context.getHorizontalDirection().getAxis();
            if (below.getBlock() instanceof CFRCatenaryBlock) {
                int rotation = below.getValue(CFRCatenaryBlock.ROTATION);
                axis = rotation % 4 < 2 ? Direction.Axis.X : Direction.Axis.Z;
            }
        }
        BlockState state = defaultBlockState().setValue(AXIS, axis)
                .setValue(SUPPORTED, below.getBlock() instanceof CFRCatenaryBlock);
        if (hanger) {
            Direction direction = context.getClickedFace().getAxis().isHorizontal()
                    ? context.getClickedFace() : context.getHorizontalDirection();
            state = state.setValue(MIRRORED, direction.getAxis() == axis
                    && direction.getAxisDirection() == Direction.AxisDirection.NEGATIVE);
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN ? state.setValue(SUPPORTED, neighbor.getBlock() instanceof CFRCatenaryBlock)
                : state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        if (hanger) {
            return withArmDirection(state, rotation.rotate(armDirection(state)));
        }
        return switch (rotation) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.cycle(AXIS);
            default -> state;
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return hanger ? withArmDirection(state, mirror.mirror(armDirection(state))) : state;
    }

    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction targetedFace) {
        return rotate(state, Rotation.CLOCKWISE_90);
    }

    private static Direction armDirection(BlockState state) {
        return Direction.fromAxisAndDirection(state.getValue(AXIS), state.getValue(MIRRORED)
                ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE);
    }

    private static BlockState withArmDirection(BlockState state, Direction direction) {
        return state.setValue(AXIS, direction.getAxis())
                .setValue(MIRRORED, direction.getAxisDirection() == Direction.AxisDirection.NEGATIVE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!hanger || state.getValue(SUPPORTED)) {
            return getCollisionShape(state, level, pos, context);
        }
        return switch (armDirection(state)) {
            case EAST -> HANGER_EAST;
            case SOUTH -> HANGER_SOUTH;
            case WEST -> HANGER_WEST;
            case NORTH -> HANGER_NORTH;
            default -> getCollisionShape(state, level, pos, context);
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(SUPPORTED)) {
            return state.getValue(AXIS) == Direction.Axis.X ? SUPPORTED_X : SUPPORTED_Z;
        }
        return state.getValue(AXIS) == Direction.Axis.X ? BEAM_X : BEAM_Z;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (hanger && CFRCatenaryHolderMount.accepts(stack)) {
            return CFRCatenaryHolderMount.mount(stack, level, new CFRCatenarySocket(pos.below(), Vec3.ZERO),
                    player, hand);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static VoxelShape hangerShape(Direction direction) {
        // The hanger extends sideways from the centered contact wire socket.
        return Shapes.or(direction.getAxis() == Direction.Axis.X ? BEAM_X : BEAM_Z,
                armBox(direction, -9.1, 11.35, 3.8, -1.6, 13.45, 12.2),
                armBox(direction, -7.75, -15.95, 6.25, -2.85, 11.98, 9.75),
                armBox(direction, -3.2, 8.35, 6.7, 9.4, 11, 9.3),
                armBox(direction, -5.8, -15.2, 7.15, -1.25, -7.2, 8.85),
                armBox(direction, -1.75, -8.3, 7.15, 3.35, 1, 8.85),
                armBox(direction, 2.85, -0.5, 7.15, 8.85, 10.1, 8.85),
                armBox(direction, -1.9, -8.8, 7.3, 8.7, -7.5, 8.7),
                armBox(direction, 2.5, -8.8, 7.4, 8.9, 0.7, 8.6),
                armBox(direction, 6.5, -16, 6.6, 9.5, -8.05, 9.4));
    }

    private static VoxelShape armBox(Direction direction, double from, double minY, double acrossMin,
            double to, double maxY, double acrossMax) {
        from = 8 + (from - 8) * HANGER_LENGTH_SCALE;
        to = 8 + (to - 8) * HANGER_LENGTH_SCALE;
        acrossMin = 8 + (acrossMin - 8) * HANGER_WIDTH_SCALE;
        acrossMax = 8 + (acrossMax - 8) * HANGER_WIDTH_SCALE;
        boolean reversed = direction.getAxisDirection() == Direction.AxisDirection.NEGATIVE;
        if (reversed) {
            return direction.getAxis() == Direction.Axis.X
                    ? box(16 - to, minY, 16 - acrossMax, 16 - from, maxY, 16 - acrossMin)
                    : box(acrossMin, minY, 16 - to, acrossMax, maxY, 16 - from);
        }
        return direction.getAxis() == Direction.Axis.X
                ? box(from, minY, acrossMin, to, maxY, acrossMax)
                : box(16 - acrossMax, minY, from, 16 - acrossMin, maxY, to);
    }

    public static final class Hanger extends CFRCatenaryGantryBlock {
        public Hanger(Properties properties) {
            super(properties, true);
            registerDefaultState(defaultBlockState().setValue(MIRRORED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(MIRRORED);
        }
    }
}
