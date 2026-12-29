package ro.cfrsignals.client;

import net.createmod.ponder.foundation.PonderIndex;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.block.CFRTracksideSignBlock;
import ro.cfrsignals.network.TracksideSignPayload;
import ro.cfrsignals.client.model.CFRCatenaryHolderModel;
import ro.cfrsignals.client.model.CFRLadderModel;
import ro.cfrsignals.client.model.CFRSignalModels;
import ro.cfrsignals.client.ponder.CFRPonderPlugin;
import ro.cfrsignals.client.screen.CFRRailMapScreen;
import ro.cfrsignals.client.renderer.CFRCrossingCoverage;
import ro.cfrsignals.client.renderer.CFRWireRenderer;
import ro.cfrsignals.client.renderer.CFRLevelCrossingRenderer;
import ro.cfrsignals.client.renderer.CFRSignalRenderer;
import ro.cfrsignals.client.renderer.CFRTracksideSignRenderer;
import ro.cfrsignals.registry.CFRBlockEntities;

@Mod(value = CFRSignals.MOD_ID, dist = Dist.CLIENT)
public final class CFRSignalsClient {
    private final KeyMapping railMap = new KeyMapping("key.cfrsignals.rail_map", GLFW.GLFW_KEY_M, "key.categories.cfrsignals");

    public CFRSignalsClient(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, CFRRailMapPreferences.SPEC, "cfrsignals-map.toml");
        PonderIndex.addPlugin(new CFRPonderPlugin());
        modEventBus.addListener(this::registerRenderers);
        modEventBus.addListener(this::registerAdditionalModels);
        modEventBus.addListener(CFRLadderModel::register);
        modEventBus.addListener(CFRCatenaryHolderModel::register);
        modEventBus.addListener(this::registerKeys);
        NeoForge.EVENT_BUS.addListener(this::openRailMap);
        NeoForge.EVENT_BUS.addListener(CFRCrossingCoverage::tick);
        NeoForge.EVENT_BUS.addListener(CFRCatenaryClick::useExtendedArm);
        NeoForge.EVENT_BUS.addListener(this::useFreestandingBoard);
    }

    private void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(railMap);
    }

    private void openRailMap(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (railMap.consumeClick() && client.player != null && client.screen == null) {
            client.setScreen(new CFRRailMapScreen());
        }
    }

    private void useFreestandingBoard(InputEvent.InteractionKeyMappingTriggered event) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || player == null
                || player.isSpectator() || player.isShiftKeyDown() || !player.mayBuild()
                || !player.getMainHandItem().isEmpty()) {
            return;
        }
        var pos = CFRTracksideSignBlock.pickFreestandingBoard(player);
        if (pos == null || client.hitResult instanceof BlockHitResult hit && pos.equals(hit.getBlockPos())) {
            return;
        }
        PacketDistributor.sendToServer(new TracksideSignPayload.RequestOpen(pos));
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    private void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CFRBlockEntities.CANTILEVER.get(), CFRWireRenderer::new);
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
}
