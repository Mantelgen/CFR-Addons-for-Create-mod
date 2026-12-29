package ro.cfrsignals.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The native holder occupies a block, while its contact point can lie on a block boundary. */
public record CFRCatenarySocket(BlockPos pos, Vec3 offset) {
    public static CFRCatenarySocket forArm(BlockPos mast, BlockState state, boolean opposite) {
        int rotation = state.getValue(CFRCatenaryBlock.ROTATION) + (opposite ? 4 : 0);
        int reach = state.getValue(opposite ? CFRCatenaryBlock.OPPOSITE_REACH : CFRCatenaryBlock.REACH);
        if (rotation % 2 == 0) {
            reach = Math.max(2, reach);
        }
        double angle = rotation * Math.PI / 4;
        int dx = (int) Math.round(Math.cos(angle));
        int dz = (int) Math.round(Math.sin(angle));
        // Prefer the inner block, except at the shortest diagonal reach where the mast is in the way.
        int tiles = Math.max(1, reach / 2);
        double remainder = reach / 2.0 - tiles;
        return new CFRCatenarySocket(mast.offset(dx * tiles, 1, dz * tiles),
                new Vec3(dx * remainder, 0, dz * remainder));
    }

    public static CFRCatenarySocket forAuxiliaryArm(BlockPos mast, BlockState state) {
        int rotation = state.getValue(CFRCatenaryBlock.ROTATION) + 4;
        double angle = rotation * Math.PI / 4;
        int dx = (int) Math.round(Math.cos(angle));
        int dz = (int) Math.round(Math.sin(angle));
        double inset = Math.sqrt(0.5) - 1;
        // The short arm keeps its physical length on a diagonal. Sit the holder on its upper terminal seat.
        Vec3 offset = rotation % 2 == 0 ? new Vec3(0, 10.64 / 16, 0)
                : new Vec3(dx * inset, 10.64 / 16, dz * inset);
        return new CFRCatenarySocket(mast.offset(dx, 2, dz), offset);
    }

    public boolean auxiliary() {
        return offset.y != 0;
    }

    public interface Attachment {
        Vec3 cfrsignals$offset();
        void cfrsignals$setOffset(Vec3 offset);
    }

    public static Vec3 offsetAt(BlockGetter level, BlockPos pos) {
        return level != null && level.getBlockEntity(pos) instanceof Attachment holder
                ? holder.cfrsignals$offset() : Vec3.ZERO;
    }

    public static Vec3 endpoint(BlockGetter level, BlockPos pos) {
        return pos.getBottomCenter().add(offsetAt(level, pos));
    }
}
