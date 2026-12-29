package ro.cfrsignals.registry;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.trains.track.TrackTargetingBlockItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.item.CFRSignalControllerItem;
import ro.cfrsignals.item.CFRWireSpoolItem;
import ro.cfrsignals.item.CFRSignalWrenchItem;

public final class CFRItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CFRSignals.MOD_ID);

    public static final DeferredItem<BlockItem> TEST_BLOCK = ITEMS.registerSimpleBlockItem(
            "test_block",
            CFRBlocks.TEST_BLOCK
    );

    public static final DeferredItem<TrackTargetingBlockItem> SIGNAL_CONTROLLER = ITEMS.register(
            "signal_controller",
            () -> new CFRSignalControllerItem(
                    CFRBlocks.SIGNAL_CONTROLLER.get(),
                    new Item.Properties()
            )
    );

    public static final DeferredItem<BlockItem> LEVEL_CROSSING = ITEMS.registerSimpleBlockItem(
            "level_crossing", CFRBlocks.LEVEL_CROSSING
    );

    public static final DeferredItem<BlockItem> CROSSBUCK = ITEMS.registerSimpleBlockItem(
            "crossbuck", CFRBlocks.CROSSBUCK
    );

    public static final DeferredItem<BlockItem> STATION_SPEAKER = ITEMS.registerSimpleBlockItem(CFRBlocks.STATION_SPEAKER);

    public static final DeferredItem<BlockItem> CATENARY_BASE =
            ITEMS.registerSimpleBlockItem("catenary_base", CFRBlocks.CATENARY_BASE);
    public static final DeferredItem<BlockItem> CATENARY_MAST =
            ITEMS.registerSimpleBlockItem("catenary_mast", CFRBlocks.CATENARY_MAST);
    public static final DeferredItem<BlockItem> CATENARY_CANTILEVER =
            ITEMS.registerSimpleBlockItem("catenary_cantilever", CFRBlocks.CATENARY_CANTILEVER);
    public static final DeferredItem<BlockItem> CATENARY_DOUBLE_CANTILEVER =
            ITEMS.registerSimpleBlockItem("catenary_double_cantilever", CFRBlocks.CATENARY_DOUBLE_CANTILEVER);
    public static final DeferredItem<Item> WIRE_SPOOL = ITEMS.register("wire_spool", CFRWireSpoolItem::new);
    public static final DeferredItem<BlockItem> CATENARY_GANTRY_COLUMN =
            ITEMS.registerSimpleBlockItem("catenary_gantry_column", CFRBlocks.CATENARY_GANTRY_COLUMN);
    public static final DeferredItem<BlockItem> CATENARY_GANTRY_BEAM =
            ITEMS.registerSimpleBlockItem("catenary_gantry_beam", CFRBlocks.CATENARY_GANTRY_BEAM);
    public static final DeferredItem<BlockItem> CATENARY_GANTRY_HANGER =
            ITEMS.registerSimpleBlockItem("catenary_gantry_hanger", CFRBlocks.CATENARY_GANTRY_HANGER);

    public static final DeferredItem<BlockItem> KILOMETRE_MARKER = ITEMS.registerSimpleBlockItem(CFRBlocks.KILOMETRE_MARKER);
    public static final DeferredItem<BlockItem> HECTOMETRE_MARKER = ITEMS.registerSimpleBlockItem(CFRBlocks.HECTOMETRE_MARKER);
    public static final DeferredItem<BlockItem> GRADIENT_BOARD = ITEMS.registerSimpleBlockItem(CFRBlocks.GRADIENT_BOARD);
    public static final DeferredItem<BlockItem> SPEED_BOARD = ITEMS.registerSimpleBlockItem(CFRBlocks.SPEED_BOARD);
    public static final DeferredItem<BlockItem> HALT_BOARD = ITEMS.registerSimpleBlockItem(CFRBlocks.HALT_BOARD);
    public static final DeferredItem<BlockItem> PLATFORM_BOARD = ITEMS.registerSimpleBlockItem(CFRBlocks.PLATFORM_BOARD);
    public static final DeferredItem<BlockItem> STATION_BOARD = ITEMS.registerSimpleBlockItem(CFRBlocks.STATION_BOARD);
    public static final DeferredItem<BlockItem> STATION_BOARD_BLUE = ITEMS.registerSimpleBlockItem(CFRBlocks.STATION_BOARD_BLUE);
    public static final DeferredItem<BlockItem> ROAD_CROSSING_BARRIER = ITEMS.registerSimpleBlockItem(CFRBlocks.ROAD_CROSSING_BARRIER);
    public static final DeferredItem<BlockItem> ROAD_CROSSING_OPEN = ITEMS.registerSimpleBlockItem(CFRBlocks.ROAD_CROSSING_OPEN);
    public static final DeferredItem<BlockItem> ROAD_CROSSING_COUNTDOWN = ITEMS.registerSimpleBlockItem(CFRBlocks.ROAD_CROSSING_COUNTDOWN);

    public static final DeferredItem<BlockItem> SIGNAL_BASE = ITEMS.registerSimpleBlockItem(
            "signal_base",
            CFRBlocks.SIGNAL_BASE
    );

    public static final DeferredItem<BlockItem> SIGNAL_POLE = ITEMS.registerSimpleBlockItem(
            "signal_pole",
            CFRBlocks.SIGNAL_POLE
    );

    public static final DeferredItem<BlockItem> SIGNAL_BRIDGE_BEAM = ITEMS.registerSimpleBlockItem(
            "signal_bridge_beam",
            CFRBlocks.SIGNAL_BRIDGE_BEAM
    );

    public static final DeferredItem<Item> SIGNAL_WRENCH = ITEMS.register(
            "signal_wrench",
            () -> new CFRSignalWrenchItem(new Item.Properties().stacksTo(1))
    );

    private CFRItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.addAlias(CFRBlocks.REMOVED_CAUTION_SIGN, ResourceLocation.withDefaultNamespace("air"));
        ITEMS.register(modEventBus);
    }

    /**
     * CFR signal configuration deliberately uses Create's native wrench. The legacy
     * CFR wrench stays registered only so old worlds do not lose existing item stacks.
     */
    public static boolean isSignalConfigurationTool(ItemStack stack) {
        return AllItems.WRENCH.isIn(stack);
    }
}
