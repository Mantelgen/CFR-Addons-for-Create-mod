package ro.cfrsignals.block;

import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import ro.cfrsignals.blockentity.CFRLevelCrossingBlockEntity;
import ro.cfrsignals.network.CFRNetwork;
import ro.cfrsignals.railway.CFRCrossingGroups;
import ro.cfrsignals.railway.CFRRailMapIndex;
import ro.cfrsignals.registry.CFRBlockEntities;
import ro.cfrsignals.registry.CFRItems;

public final class CFRLevelCrossingBlock extends Block implements IBE<CFRLevelCrossingBlockEntity> {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty BARRIER = BooleanProperty.create("barrier");
    private static final VoxelShape POST = Block.box(4, 0, 4, 12, 16, 12);

    public CFRLevelCrossingBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)
                .setValue(POWERED, false).setValue(BARRIER, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, BARRIER);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return POST;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) ? 15 : 0;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!CFRItems.isSignalConfigurationTool(stack) || !player.mayBuild()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (player instanceof ServerPlayer serverPlayer && level.mayInteract(player, pos)) {
            if (player.isShiftKeyDown()) {
                level.setBlock(pos, rotate(state, Rotation.CLOCKWISE_90), Block.UPDATE_ALL);
            } else {
                withBlockEntityDo(level, pos, crossing -> CFRNetwork.openCrossingConfiguration(serverPlayer, crossing));
            }
        }
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            withBlockEntityDo(level, pos, crossing -> player.displayClientMessage(Component.translatable(
                    !crossing.isLinked() ? "crossing.cfrsignals.unlinked"
                            : state.getValue(POWERED) ? "crossing.cfrsignals.warning" : "crossing.cfrsignals.clear"
            ), true));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (level instanceof ServerLevel serverLevel && !state.is(replacement.getBlock())) {
            CFRCrossingGroups.get(serverLevel).remove(pos);
            CFRRailMapIndex.get(serverLevel).remove(pos);
        }
        IBE.onRemove(state, level, pos, replacement);
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override
    public Class<CFRLevelCrossingBlockEntity> getBlockEntityClass() {
        return CFRLevelCrossingBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CFRLevelCrossingBlockEntity> getBlockEntityType() {
        return CFRBlockEntities.LEVEL_CROSSING.get();
    }
}
