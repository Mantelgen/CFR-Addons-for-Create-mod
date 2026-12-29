package ro.cfrsignals.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import ro.cfrsignals.blockentity.CFRCantileverBlockEntity.Arm;
import ro.cfrsignals.item.CFRWireSpoolItem;

public final class CFRCatenaryInteraction {
    private CFRCatenaryInteraction() {
    }

    public static boolean usesArm(ItemStack stack) {
        return stack.getItem() instanceof CFRWireSpoolItem || CFRCatenaryHolderMount.accepts(stack);
    }

    public static boolean isSupport(BlockState state, boolean gantries) {
        return state.getBlock() instanceof CFRCatenaryBlock.Cantilever
                || gantries && state.getBlock() instanceof CFRCatenaryGantryBlock.Hanger;
    }

    public static Arm arm(BlockState state, BlockHitResult hit, Player player) {
        if (player.isShiftKeyDown() || CFRCatenaryBlock.isUpperArm(state, hit)) {
            return Arm.UPPER;
        }
        return state.hasProperty(CFRCatenaryBlock.OPPOSITE_REACH)
                && CFRCatenaryBlock.oppositeSide(state, hit.getBlockPos(), player, hit) ? Arm.OPPOSITE : Arm.MAIN;
    }

    public static BlockHitResult pickSupport(Player player, BlockHitResult view, boolean gantries) {
        var level = player.level();
        if (view.getType() == HitResult.Type.BLOCK && isSupport(level.getBlockState(view.getBlockPos()), gantries)) {
            return view;
        }
        // The visible arm may be in a different cell. Stop at the first vanilla hit so walls block clicks.
        var start = player.getEyePosition();
        var end = view.getLocation();
        var min = BlockPos.containing(Math.min(start.x, end.x), Math.min(start.y, end.y), Math.min(start.z, end.z));
        var max = BlockPos.containing(Math.max(start.x, end.x), Math.max(start.y, end.y), Math.max(start.z, end.z));
        var collision = CollisionContext.of(player);
        BlockHitResult nearest = null;
        double closest = start.distanceToSqr(end);
        for (var pos : BlockPos.betweenClosed(min.offset(-6, -2, -6), max.offset(6, gantries ? 1 : 0, 6))) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            var state = level.getBlockState(pos);
            if (isSupport(state, gantries)) {
                var hit = state.getShape(level, pos, collision).clip(start, end, pos);
                if (hit != null && start.distanceToSqr(hit.getLocation()) < closest) {
                    nearest = hit.withPosition(pos.immutable());
                    closest = start.distanceToSqr(hit.getLocation());
                }
            }
        }
        return nearest;
    }

    public static void onNativeBlockUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getUseBlock().isFalse() || event.getUseItem().isFalse()
                || !CFRCatenaryHolderMount.accepts(event.getItemStack())) {
            return;
        }
        var clicked = event.getLevel().getBlockState(event.getPos());
        if (!CFRCatenaryHolderMount.isHolder(clicked)) {
            useNative(event, event.getHitVec());
        }
    }

    public static void onNativeItemUse(PlayerInteractEvent.RightClickItem event) {
        if (CFRCatenaryHolderMount.accepts(event.getItemStack())) {
            var player = event.getEntity();
            var view = (BlockHitResult) player.pick(player.blockInteractionRange(), 1, false);
            if (view.getType() == HitResult.Type.MISS
                    || !CFRCatenaryHolderMount.isHolder(event.getLevel().getBlockState(view.getBlockPos()))) {
                useNative(event, view);
            }
        }
    }

    private static void useNative(PlayerInteractEvent event, BlockHitResult view) {
        var player = event.getEntity();
        if (player.isSpectator()) {
            return;
        }
        var hit = pickSupport(player, view, true);
        if (hit == null) {
            return;
        }
        var level = event.getLevel();
        var pos = hit.getBlockPos();
        if (!level.mayInteract(player, pos)) {
            return;
        }
        var state = level.getBlockState(pos);
        CFRCatenarySocket socket;
        if (state.getBlock() instanceof CFRCatenaryGantryBlock.Hanger) {
            socket = new CFRCatenarySocket(pos.below(), Vec3.ZERO);
        } else {
            var arm = arm(state, hit, player);
            socket = arm == Arm.UPPER ? CFRCatenarySocket.forAuxiliaryArm(pos, state)
                    : CFRCatenarySocket.forArm(pos, state, arm == Arm.OPPOSITE);
        }
        var result = CFRCatenaryHolderMount.mount(event.getItemStack(), level, socket, player, event.getHand()).result();
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.containerMenu.broadcastChanges();
        }
        if (event instanceof PlayerInteractEvent.RightClickBlock blockEvent) {
            blockEvent.setCanceled(true);
            blockEvent.setCancellationResult(result);
        } else if (event instanceof PlayerInteractEvent.RightClickItem itemEvent) {
            itemEvent.setCanceled(true);
            itemEvent.setCancellationResult(result);
        }
    }
}
