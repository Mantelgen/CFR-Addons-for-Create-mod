package ro.cfrsignals.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ro.cfrsignals.block.AuxiliaryWireContext;

@Pseudo
@Mixin(targets = "com.george_vi.electroenergetics.content.wire_spool.WireSpoolItem", remap = false)
public abstract class WireSpoolItemMixin {
    @Redirect(method = "useOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;isShiftKeyDown()Z"))
    private boolean cfrsignals$cancelSelection(Player player, UseOnContext context) {
        return !(context instanceof AuxiliaryWireContext) && player.isShiftKeyDown();
    }
}
