package ro.cfrsignals.mixin;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ro.cfrsignals.block.CFRCatenarySocket;

@Pseudo
@Mixin(targets = "com.george_vi.electroenergetics.content.railway_electrification.catenary.CatenaryHolderBlock",
        remap = false)
public abstract class CatenaryHolderBlockMixin {
    @Inject(method = "getShape", at = @At("RETURN"), cancellable = true)
    private void cfrsignals$shape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context,
            CallbackInfoReturnable<VoxelShape> result) {
        Vec3 offset = CFRCatenarySocket.offsetAt(level, pos);
        if (!offset.equals(Vec3.ZERO)) {
            result.setReturnValue(result.getReturnValue().move(offset.x, offset.y, offset.z));
        }
    }

    @Inject(method = "getNodePosition", at = @At("RETURN"), cancellable = true)
    private void cfrsignals$node(Level level, BlockPos pos, BlockState state, int id,
            CallbackInfoReturnable<Vec3> result) {
        result.setReturnValue(result.getReturnValue().add(CFRCatenarySocket.offsetAt(level, pos)));
    }

    @Inject(method = "getNodePositions", at = @At("RETURN"), cancellable = true)
    private void cfrsignals$nodes(Level level, BlockPos pos, BlockState state,
            CallbackInfoReturnable<Map<Integer, Vec3>> result) {
        Vec3 offset = CFRCatenarySocket.offsetAt(level, pos);
        if (!offset.equals(Vec3.ZERO)) {
            result.setReturnValue(Map.of(0, result.getReturnValue().get(0).add(offset)));
        }
    }
}
