package ro.cfrsignals.block;

import java.util.List;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CFRCrossbuckBlock extends Block implements IWrenchable {
    private static final int HEIGHT = 3;
    private static final int MAX_SAVED_HEIGHT = 6;
    public static final MapCodec<CFRCrossbuckBlock> CODEC = simpleCodec(CFRCrossbuckBlock::new);
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final IntegerProperty ROTATION = IntegerProperty.create("rotation", 0, 7);
    public static final IntegerProperty SECTION = IntegerProperty.create("section", 0, MAX_SAVED_HEIGHT - 1);
    public static final BooleanProperty STOP = BooleanProperty.create("stop");
    private static final VoxelShape POLE = Block.box(7, 0, 7, 9, 16, 9);
    private static final VoxelShape TOP_POLE = Block.box(7, 0, 7, 9, 13, 9);
    private static final VoxelShape NORTH_SOUTH = Shapes.or(TOP_POLE, Block.box(0, 8, 6, 16, 16, 10));
    private static final VoxelShape EAST_WEST = Shapes.or(TOP_POLE, Block.box(6, 8, 0, 10, 16, 16));
    private static final VoxelShape DIAGONAL_NE_SW = diagonalShape(false);
    private static final VoxelShape DIAGONAL_NW_SE = diagonalShape(true);
    private static final VoxelShape STOP_PLATE = Block.box(4, 0, 4, 12, 7, 12);

    public CFRCrossbuckBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(ROTATION, 0).setValue(SECTION, 0).setValue(STOP, false));
    }

    @Override
    public MapCodec<CFRCrossbuckBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF, ROTATION, SECTION, STOP);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return section(state) != 0 || level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        if (section(state) == 0 && direction == Direction.DOWN && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!canSurvive(defaultBlockState(), level, pos) || level.isOutsideBuildHeight(pos.above(HEIGHT - 1))) {
            return null;
        }
        for (int section = 1; section < HEIGHT; section++) {
            if (!level.getBlockState(pos.above(section)).canBeReplaced(context)) {
                return null;
            }
        }
        return defaultBlockState().setValue(ROTATION, Math.floorMod(Math.round(context.getRotation() / 45F), 8));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        writePost(level, pos, 1, HEIGHT, state.getValue(ROTATION), false);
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            return POLE;
        }
        VoxelShape head = switch (state.getValue(ROTATION) % 4) {
            case 0 -> NORTH_SOUTH;
            case 1 -> DIAGONAL_NW_SE;
            case 2 -> EAST_WEST;
            default -> DIAGONAL_NE_SW;
        };
        return state.getValue(STOP) ? Shapes.or(head, STOP_PLATE) : head;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? POLE : TOP_POLE;
    }

    private static VoxelShape diagonalShape(boolean sameAxisDirection) {
        VoxelShape shape = TOP_POLE;
        for (int x = 0; x < 16; x += 2) {
            int z = sameAxisDirection ? x : 14 - x;
            shape = Shapes.or(shape, Block.box(x, 8, Math.max(0, z - 1), x + 2, 16, Math.min(16, z + 3)));
        }
        return shape;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockPos base = pos.below(section(state));
        int height = postHeight(level, base);
        if (height == 0) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            BlockState head = level.getBlockState(base.above(height - 1));
            int rotation = (head.getValue(ROTATION) + 1) % 8;
            updatePost(level, base, height, rotation, head.getValue(STOP));
            IWrenchable.playRotateSound(level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()
                || !player.mayBuild() || !level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            BlockPos base = pos.below(section(state));
            int height = postHeight(level, base);
            if (height == 0) {
                return InteractionResult.PASS;
            }
            BlockState head = level.getBlockState(base.above(height - 1));
            boolean stop = !head.getValue(STOP);
            updatePost(level, base, height, head.getValue(ROTATION), stop);
            player.displayClientMessage(Component.translatable(
                    stop ? "crossbuck.cfrsignals.stop_on" : "crossbuck.cfrsignals.stop_off"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("crossbuck.cfrsignals.stop_control").withStyle(ChatFormatting.GRAY));
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER && section(state) != HEIGHT - 1;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int height = section(state) + 1;
        BlockPos base = pos.below(height - 1);
        if (postHeight(level, base) == height) {
            updatePost(level, base, height, state.getValue(ROTATION), state.getValue(STOP));
        }
    }

    private void updatePost(Level level, BlockPos base, int oldHeight, int rotation, boolean stop) {
        // Old two-block posts can only grow when the extra space is available.
        BlockPos newHead = base.above(HEIGHT - 1);
        int height = oldHeight < HEIGHT && (level.isOutsideBuildHeight(newHead) || !level.isEmptyBlock(newHead))
                ? oldHeight : HEIGHT;
        writePost(level, base, 0, height, rotation, stop);
        for (int section = oldHeight - 1; section >= height; section--) {
            level.removeBlock(base.above(section), false);
        }
    }

    private void writePost(Level level, BlockPos base, int start, int height, int rotation, boolean stop) {
        for (int section = start; section < height; section++) {
            boolean head = section == height - 1;
            level.setBlock(base.above(section), defaultBlockState().setValue(SECTION, section)
                    .setValue(HALF, head ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER)
                    .setValue(ROTATION, rotation).setValue(STOP, head && stop), Block.UPDATE_ALL);
        }
    }

    private static int section(BlockState state) {
        int section = state.getValue(SECTION);
        // Old two-block crossbucks have no saved section property on their upper half.
        return section == 0 && state.getValue(HALF) == DoubleBlockHalf.UPPER ? 1 : section;
    }

    private int postHeight(BlockGetter level, BlockPos base) {
        for (int section = 0; section < MAX_SAVED_HEIGHT; section++) {
            BlockState part = level.getBlockState(base.above(section));
            if (!part.is(this) || section(part) != section) {
                break;
            }
            if (part.getValue(HALF) == DoubleBlockHalf.UPPER) {
                return section + 1;
            }
        }
        return 0;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!level.isClientSide && !replacement.is(this)) {
            int removed = section(state);
            BlockPos base = pos.below(removed);
            int remainingHeight = postHeight(level, base);
            // A resized post already has a new head below any trimmed section.
            if (remainingHeight == 0 || remainingHeight > removed) {
                for (int section = 0; section < MAX_SAVED_HEIGHT; section++) {
                    BlockPos partPos = base.above(section);
                    BlockState part = level.getBlockState(partPos);
                    if (part.is(this) && section(part) == section) {
                        level.removeBlock(partPos, moving);
                    }
                }
            }
        }
        super.onRemove(state, level, pos, replacement, moving);
    }
}
