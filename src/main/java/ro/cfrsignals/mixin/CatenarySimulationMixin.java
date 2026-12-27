package ro.cfrsignals.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ro.cfrsignals.block.CFRCatenarySocket;

@Pseudo
@Mixin(targets = "com.george_vi.electroenergetics.simulation.infrastructure.WireSimulationState", remap = false)
public abstract class CatenarySimulationMixin {
    @Shadow @Final public Level level;

    @Redirect(method = "addCatenaryConnection", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;getBottomCenter()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 cfrsignals$contactPoint(BlockPos pos) {
        return CFRCatenarySocket.endpoint(level, pos);
    }
}
