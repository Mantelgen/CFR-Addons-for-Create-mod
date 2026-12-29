package ro.cfrsignals.registry;

import java.util.function.Function;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.block.CFRCatenaryBlock;
import ro.cfrsignals.block.CFRCatenaryGantryBlock;
import ro.cfrsignals.block.CFRCatenaryGantryBeamBlock;
import ro.cfrsignals.block.CFRCrossbuckBlock;
import ro.cfrsignals.block.CFRLevelCrossingBlock;
import ro.cfrsignals.block.CFRSignalBaseBlock;
import ro.cfrsignals.block.CFRSignalBlock;
import ro.cfrsignals.block.CFRSignalBridgeBeamBlock;
import ro.cfrsignals.block.CFRSignalPoleBlock;
import ro.cfrsignals.block.CFRStationSpeakerBlock;
import ro.cfrsignals.block.CFRTracksideSignBlock;
import ro.cfrsignals.block.CFRRoadSignBlock;
import ro.cfrsignals.block.CFRTracksideSignBlock.Kind;

public final class CFRBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CFRSignals.MOD_ID);
    // Both halves of the retired plaque resolve to air when old chunks load.
    static final ResourceLocation REMOVED_CAUTION_SIGN =
            ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "road_railway_caution");

    public static final DeferredBlock<Block> TEST_BLOCK = BLOCKS.registerSimpleBlock(
            "test_block",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.0F, 6.0F)
                    .sound(SoundType.METAL)
    );

    public static final DeferredBlock<CFRLevelCrossingBlock> LEVEL_CROSSING = BLOCKS.register(
            "level_crossing",
            () -> new CFRLevelCrossingBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final DeferredBlock<CFRCrossbuckBlock> CROSSBUCK = BLOCKS.register(
            "crossbuck",
            () -> new CFRCrossbuckBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(1.0F, 4.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final DeferredBlock<CFRStationSpeakerBlock> STATION_SPEAKER = BLOCKS.register("station_speaker",
            () -> new CFRStationSpeakerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.5F, 4.0F).sound(SoundType.METAL).noOcclusion()));

    public static final DeferredBlock<CFRCatenaryBlock> CATENARY_BASE =
            catenary("catenary_base", properties -> new CFRCatenaryBlock(properties, CFRCatenaryBlock.Part.FOOTING),
                    MapColor.STONE, SoundType.STONE);
    public static final DeferredBlock<CFRCatenaryBlock> CATENARY_MAST =
            catenary("catenary_mast", CFRCatenaryBlock.Mast::new,
                    MapColor.METAL, SoundType.METAL);
    public static final DeferredBlock<CFRCatenaryBlock> CATENARY_CANTILEVER =
            catenary("catenary_cantilever", CFRCatenaryBlock.Cantilever::new, MapColor.METAL, SoundType.METAL);
    public static final DeferredBlock<CFRCatenaryBlock> CATENARY_DOUBLE_CANTILEVER =
            catenary("catenary_double_cantilever", CFRCatenaryBlock.DoubleCantilever::new, MapColor.METAL, SoundType.METAL);
    // Keep the old column ID so its placed blocks can load as ordinary masts.
    public static final DeferredBlock<CFRCatenaryBlock> CATENARY_GANTRY_COLUMN =
            catenary("catenary_gantry_column", CFRCatenaryBlock.Mast::new,
                    MapColor.METAL, SoundType.METAL);
    public static final DeferredBlock<CFRCatenaryGantryBlock> CATENARY_GANTRY_BEAM = gantry("catenary_gantry_beam", false);
    public static final DeferredBlock<CFRCatenaryGantryBlock> CATENARY_GANTRY_HANGER = gantry("catenary_gantry_hanger", true);

    public static final DeferredBlock<CFRTracksideSignBlock> KILOMETRE_MARKER = trackside("kilometre_marker", Kind.KILOMETRE);
    public static final DeferredBlock<CFRTracksideSignBlock> HECTOMETRE_MARKER = trackside("hectometre_marker", Kind.HECTOMETRE);
    public static final DeferredBlock<CFRTracksideSignBlock> GRADIENT_BOARD = trackside("gradient_board", Kind.GRADIENT);
    public static final DeferredBlock<CFRTracksideSignBlock> SPEED_BOARD = trackside("speed_board", Kind.SPEED);
    public static final DeferredBlock<CFRTracksideSignBlock> HALT_BOARD = trackside("halt_board", Kind.HALT);
    public static final DeferredBlock<CFRTracksideSignBlock> STATION_BOARD = trackside("station_board", Kind.STATION);
    public static final DeferredBlock<CFRTracksideSignBlock> STATION_BOARD_BLUE =
            trackside("station_board_blue", Kind.STATION_BLUE);
    public static final DeferredBlock<CFRTracksideSignBlock> PLATFORM_BOARD = trackside("platform_board", Kind.PLATFORM);
    public static final DeferredBlock<CFRRoadSignBlock> ROAD_CROSSING_BARRIER =
            roadSign("road_crossing_barrier", CFRRoadSignBlock.Kind.BARRIER);
    public static final DeferredBlock<CFRRoadSignBlock> ROAD_CROSSING_OPEN =
            roadSign("road_crossing_open", CFRRoadSignBlock.Kind.OPEN);
    public static final DeferredBlock<CFRRoadSignBlock> ROAD_CROSSING_COUNTDOWN =
            roadSign("road_crossing_countdown", CFRRoadSignBlock.Kind.COUNTDOWN);

    public static final DeferredBlock<CFRSignalBlock> SIGNAL_CONTROLLER = BLOCKS.register(
            "signal_controller",
            () -> new CFRSignalBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final DeferredBlock<CFRSignalBaseBlock> SIGNAL_BASE = BLOCKS.register(
            "signal_base",
            () -> new CFRSignalBaseBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(3.0F, 8.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion())
    );

    public static final DeferredBlock<CFRSignalPoleBlock> SIGNAL_POLE = BLOCKS.register(
            "signal_pole",
            () -> new CFRSignalPoleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5F, 7.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final DeferredBlock<CFRSignalBridgeBeamBlock> SIGNAL_BRIDGE_BEAM = BLOCKS.register(
            "signal_bridge_beam",
            () -> new CFRSignalBridgeBeamBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0F, 8.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    private CFRBlocks() {
    }

    private static DeferredBlock<CFRCatenaryBlock> catenary(String name, Function<BlockBehaviour.Properties, CFRCatenaryBlock> factory,
            MapColor color, SoundType sound) {
        return BLOCKS.register(name, () -> factory.apply(BlockBehaviour.Properties.of()
                .mapColor(color).strength(2.5F, 6.0F).sound(sound).noOcclusion()));
    }

    private static DeferredBlock<CFRCatenaryGantryBlock> gantry(String name, boolean hanger) {
        return BLOCKS.register(name, () -> {
            var properties = BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(2.5F, 6.0F).sound(SoundType.METAL).noOcclusion();
            return hanger ? new CFRCatenaryGantryBlock.Hanger(properties) : new CFRCatenaryGantryBeamBlock(properties);
        });
    }

    private static DeferredBlock<CFRTracksideSignBlock> trackside(String name, Kind kind) {
        return BLOCKS.register(name, () -> new CFRTracksideSignBlock(BlockBehaviour.Properties.of()
                .mapColor(kind.board() || kind == Kind.PLATFORM ? MapColor.COLOR_BLUE : MapColor.METAL)
                .strength(0.8F, 2.0F).sound(kind.distance() ? SoundType.STONE : SoundType.METAL)
                .noCollission().noOcclusion(), kind));
    }

    private static DeferredBlock<CFRRoadSignBlock> roadSign(String name, CFRRoadSignBlock.Kind kind) {
        return BLOCKS.register(name, () -> new CFRRoadSignBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(0.8F, 2.0F).sound(SoundType.METAL)
                .noCollission().noOcclusion(), kind));
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.addAlias(REMOVED_CAUTION_SIGN, ResourceLocation.withDefaultNamespace("air"));
        BLOCKS.register(modEventBus);
    }
}
