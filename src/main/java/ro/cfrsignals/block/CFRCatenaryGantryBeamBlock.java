package ro.cfrsignals.block;

import java.util.List;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class CFRCatenaryGantryBeamBlock extends CFRCatenaryGantryBlock {
    private static final int MAX_EXTENSION = 4;
    // Block state integers are nonnegative. The original, placed panel sits at the midpoint.
    public static final IntegerProperty PANEL_OFFSET = IntegerProperty.create("panel_offset", 0, MAX_EXTENSION * 2);

    public CFRCatenaryGantryBeamBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PANEL_OFFSET, MAX_EXTENSION));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("catenary.cfrsignals.gantry_control").withStyle(ChatFormatting.GRAY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PANEL_OFFSET);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !canEdit(level, player, pos)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            Direction axis = positiveDirection(state);
            int offset = panelOffset(state);
            BlockPos center = pos.relative(axis, -offset);
            if (!level.isLoaded(center) || !isPanel(level.getBlockState(center), axis, 0)
                    || !canEdit(level, player, center)) {
                return InteractionResult.FAIL;
            }
            int side = offset == 0 ? clickedSide(pos, axis, hit, player) : Integer.signum(offset);
            int length = extensionLength(level, center, axis, side);
            boolean shortening = player.isShiftKeyDown();
            int adjusted = Math.clamp(length + (shortening ? -1 : 1), 0, MAX_EXTENSION);
            if (adjusted != length) {
                int panelOffset = side * (shortening ? length : adjusted);
                BlockPos panel = center.relative(axis, panelOffset);
                if (!editablePanel(level, player, panel)
                        || (!shortening && !level.isEmptyBlock(panel))) {
                    player.displayClientMessage(Component.translatable("catenary.cfrsignals.gantry_blocked"), true);
                    return InteractionResult.FAIL;
                }
                if (shortening) {
                    level.removeBlock(panel, false);
                } else {
                    placePanel(level, panel, axis, panelOffset);
                }
                IWrenchable.playRotateSound(level, center);
            }
            player.displayClientMessage(Component.translatable("catenary.cfrsignals.gantry_reach", adjusted), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        int offset = panelOffset(state);
        if (offset != 0) {
            Direction axis = positiveDirection(state);
            int step = Integer.signum(offset);
            Direction inward = step > 0 ? axis.getOpposite() : axis;
            if (direction == inward && !isPanel(neighbor, axis, offset - step)) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        Direction before = positiveDirection(state);
        Direction after = Rotation.CLOCKWISE_90.rotate(before);
        BlockPos center = context.getClickedPos().relative(before, -panelOffset(state));
        if (!editablePanel(level, player, center) || !isPanel(level.getBlockState(center), before, 0)) {
            return InteractionResult.FAIL;
        }
        int negative = extensionLength(level, center, before, -1);
        int positive = extensionLength(level, center, before, 1);
        if (!canRotateSpan(level, player, center, before, after, -1, negative)
                || !canRotateSpan(level, player, center, before, after, 1, positive)) {
            player.displayClientMessage(Component.translatable("catenary.cfrsignals.gantry_blocked"), true);
            return InteractionResult.FAIL;
        }
        level.setBlockAndUpdate(center, rotate(level.getBlockState(center), Rotation.CLOCKWISE_90));
        for (int step = 1; step <= Math.max(negative, positive); step++) {
            if (step <= negative) {
                placePanel(level, center.relative(after, -step), after, -step * after.getAxisDirection().getStep());
            }
            if (step <= positive) {
                placePanel(level, center.relative(after, step), after, step * after.getAxisDirection().getStep());
            }
        }
        IWrenchable.playRotateSound(level, center);
        return InteractionResult.CONSUME;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return withDirection(state, rotation.rotate(positiveDirection(state)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return withDirection(state, mirror.mirror(positiveDirection(state)));
    }

    private static BlockState withDirection(BlockState state, Direction direction) {
        int offset = panelOffset(state) * direction.getAxisDirection().getStep();
        return state.setValue(AXIS, direction.getAxis()).setValue(PANEL_OFFSET, MAX_EXTENSION + offset);
    }

    private boolean isPanel(BlockState state, Direction axis, int offset) {
        return state.is(this) && state.getValue(AXIS) == axis.getAxis() && panelOffset(state) == offset;
    }

    private static int panelOffset(BlockState state) {
        return state.getValue(PANEL_OFFSET) - MAX_EXTENSION;
    }

    private int extensionLength(Level level, BlockPos center, Direction axis, int side) {
        for (int step = 1; step <= MAX_EXTENSION; step++) {
            BlockPos pos = center.relative(axis, side * step);
            if (!level.isLoaded(pos) || !isPanel(level.getBlockState(pos), axis, side * step)) {
                return step - 1;
            }
        }
        return MAX_EXTENSION;
    }

    private void placePanel(Level level, BlockPos pos, Direction axis, int offset) {
        BlockState below = level.getBlockState(pos.below());
        level.setBlockAndUpdate(pos, defaultBlockState().setValue(AXIS, axis.getAxis())
                .setValue(PANEL_OFFSET, MAX_EXTENSION + offset)
                .setValue(SUPPORTED, below.getBlock() instanceof CFRCatenaryBlock));
    }

    private static boolean canRotateSpan(Level level, Player player, BlockPos center, Direction before,
            Direction after, int side, int length) {
        if (length < MAX_EXTENSION && !level.isLoaded(center.relative(before, side * (length + 1)))) {
            return false;
        }
        for (int step = 1; step <= length; step++) {
            BlockPos target = center.relative(after, side * step);
            if (!editablePanel(level, player, center.relative(before, side * step))
                    || !editablePanel(level, player, target) || !level.isEmptyBlock(target)) {
                return false;
            }
        }
        return true;
    }

    private static boolean editablePanel(Level level, Player player, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.isLoaded(pos) && canEdit(level, player, pos);
    }

    private static boolean canEdit(Level level, Player player, BlockPos pos) {
        return player != null && player.mayBuild() && level.mayInteract(player, pos)
                && player.mayUseItemAt(pos, Direction.UP, ItemStack.EMPTY);
    }

    private static Direction positiveDirection(BlockState state) {
        return Direction.fromAxisAndDirection(state.getValue(AXIS), Direction.AxisDirection.POSITIVE);
    }

    private static int clickedSide(BlockPos center, Direction axis, BlockHitResult hit, Player player) {
        if (hit.getDirection().getAxis() == axis.getAxis()) {
            return hit.getDirection().getAxisDirection().getStep();
        }
        double offset = hit.getLocation().get(axis.getAxis()) - center.get(axis.getAxis()) - 0.5;
        if (Math.abs(offset) < 0.01) {
            offset = player.position().get(axis.getAxis()) - center.get(axis.getAxis()) - 0.5;
        }
        return offset < 0 ? -1 : 1;
    }
}
