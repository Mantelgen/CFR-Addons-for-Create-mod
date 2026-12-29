package ro.cfrsignals.block;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;

/** A spool click redirected from a CFR cantilever to its upper holder. */
public final class AuxiliaryWireContext extends UseOnContext {
    public AuxiliaryWireContext(Player player, InteractionHand hand, BlockHitResult hit) {
        super(player, hand, hit);
    }
}
