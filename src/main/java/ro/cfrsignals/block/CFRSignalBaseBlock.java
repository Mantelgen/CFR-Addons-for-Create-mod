package ro.cfrsignals.block;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

/** The bottom, cabinet-equipped block of a modular CFR signal. */
public final class CFRSignalBaseBlock extends CFRSignalSupportBlock {

    public CFRSignalBaseBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }
}
