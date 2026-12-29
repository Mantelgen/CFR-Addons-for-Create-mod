package ro.cfrsignals.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import ro.cfrsignals.CFRSignals;

public final class CFRCreativeTabs {
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CFRSignals.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.cfrsignals.main"))
                    .icon(() -> CFRItems.SIGNAL_CONTROLLER.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(CFRItems.SIGNAL_BASE.get());
                        output.accept(CFRItems.SIGNAL_POLE.get());
                        output.accept(CFRItems.SIGNAL_BRIDGE_BEAM.get());
                        output.accept(CFRItems.SIGNAL_CONTROLLER.get());
                        output.accept(CFRItems.LEVEL_CROSSING.get());
                        output.accept(CFRItems.CROSSBUCK.get());
                        output.accept(CFRItems.ROAD_CROSSING_BARRIER.get());
                        output.accept(CFRItems.ROAD_CROSSING_OPEN.get());
                        output.accept(CFRItems.ROAD_CROSSING_COUNTDOWN.get());
                        output.accept(CFRItems.CATENARY_BASE.get());
                        output.accept(CFRItems.CATENARY_MAST.get());
                        output.accept(CFRItems.CATENARY_CANTILEVER.get());
                        output.accept(CFRItems.CATENARY_DOUBLE_CANTILEVER.get());
                        output.accept(CFRItems.WIRE_SPOOL.get());
                        output.accept(CFRItems.CATENARY_GANTRY_BEAM.get());
                        output.accept(CFRItems.CATENARY_GANTRY_HANGER.get());
                        output.accept(CFRItems.KILOMETRE_MARKER.get());
                        output.accept(CFRItems.HECTOMETRE_MARKER.get());
                        output.accept(CFRItems.GRADIENT_BOARD.get());
                        output.accept(CFRItems.SPEED_BOARD.get());
                        output.accept(CFRItems.HALT_BOARD.get());
                        output.accept(CFRItems.STATION_BOARD.get());
                        output.accept(CFRItems.STATION_BOARD_BLUE.get());
                        output.accept(CFRItems.PLATFORM_BOARD.get());
                        output.accept(CFRItems.STATION_SPEAKER.get());
                    })
                    .build()
    );

    private CFRCreativeTabs() {
    }

    public static void register(IEventBus modEventBus) {
        TABS.register(modEventBus);
    }
}
