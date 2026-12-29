package ro.cfrsignals.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import ro.cfrsignals.block.CFRCatenaryInteraction;

final class CFRCatenaryClick {
    private CFRCatenaryClick() {
    }

    static void useExtendedArm(InputEvent.InteractionKeyMappingTriggered event) {
        var client = Minecraft.getInstance();
        if (!event.isUseItem() || client.player == null || client.player.isSpectator() || client.gameMode == null
                || !(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !CFRCatenaryInteraction.usesArm(client.player.getItemInHand(event.getHand()))
                || !CFRCatenaryInteraction.isSupport(client.player.level().getBlockState(hit.getBlockPos()), true)) {
            return;
        }
        Vec3 offset = hit.getLocation().subtract(Vec3.atCenterOf(hit.getBlockPos()));
        // UseItemOn rejects hits outside the source cell's tolerance, even when the arm is within reach.
        // UseItem sends the view rotation so the server can raycast and check ordinary reach itself.
        if (Math.abs(offset.x) >= 1 || Math.abs(offset.y) >= 1 || Math.abs(offset.z) >= 1
                || !client.player.canInteractWithBlock(hit.getBlockPos(), 1)) {
            var result = client.gameMode.useItem(client.player, event.getHand());
            event.setSwingHand(result.shouldSwing());
            event.setCanceled(true);
        }
    }
}
