package ro.cfrsignals.client;

import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.client.model.CFRCatenaryHolderModel;
import ro.cfrsignals.client.model.CFRLadderModel;
import ro.cfrsignals.client.model.CFRSignalModels;
import ro.cfrsignals.client.ponder.CFRPonderPlugin;
import ro.cfrsignals.client.renderer.CFRCrossingCoverage;
import ro.cfrsignals.client.renderer.CFRLevelCrossingRenderer;
import ro.cfrsignals.client.renderer.CFRSignalRenderer;
import ro.cfrsignals.client.renderer.CFRTracksideSignRenderer;
import ro.cfrsignals.registry.CFRBlockEntities;
import ro.cfrsignals.client.screen.CFRSignalConfigurationScreen;
import ro.cfrsignals.client.screen.CFRCrossingConfigurationScreen;
import ro.cfrsignals.client.screen.CFRTracksideSignScreen;
import ro.cfrsignals.network.CFRNetwork;
import ro.cfrsignals.network.CrossingConfigurationPayload;
import ro.cfrsignals.network.OpenSignalConfigurationPayload;
import ro.cfrsignals.network.TracksideSignPayload;

@Mod(value = CFRSignals.MOD_ID, dist = Dist.CLIENT)
public final class CFRSignalsClient {
    public CFRSignalsClient(IEventBus modEventBus) {
        PonderIndex.addPlugin(new CFRPonderPlugin());
        modEventBus.addListener(this::registerRenderers);
        modEventBus.addListener(this::registerAdditionalModels);
        modEventBus.addListener(CFRLadderModel::register);
        modEventBus.addListener(CFRCatenaryHolderModel::register);
        modEventBus.addListener(this::registerClientPayloads);
        NeoForge.EVENT_BUS.addListener(CFRCrossingCoverage::tick);
    }

    private void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CFRBlockEntities.TRACKSIDE_SIGN.get(), CFRTracksideSignRenderer::new);
        event.registerBlockEntityRenderer(CFRBlockEntities.LEVEL_CROSSING.get(), CFRLevelCrossingRenderer::new);
        event.registerBlockEntityRenderer(
                CFRBlockEntities.SIGNAL_CONTROLLER.get(),
                CFRSignalRenderer::new
        );
    }

    private void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        CFRSignalModels.registerAdditional(event);
    }

    private void registerClientPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(CFRNetwork.VERSION)
                .playToClient(
                        OpenSignalConfigurationPayload.TYPE,
                        OpenSignalConfigurationPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(
                                () -> CFRSignalConfigurationScreen.open(payload)
                        )
                )
                .playToClient(CrossingConfigurationPayload.Open.TYPE, CrossingConfigurationPayload.Open.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() ->
                                Minecraft.getInstance().setScreen(new CFRCrossingConfigurationScreen(payload))))
                .playToClient(CrossingConfigurationPayload.Coverage.TYPE,
                        CrossingConfigurationPayload.Coverage.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> CFRCrossingCoverage.show(payload)))
                .playToClient(TracksideSignPayload.Open.TYPE, TracksideSignPayload.Open.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> CFRTracksideSignScreen.open(payload)));
    }
}
