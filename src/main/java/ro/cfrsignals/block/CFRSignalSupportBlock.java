package ro.cfrsignals.block;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import ro.cfrsignals.signal.CFRSignalAssembly;

public abstract class CFRSignalSupportBlock extends Block implements IWrenchable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    // Keep the structural direction for assembly checks. Rotation turns the fittings around the post.
    public static final IntegerProperty ROTATION = IntegerProperty.create("rotation", 0, 7);

    protected CFRSignalSupportBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(ROTATION, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ROTATION);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        return rotate(state, mirror.getRotation(state.getValue(FACING)))
                .setValue(ROTATION, (8 - state.getValue(ROTATION)) % 8);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            BlockPos pos = context.getClickedPos();
            int rotation = (state.getValue(ROTATION) + 1) % 8;
            level.setBlock(pos, state.setValue(ROTATION, rotation), Block.UPDATE_CLIENTS);
            turnColumn(level, pos, Direction.UP, rotation);
            turnColumn(level, pos, Direction.DOWN, rotation);
            IWrenchable.playRotateSound(level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void turnColumn(Level level, BlockPos origin, Direction direction, int rotation) {
        BlockPos cursor = origin;
        for (int i = 0; i <= CFRSignalAssembly.MAX_POLES; i++) {
            cursor = cursor.relative(direction);
            BlockState state = level.getBlockState(cursor);
            if (state.getBlock() instanceof CFRSignalSupportBlock) {
                level.setBlock(cursor, state.setValue(ROTATION, rotation), Block.UPDATE_CLIENTS);
                if (state.getBlock() instanceof CFRSignalBaseBlock) {
                    break;
                }
            } else if (!CFRSignalAssembly.isInlineHead(level, cursor)) {
                break;
            }
        }
    }
}
