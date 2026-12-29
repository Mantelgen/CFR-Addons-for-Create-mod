package ro.cfrsignals.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class CFRCatenaryHolderMount {
    private static final ResourceLocation HOLDER =
            ResourceLocation.fromNamespaceAndPath("electroenergetics", "catenary_holder");
    private static final ResourceLocation COPPER_SPOOL =
            ResourceLocation.fromNamespaceAndPath("electroenergetics", "copper_wire_spool");

    private CFRCatenaryHolderMount() {
    }

    static boolean accepts(ItemStack stack) {
        return COPPER_SPOOL.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                || stack.getItem() instanceof BlockItem item
                && HOLDER.equals(BuiltInRegistries.BLOCK.getKey(item.getBlock()));
    }

    static ItemInteractionResult mount(ItemStack stack, Level level, CFRCatenarySocket socket, Player player,
            InteractionHand hand) {
        BlockPos target = socket.pos();
        if (!level.isLoaded(target) || level.isOutsideBuildHeight(target) || !level.getWorldBorder().isWithinBounds(target)) {
            return message(level, player, "socket_obstructed");
        }
        BlockState existing = level.getBlockState(target);
        boolean wiring = COPPER_SPOOL.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        Direction face = wiring ? Direction.UP : Direction.DOWN;
        if (!level.mayInteract(player, target) || !player.mayUseItemAt(target, face, stack)) {
            return message(level, player, "socket_obstructed");
        }
        if (wiring) {
            if (!isHolder(existing) || !matchesSocket(level, socket)) {
                return message(level, player, "socket_missing");
            }
            // Let the native spool select, validate, and connect the actual holder node.
            Vec3 point = socket.auxiliary() ? target.getBottomCenter() : Vec3.atCenterOf(target);
            var node = new BlockHitResult(point.add(socket.offset()), Direction.UP, target, false);
            if (level.isClientSide) {
                return ItemInteractionResult.SUCCESS;
            }
            var use = player.isShiftKeyDown() ? new AuxiliaryWireContext(player, hand, node) : new UseOnContext(player, hand, node);
            return stack.useOn(use).consumesAction()
                    ? ItemInteractionResult.CONSUME : ItemInteractionResult.FAIL;
        }
        var hit = new BlockHitResult(Vec3.atCenterOf(target), Direction.DOWN, target, false);
        var context = new UseOnContext(player, hand, hit);
        if (!player.mayBuild() || !existing.canBeReplaced(new BlockPlaceContext(context))) {
            return message(level, player, "socket_obstructed");
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }

        if (!stack.useOn(context).consumesAction()) {
            return ItemInteractionResult.FAIL;
        }
        if (socket.auxiliary() && level instanceof ServerLevel server && isHolder(level.getBlockState(target))) {
            CFRElectroEnergetics.useSingleWireHolder(server, target);
        }
        if (level.getBlockEntity(target) instanceof CFRCatenarySocket.Attachment holder) {
            holder.cfrsignals$setOffset(socket.offset());
        }
        return ItemInteractionResult.CONSUME;
    }

    record Move(CFRCatenarySocket from, CFRCatenarySocket to, BlockState holder) {}

    static boolean adjust(Level level, Player player, BlockPos mast, BlockState before, BlockState after) {
        List<Move> moves = new ArrayList<>(2);
        return collectMoves(level, player, mast, before, after, moves) && applyMoves(level, player, moves);
    }

    static boolean collectMoves(Level level, Player player, BlockPos mast, BlockState before, BlockState after,
            List<Move> moves) {
        for (boolean opposite : new boolean[]{false, true}) {
            if (opposite && !before.hasProperty(CFRCatenaryBlock.OPPOSITE_REACH)) {
                break;
            }
            if (!collectMove(level, player, CFRCatenarySocket.forArm(mast, before, opposite),
                    CFRCatenarySocket.forArm(mast, after, opposite), moves)) {
                return false;
            }
        }
        return collectMove(level, player, CFRCatenarySocket.forAuxiliaryArm(mast, before),
                CFRCatenarySocket.forAuxiliaryArm(mast, after), moves);
    }

    private static boolean collectMove(Level level, Player player, CFRCatenarySocket from, CFRCatenarySocket to,
            List<Move> moves) {
        if (from.equals(to)) {
            return true;
        }
        if (!level.isLoaded(from.pos())) {
            message(level, player, "socket_obstructed");
            return false;
        }
        BlockState holder = level.getBlockState(from.pos());
        if (!isHolder(holder) || !matchesSocket(level, from)) {
            return true;
        }
        if (!level.isLoaded(to.pos()) || level.isOutsideBuildHeight(to.pos())
                || !level.getWorldBorder().isWithinBounds(to.pos())
                || !level.mayInteract(player, from.pos()) || !level.mayInteract(player, to.pos())
                || !from.pos().equals(to.pos()) && !level.isEmptyBlock(to.pos())
                || !(level.getBlockEntity(from.pos()) instanceof CFRCatenarySocket.Attachment)) {
            message(level, player, "socket_obstructed");
            return false;
        }
        moves.add(new Move(from, to, holder));
        return true;
    }

    static boolean applyMoves(Level level, Player player, List<Move> moves) {
        if (!moves.isEmpty() && level instanceof ServerLevel server && !CFRElectroEnergetics.moveHolders(server, moves)) {
            message(level, player, "socket_obstructed");
            return false;
        }
        return true;
    }

    static boolean isHolder(BlockState state) {
        return HOLDER.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    private static boolean matchesSocket(Level level, CFRCatenarySocket socket) {
        Vec3 offset = CFRCatenarySocket.offsetAt(level, socket.pos());
        return socket.auxiliary() ? offset.equals(socket.offset()) : offset.y == 0;
    }

    static ItemInteractionResult message(Level level, Player player, String key) {
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("catenary.cfrsignals." + key), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
