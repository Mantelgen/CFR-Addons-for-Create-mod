package ro.cfrsignals.mixin;

import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ro.cfrsignals.block.CFRCatenarySocket;

@Pseudo
@Mixin(targets = "com.george_vi.electroenergetics.client.CatenaryVisual", remap = false)
public abstract class CatenaryVisualMixin {
    @Shadow @Final private VisualizationContext visualizationContext;

    @Redirect(method = {"<init>", "tick"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/Vec3;atBottomCenterOf(Lnet/minecraft/core/Vec3i;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 cfrsignals$renderPoint(Vec3i relative) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return Vec3.atBottomCenterOf(relative);
        }
        var pos = new BlockPos(relative).offset(visualizationContext.renderOrigin());
        return Vec3.atBottomCenterOf(relative).add(CFRCatenarySocket.offsetAt(level, pos));
    }

    @Redirect(method = "updateLight", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/Vec3;atBottomCenterOf(Lnet/minecraft/core/Vec3i;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 cfrsignals$lightPoint(Vec3i pos) {
        var level = Minecraft.getInstance().level;
        return level == null ? Vec3.atBottomCenterOf(pos) : CFRCatenarySocket.endpoint(level, new BlockPos(pos));
    }
}
