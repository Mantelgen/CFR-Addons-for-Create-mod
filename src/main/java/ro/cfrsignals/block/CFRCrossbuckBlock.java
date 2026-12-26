package ro.cfrsignals.block;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CFRCrossbuckBlock extends DoublePlantBlock implements IWrenchable {
    public static final MapCodec<CFRCrossbuckBlock> CODEC = simpleCodec(CFRCrossbuckBlock::new);
    public static final IntegerProperty ROTATION = IntegerProperty.create("rotation", 0, 7);
    private static final VoxelShape POLE = Block.box(7, 0, 7, 9, 16, 9);
    private static final VoxelShape TOP_POLE = Block.box(7, 0, 7, 9, 13, 9);
    private static final VoxelShape NORTH_SOUTH = Shapes.or(TOP_POLE, Block.box(0, 8, 6, 16, 16, 10));
    private static final VoxelShape EAST_WEST = Shapes.or(TOP_POLE, Block.box(6, 8, 0, 10, 16, 16));
    private static final VoxelShape DIAGONAL_NE_SW = diagonalShape(false);
    private static final VoxelShape DIAGONAL_NW_SE = diagonalShape(true);

    public CFRCrossbuckBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ROTATION, 0));
    }

    @Override
    public MapCodec<CFRCrossbuckBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROTATION);
    }

    @Override
    protected boolean mayPlaceOn(BlockState ground, BlockGetter level, BlockPos pos) {
        return ground.isFaceSturdy(level, pos, Direction.UP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) {
            return null;
        }
        return state.setValue(ROTATION, Math.floorMod(Math.round(context.getRotation() / 45F), 8));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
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
        return switch (state.getValue(ROTATION) % 4) {
            case 0 -> NORTH_SOUTH;
            case 1 -> DIAGONAL_NW_SE;
            case 2 -> EAST_WEST;
            default -> DIAGONAL_NE_SW;
        };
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
        var half = state.getValue(HALF);
        BlockPos otherPos = pos.relative(half.getDirectionToOther());
        BlockState other = level.getBlockState(otherPos);
        if (!other.is(this) || other.getValue(HALF) != half.getOtherHalf()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            int rotation = (state.getValue(ROTATION) + 1) % 8;
            level.setBlock(pos, state.setValue(ROTATION, rotation), Block.UPDATE_CLIENTS);
            level.setBlock(otherPos, other.setValue(ROTATION, rotation), Block.UPDATE_CLIENTS);
            IWrenchable.playRotateSound(level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
