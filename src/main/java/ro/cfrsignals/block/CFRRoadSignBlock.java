package ro.cfrsignals.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CFRRoadSignBlock extends DoublePlantBlock implements IWrenchable {
    public static final MapCodec<CFRRoadSignBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            propertiesCodec(),
            StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(block -> block.kind)
    ).apply(instance, CFRRoadSignBlock::new));
    public static final IntegerProperty ROTATION = CFRTracksideSignBlock.ROTATION;
    public static final IntegerProperty STRIPES = IntegerProperty.create("stripes", 0, 3);
    private static final VoxelShape POST = Block.box(7.25, 0, 7.25, 8.75, 16, 8.75);
    private static final VoxelShape TOP_POST = Block.box(7.25, 0, 7.25, 8.75, 15, 8.75);
    private final Kind kind;
    private final VoxelShape[] panels = new VoxelShape[8];
    private final VoxelShape[] stripePanels = new VoxelShape[8];

    public CFRRoadSignBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(ROTATION, 0)
                .setValue(STRIPES, kind == Kind.COUNTDOWN ? 3 : 0));
        for (int facing = 0; facing < 8; facing++) {
            double halfWidth = kind == Kind.COUNTDOWN ? 2.5 : 7;
            double bottom = kind == Kind.COUNTDOWN ? 2 : kind.triangle() ? 9 : 7;
            double top = kind == Kind.COUNTDOWN ? 17 : kind.triangle() ? 22 : 19;
            panels[facing] = Shapes.or(TOP_POST, CFRTracksideSignBlock.turnedBox(facing,
                    8 - halfWidth, bottom, 6.25, 8 + halfWidth, top, 7.35));
            stripePanels[facing] = Shapes.or(panels[facing],
                    CFRTracksideSignBlock.turnedBox(facing, 5.5, 0.5, 6.25, 10.5, 7.5, 7.35));
        }
    }

    @Override
    public MapCodec<? extends DoublePlantBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROTATION, STRIPES);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(ROTATION, Math.floorMod(Math.round(context.getRotation() / 45), 8));
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.isFaceSturdy(level, pos, Direction.UP);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(ROTATION, rotation.rotate(state.getValue(ROTATION), 8));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(ROTATION, mirror.mirror(state.getValue(ROTATION), 8));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            return POST;
        }
        return (kind.triangle() && state.getValue(STRIPES) != 0 ? stripePanels : panels)[state.getValue(ROTATION)];
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (kind == Kind.CAUTION || !player.getMainHandItem().isEmpty() || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        BlockPos head = headPos(state, pos);
        BlockState top = level.getBlockState(head);
        if (!top.is(this) || top.getValue(HALF) != DoubleBlockHalf.UPPER || !level.mayInteract(player, head)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            int minimum = kind == Kind.COUNTDOWN ? 1 : 0;
            int stripes = top.getValue(STRIPES);
            int next = stripes <= minimum ? 3 : stripes - 1;
            level.setBlockAndUpdate(head, top.setValue(STRIPES, next));
            player.displayClientMessage(next == 0 ? Component.translatable("road_sign.cfrsignals.no_panel")
                    : Component.translatable("road_sign.cfrsignals.stripes", next), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos head = headPos(state, context.getClickedPos());
        BlockState top = level.getBlockState(head);
        if (!top.is(this) || top.getValue(HALF) != DoubleBlockHalf.UPPER) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            level.setBlockAndUpdate(head, top.setValue(ROTATION, (top.getValue(ROTATION) + 1) % 8));
            IWrenchable.playRotateSound(level, head);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        BlockPos base = headPos(state, context.getClickedPos()).below();
        BlockState bottom = context.getLevel().getBlockState(base);
        if (!bottom.is(this) || bottom.getValue(HALF) != DoubleBlockHalf.LOWER || context.getPlayer() == null) {
            return InteractionResult.PASS;
        }
        var target = new BlockHitResult(Vec3.atCenterOf(base), context.getClickedFace(), base, false);
        return IWrenchable.super.onSneakWrenched(bottom, new UseOnContext(context.getPlayer(), context.getHand(), target));
    }

    private static BlockPos headPos(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos : pos.above();
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (kind != Kind.CAUTION) {
            lines.add(Component.translatable(kind.triangle() ? "road_sign.cfrsignals.add_panel"
                    : "road_sign.cfrsignals.cycle_stripes").withStyle(ChatFormatting.GRAY));
        }
    }

    public enum Kind implements StringRepresentable {
        BARRIER, OPEN, COUNTDOWN, CAUTION;

        private boolean triangle() {
            return this == BARRIER || this == OPEN;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
