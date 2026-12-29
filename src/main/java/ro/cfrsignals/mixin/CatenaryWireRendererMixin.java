package ro.cfrsignals.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ro.cfrsignals.block.CFRCatenarySocket;

@Pseudo
@Mixin(targets = "com.george_vi.electroenergetics.client.WireRenderer", remap = false)
public abstract class CatenaryWireRendererMixin {
    // The immediate renderer subtracts half a block from both centres after this call.
    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/Vec3;atCenterOf(Lnet/minecraft/core/Vec3i;)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 cfrsignals$holderCenter(Vec3i pos) {
        return Vec3.atCenterOf(pos).add(CFRCatenarySocket.offsetAt(Minecraft.getInstance().level, new BlockPos(pos)));
    }
}
