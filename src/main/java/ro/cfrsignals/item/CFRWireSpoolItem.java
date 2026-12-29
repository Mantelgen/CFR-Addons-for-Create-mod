package ro.cfrsignals.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import ro.cfrsignals.block.CFRCatenaryInteraction;
import ro.cfrsignals.blockentity.CFRCantileverBlockEntity;
import ro.cfrsignals.blockentity.CFRCantileverBlockEntity.Arm;

public final class CFRWireSpoolItem extends Item {
    private static final String KEY = "wire.cfrsignals.";

    public CFRWireSpoolItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_DATA);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (String line : List.of("help", "upper", "remove")) {
            lines.add(Component.translatable(KEY + line).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null) {
            return InteractionResult.FAIL;
        }
        var hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), false);
        var arm = CFRCatenaryInteraction.pickSupport(player, hit, false);
        return connect(player, context.getItemInHand(), arm == null ? hit : arm);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        var view = (BlockHitResult) player.pick(player.blockInteractionRange(), 1, false);
        var hit = CFRCatenaryInteraction.pickSupport(player, view, false);
        return hit == null ? InteractionResultHolder.pass(stack)
                : new InteractionResultHolder<>(connect(player, stack, hit), stack);
    }

    private static InteractionResult connect(Player player, ItemStack stack, BlockHitResult hit) {
        var level = player.level();
        var pos = hit.getBlockPos();
        if (!player.mayBuild() || !level.mayInteract(player, pos)) {
            return InteractionResult.FAIL;
        }
        if (!(level.getBlockEntity(pos) instanceof CFRCantileverBlockEntity end)) {
            if (!stack.has(DataComponents.CUSTOM_DATA)) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide) {
                stack.remove(DataComponents.CUSTOM_DATA);
                player.displayClientMessage(Component.translatable(KEY + "cancelled"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        Arm arm = CFRCatenaryInteraction.arm(end.getBlockState(), hit, player);
        var selection = stack.remove(DataComponents.CUSTOM_DATA);
        String message = selectOrConnect(player, stack, selection, end, arm);
        player.displayClientMessage(Component.translatable(KEY + message), true);
        return InteractionResult.CONSUME;
    }

    private static String selectOrConnect(Player player, ItemStack stack, CustomData selection,
            CFRCantileverBlockEntity end, Arm arm) {
        var level = player.level();
        var pos = end.getBlockPos();
        boolean continuing = false;
        if (selection != null) {
            var tag = selection.copyTag();
            var start = BlockPos.of(tag.getLong("Start"));
            int index = tag.getByte("Arm");
            var arms = Arm.values();
            boolean previousSpan = tag.getBoolean("Continue");
            if (start.equals(pos) && !previousSpan) {
                return "cancelled";
            }
            if (index >= 0 && index < arms.length && (arms[index] == Arm.UPPER) == (arm == Arm.UPPER)
                    && level.dimension().location().toString().equals(tag.getString("Dimension"))
                    && start.distSqr(pos) <= CFRCantileverBlockEntity.MAX_SPAN * CFRCantileverBlockEntity.MAX_SPAN
                    && level.isLoaded(start) && level.mayInteract(player, start)
                    && level.getBlockEntity(start) instanceof CFRCantileverBlockEntity first
                    && arms[index].supportedBy(first.getBlockState())) {
                // Clicking an existing span's end starts an explicit selection. Only a deliberate pair removes it.
                var link = new CFRCantileverBlockEntity.Link(arms[index], pos, arm);
                if (!start.equals(pos) && !(previousSpan && first.links().contains(link))) {
                    if (!first.toggle(arms[index], end, arm)) {
                        return "removed";
                    }
                    continuing = true;
                }
            } else if (!previousSpan) {
                return "invalid";
            }
        }
        var tag = new CompoundTag();
        tag.putLong("Start", pos.asLong());
        tag.putString("Dimension", level.dimension().location().toString());
        tag.putByte("Arm", (byte) arm.ordinal());
        tag.putBoolean("Continue", continuing);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return continuing ? "connected" : arm == Arm.UPPER ? "selected_upper" : "selected";
    }
}
