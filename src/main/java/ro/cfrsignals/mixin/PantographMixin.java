package ro.cfrsignals.mixin;

import com.george_vi.electroenergetics.content.railway_electrification.catenary.CatenaryConnection;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ro.cfrsignals.block.CFRCatenarySocket;

@Pseudo
@Mixin(targets = "com.george_vi.electroenergetics.content.railway_electrification.pantograph.PantographBlockEntity",
        remap = false)
public abstract class PantographMixin {
    @Redirect(method = {"handleOnClient", "handleOnServer"}, at = @At(value = "INVOKE", target = "Lcom/george_vi/electroenergetics/content/"
            + "railway_electrification/catenary/CatenaryConnection;getStartPos()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 cfrsignals$start(CatenaryConnection connection) {
        return CFRCatenarySocket.endpoint(((BlockEntity) (Object) this).getLevel(), connection.pos1());
    }

    @Redirect(method = {"handleOnClient", "handleOnServer"}, at = @At(value = "INVOKE", target = "Lcom/george_vi/electroenergetics/content/"
            + "railway_electrification/catenary/CatenaryConnection;getEndingPos()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 cfrsignals$end(CatenaryConnection connection) {
        return CFRCatenarySocket.endpoint(((BlockEntity) (Object) this).getLevel(), connection.pos2());
    }
}
