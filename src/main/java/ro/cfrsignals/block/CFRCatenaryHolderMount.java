package ro.cfrsignals.block;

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
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class CFRCatenaryHolderMount {
    private static final ResourceLocation HOLDER =
            ResourceLocation.fromNamespaceAndPath("electroenergetics", "catenary_holder");

    private CFRCatenaryHolderMount() {
    }

    static boolean accepts(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item
                && HOLDER.equals(BuiltInRegistries.BLOCK.getKey(item.getBlock()));
    }

    static ItemInteractionResult mount(ItemStack stack, Level level, BlockPos target, Player player, InteractionHand hand) {
        var hit = new BlockHitResult(Vec3.atCenterOf(target), Direction.DOWN, target, false);
        var context = new UseOnContext(player, hand, hit);
        if (!player.mayBuild() || !level.mayInteract(player, target)
                || !player.mayUseItemAt(target, Direction.DOWN, stack) || level.isOutsideBuildHeight(target)
                || !level.isLoaded(target) || !level.getBlockState(target).canBeReplaced(new BlockPlaceContext(context))) {
            return message(level, player, "socket_obstructed");
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }

        var result = stack.useOn(context);
        if (!result.consumesAction()) {
            return ItemInteractionResult.FAIL;
        }
        BlockState placed = level.getBlockState(target);
        if (HOLDER.equals(BuiltInRegistries.BLOCK.getKey(placed.getBlock()))) {
            var style = placed.getBlock().getStateDefinition().getProperty("style");
            if (style != null) {
                level.setBlockAndUpdate(target, lowStyle(placed, style));
            }
        }
        return ItemInteractionResult.CONSUME;
    }

    private static <T extends Comparable<T>> BlockState lowStyle(BlockState state, Property<T> style) {
        String low = style.getName(state.getValue(style)).startsWith("weathered") ? "weathered_low" : "low";
        return style.getValue(low).map(value -> state.setValue(style, value)).orElse(state);
    }

    static ItemInteractionResult message(Level level, Player player, String key) {
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("catenary.cfrsignals." + key), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
