package ro.cfrsignals.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import ro.cfrsignals.registry.CFRBlocks;
import ro.cfrsignals.signal.CFRSignalAssembly;

/** A stackable mast section. Each section includes its ladder in the block model. */
public final class CFRSignalPoleBlock extends CFRSignalSupportBlock {
    public static final BooleanProperty WHITE = BooleanProperty.create("white");

    public CFRSignalPoleBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState below = context.getLevel().getBlockState(context.getClickedPos().below());
        Direction facing = context.getHorizontalDirection().getOpposite();
        boolean white = false;
        int rotation = 0;
        if (below.is(CFRBlocks.SIGNAL_POLE.get())) {
            facing = below.getValue(FACING);
            white = !below.getValue(WHITE);
            rotation = below.getValue(ROTATION);
        } else if (below.is(CFRBlocks.SIGNAL_BASE.get())) {
            facing = below.getValue(CFRSignalBaseBlock.FACING);
            // The base contains the first red mast section, so the next section is white.
            white = true;
            rotation = below.getValue(ROTATION);
        } else if (below.is(CFRBlocks.SIGNAL_CONTROLLER.get())) {
            facing = below.getValue(CFRSignalBlock.FACING);
            rotation = CFRSignalAssembly.inlineSupportRotation(context.getLevel(), context.getClickedPos().below());
            white = !CFRSignalAssembly.inlineSegmentIsWhite(
                    context.getLevel(), context.getClickedPos().below()
            );
        }
        return defaultBlockState().setValue(FACING, facing).setValue(WHITE, white).setValue(ROTATION, rotation);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WHITE);
    }
}
