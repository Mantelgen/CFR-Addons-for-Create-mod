package ro.cfrsignals.block;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import ro.cfrsignals.registry.CFRSounds;
import ro.cfrsignals.registry.CFRBlockEntities;
import ro.cfrsignals.blockentity.CFRStationSpeakerBlockEntity;
import ro.cfrsignals.network.CFRNetwork;
import ro.cfrsignals.railway.CFRSpeakerNetwork;

public final class CFRStationSpeakerBlock extends BaseEntityBlock implements IWrenchable {
    private static final MapCodec<CFRStationSpeakerBlock> CODEC = simpleCodec(CFRStationSpeakerBlock::new);
    public static final EnumProperty<Station> STATION = EnumProperty.create("station", Station.class);
    private static final String TEXT = "station_speaker.cfrsignals.";
    private static final VoxelShape NORTH = Shapes.or(box(1.5, 3, 1.75, 14.5, 14, 8),
            box(5, 5, 8, 11, 12, 14), box(4.5, 3, 14, 11.5, 14, 16));
    private static final VoxelShape EAST = Shapes.or(box(8, 3, 1.5, 14.25, 14, 14.5),
            box(2, 5, 5, 8, 12, 11), box(0, 3, 4.5, 2, 14, 11.5));
    private static final VoxelShape SOUTH = Shapes.or(box(1.5, 3, 8, 14.5, 14, 14.25),
            box(5, 5, 2, 11, 12, 8), box(4.5, 3, 0, 11.5, 14, 2));
    private static final VoxelShape WEST = Shapes.or(box(1.75, 3, 1.5, 8, 14, 14.5),
            box(8, 5, 5, 14, 12, 11), box(14, 3, 4.5, 16, 14, 11.5));

    public CFRStationSpeakerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockStateProperties.POWERED, false).setValue(STATION, Station.GLASUL_ROTILOR));
    }

    @Override
    protected MapCodec<CFRStationSpeakerBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CFRStationSpeakerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel serverLevel ? createTickerHelper(type, CFRBlockEntities.STATION_SPEAKER.get(),
                (world, pos, current, speaker) -> CFRStationSpeakerBlockEntity.tick(serverLevel, pos, current, speaker)) : null;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(AllBlocks.CLIPBOARD.asItem()) || !player.mayBuild()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof CFRStationSpeakerBlockEntity speaker) {
            CFRNetwork.openStationSpeaker(serverPlayer, speaker);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.POWERED, STATION);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
                face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING,
                rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction targetedFace) {
        return rotate(state, Rotation.CLOCKWISE_90);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.mayBuild() || !level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (player.isShiftKeyDown()) {
                playClip(level, pos, state);
                return InteractionResult.CONSUME;
            }
            var next = state.setValue(STATION, state.getValue(STATION).nextClip());
            level.setBlock(pos, next, Block.UPDATE_CLIENTS);
            player.displayClientMessage(Component.translatable(TEXT + "selected",
                    Component.translatable(TEXT + next.getValue(STATION).getSerializedName())), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(TEXT + "control").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(TEXT + "preview").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(TEXT + "configure").withStyle(ChatFormatting.GRAY));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        if (!previous.is(this)) {
            updatePower(state, level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (level instanceof ServerLevel serverLevel && !replacement.is(this)) {
            CFRSpeakerNetwork.get(serverLevel).remove(pos);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from,
            boolean moving) {
        updatePower(state, level, pos);
    }

    private static void updatePower(BlockState state, Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(BlockStateProperties.POWERED)) {
            level.setBlock(pos, state.setValue(BlockStateProperties.POWERED, powered), Block.UPDATE_CLIENTS);
            if (powered) {
                CFRSpeakerNetwork.pulse(serverLevel, pos, state.getValue(STATION));
            }
        }
    }

    public static void playClip(Level level, BlockPos pos, BlockState state) {
        level.playSound(null, pos, CFRSounds.stationSound(state.getValue(STATION).clip()), SoundSource.BLOCKS, 1, 1);
    }

    public enum Station implements StringRepresentable {
        GLASUL_ROTILOR("glasul_rotilor"),
        CRAI_NOU("crai_nou"),
        MARSUL_LUI_AVRAM_IANCU("marsul_lui_avram_iancu"),
        HORA_UNIRII("hora_unirii"),

        // Keep old save values readable without exposing them in the speaker's selection cycle.
        CLUJ_NAPOCA("cluj_napoca"),
        BUCURESTI_NORD("bucuresti_nord"),
        GLASUL_ROTILOR_2("glasul_rotilor_2"),
        WINDOWS_NOTIFY("windows_notify");

        private final String id;

        Station(String id) {
            this.id = id;
        }

        public Station clip() {
            return switch (this) {
                case GLASUL_ROTILOR, CRAI_NOU, MARSUL_LUI_AVRAM_IANCU, HORA_UNIRII -> this;
                default -> GLASUL_ROTILOR;
            };
        }

        private Station nextClip() {
            return switch (this) {
                case GLASUL_ROTILOR -> CRAI_NOU;
                case CRAI_NOU -> MARSUL_LUI_AVRAM_IANCU;
                case MARSUL_LUI_AVRAM_IANCU -> HORA_UNIRII;
                default -> GLASUL_ROTILOR;
            };
        }

        public int clipDurationTicks() {
            return 20 * switch (clip()) {
                case CRAI_NOU -> 9;
                case HORA_UNIRII -> 7;
                default -> 5;
            };
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }
}
