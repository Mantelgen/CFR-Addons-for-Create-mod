package ro.cfrsignals.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.content.trains.signal.SignalBlockEntity.OverlayState;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour.RenderedTrackOverlayType;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import ro.cfrsignals.block.CFRSignalBlock;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.blockentity.CFRSignalBlockEntity;
import ro.cfrsignals.client.model.CFRLadderModel;
import ro.cfrsignals.client.model.CFRSignalModels;
import ro.cfrsignals.client.model.CFRSignalVisualLayout;
import ro.cfrsignals.config.CFRSignalConfiguration;
import ro.cfrsignals.config.CFRSignalConfiguration.SignalFamily;
import ro.cfrsignals.config.AuxiliaryIndicator;
import ro.cfrsignals.config.SignalFinish;
import ro.cfrsignals.config.SignalHeadAlignment;
import ro.cfrsignals.config.SignalMount;
import ro.cfrsignals.signal.CFRSignalAspect;
import ro.cfrsignals.signal.CFRSignalAssembly;
import ro.cfrsignals.signal.CFRSemaphoreAnimation;

public final class CFRSignalRenderer implements BlockEntityRenderer<CFRSignalBlockEntity> {
    private static final RenderType MODEL_RENDER_TYPE = RenderType.cutout();
    private static final RenderType MODEL_VERTEX_RENDER_TYPE = RenderType.entityCutoutNoCull(
            InventoryMenu.BLOCK_ATLAS
    );
    private static final Set<ModelResourceLocation> REPORTED_MISSING_MODELS = ConcurrentHashMap.newKeySet();

    private final BlockRenderDispatcher blockRenderer;
    private final Font font;

    public CFRSignalRenderer(BlockEntityRendererProvider.Context context) {
        blockRenderer = context.getBlockRenderDispatcher();
        font = context.getFont();
    }

    @Override
    public void render(
            CFRSignalBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        Direction facing = blockEntity.getBlockState().getValue(CFRSignalBlock.FACING);
        CFRSignalAspect aspect = blockEntity.getAspect();
        CFRSignalConfiguration configuration = blockEntity.getConfiguration();

        poseStack.pushPose();
        rotateToFacing(poseStack, facing);
        renderAssembly(blockEntity, configuration, aspect, partialTick, poseStack, buffer,
                packedLight, packedOverlay, shouldRenderIdentificationText(blockEntity));
        poseStack.popPose();
        renderTrackOverlay(blockEntity, poseStack, buffer, packedLight, packedOverlay);
    }

    private static void renderTrackOverlay(CFRSignalBlockEntity signal, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        OverlayState overlay = signal.getTrackOverlay();
        if (overlay == OverlayState.SKIP || signal.getLevel() == null || !signal.isCreateControlled()) {
            return;
        }
        var target = signal.getTrackTargeting();
        BlockPos track = target.getGlobalPosition();
        BlockPos offset = track.subtract(signal.getBlockPos());
        poseStack.pushPose();
        poseStack.translate(offset.getX(), offset.getY(), offset.getZ());
        TrackTargetingBehaviour.render(signal.getLevel(), track, target.getTargetDirection(),
                target.getTargetBezier(), poseStack, buffer, packedLight, packedOverlay,
                overlay == OverlayState.DUAL ? RenderedTrackOverlayType.DUAL_SIGNAL : RenderedTrackOverlayType.SIGNAL,
                1.0F);
        poseStack.popPose();
    }

    public void renderPreview(CFRSignalBlockEntity blockEntity, CFRSignalConfiguration draft,
            PoseStack poseStack, MultiBufferSource buffer) {
        CFRSignalAspect aspect = blockEntity.getAspect();
        if (aspect == CFRSignalAspect.YELLOW && !draft.family().supportsYellow()) {
            aspect = CFRSignalAspect.RED;
        }
        if (draft.mount() == SignalMount.MAST) {
            poseStack.pushPose();
            poseStack.translate(0, -1, 0);
            renderInlinePoleSegment(draft, blockEntity, poseStack, buffer,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
        renderAssembly(blockEntity, draft, aspect, 0, poseStack, buffer, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, true);
    }

    private void renderAssembly(CFRSignalBlockEntity blockEntity, CFRSignalConfiguration configuration,
            CFRSignalAspect aspect, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, boolean showPlateText) {
        poseStack.pushPose();
        if (configuration.mount() == SignalMount.WALL) {
            renderModel(
                    CFRSignalModels.WALL_BRACKET,
                    blockEntity,
                    poseStack,
                    buffer,
                    packedLight,
                    packedOverlay
            );
        } else if (configuration.mount() == SignalMount.CANTILEVER) {
            renderModel(
                    configuration.family() == SignalFamily.MECHANICAL_SEMAPHORE
                            ? CFRSignalModels.MECHANICAL_BRIDGE_PEDESTAL
                            : CFRSignalModels.OVERHEAD_HANGER,
                    blockEntity,
                    poseStack,
                    buffer,
                    packedLight,
                    packedOverlay
            );
        } else if (configuration.mount() == SignalMount.POLE_INLINE) {
            renderInlinePoleSegment(
                    configuration, blockEntity, poseStack, buffer, packedLight, packedOverlay
            );
        } else {
            // Match the original mast connection: the head overlaps the top pole by half a block.
            poseStack.translate(0.0D, -0.5D, 0.0D);
        }
        float headRotation = blockEntity.headRotationDegrees(configuration.facing());
        if (headRotation != 0) {
            rotateAroundPole(poseStack, headRotation);
        }
        renderConfiguredHead(
                configuration, aspect, 0.0D, 0.0D, blockEntity, partialTick,
                poseStack, buffer, packedLight, packedOverlay
        );
        renderHeadIdentificationPlate(
                configuration, blockEntity, poseStack, buffer, packedLight, packedOverlay, showPlateText
        );

        poseStack.popPose();
    }

    private void renderConfiguredHead(
            CFRSignalConfiguration configuration,
            CFRSignalAspect aspect,
            double headX,
            double headY,
            CFRSignalBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        poseStack.pushPose();
        poseStack.translate(headX, headY, 0.0D);
        if (configuration.family() == SignalFamily.MECHANICAL_SEMAPHORE) {
            if (configuration.mount() == SignalMount.POLE_INLINE) {
                poseStack.translate(
                        0.0D,
                        0.0D,
                        CFRSignalVisualLayout.mechanicalInlineForwardOffsetZ()
                );
            }
            renderSemaphore(
                    blockEntity,
                    configuration,
                aspect,
                    partialTick,
                    poseStack,
                    buffer,
                    packedLight,
                    packedOverlay
            );
            poseStack.popPose();
            return;
        }

        if (configuration.mount() == SignalMount.MAST
                || configuration.mount() == SignalMount.POLE_INLINE) {
            renderHeadMountingBracket(
                    configuration.mount() == SignalMount.POLE_INLINE
                            ? SignalHeadAlignment.CENTER
                            : configuration.headAlignment(),
                    blockEntity,
                    poseStack,
                    buffer,
                    packedLight,
                    packedOverlay
            );
        }
        poseStack.translate(
                configuration.mount() == SignalMount.MAST
                        ? CFRSignalVisualLayout.headOffsetX(configuration.headAlignment())
                        : 0.0D,
                0.0D,
                CFRSignalVisualLayout.headForwardOffsetZ(configuration.mount())
        );
        var layout = CFRSignalVisualLayout.headLayout(configuration);
        poseStack.translate(0.5D, layout.originY(), 0.5D);
        // Enlarge the face and lenses without moving the rear spine away from the pole.
        poseStack.scale(layout.scale(), layout.scale(), 1.0F);
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        renderFamilyHead(configuration.family(), aspect, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        if (layout.hasLowerPanel()) {
            renderAuxiliaryIndicator(layout.lowerPanelY(), false,
                    layout.hasUpperPanel() ? AuxiliaryIndicator.NONE : configuration.auxiliaryIndicator(),
                    blockEntity, poseStack, buffer, packedLight, packedOverlay);
        }
        if (layout.hasUpperPanel()) {
            renderAuxiliaryIndicator(layout.upperPanelY(), true, configuration.auxiliaryIndicator(),
                    blockEntity, poseStack, buffer, packedLight, packedOverlay);
        }

        poseStack.popPose();
    }

    private static double cantileverHeadOffsetX(SignalHeadAlignment alignment) {
        double direction = alignment == SignalHeadAlignment.RIGHT ? 1.0D : -1.0D;
        return direction;
    }

    private void renderMountStructure(
            CFRSignalConfiguration configuration,
            int mastHeight,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        switch (configuration.mount()) {
            case DWARF -> renderModel(
                    CFRSignalModels.DWARF_BASE, blockEntity, poseStack, buffer, packedLight, packedOverlay
            );
            case MAST -> {
                renderModel(
                        CFRSignalModels.CONCRETE_BASE,
                        blockEntity,
                        poseStack,
                        buffer,
                        packedLight,
                        packedOverlay
                );
                renderMastColumn(
                        0.0D, configuration, mastHeight, blockEntity, poseStack, buffer, packedLight, packedOverlay
                );
            }
            case CANTILEVER -> {
                renderModel(
                        CFRSignalModels.CONCRETE_BASE,
                        blockEntity,
                        poseStack,
                        buffer,
                        packedLight,
                        packedOverlay
                );
                renderMastColumn(
                        0.0D, configuration, mastHeight, blockEntity, poseStack, buffer, packedLight, packedOverlay
                );
                int beamSegments = 3;
                double firstBeamX = configuration.headAlignment() == SignalHeadAlignment.RIGHT
                        ? 0.0D
                        : -beamSegments + 1.0D;
                renderBeam(
                        firstBeamX, beamSegments, mastHeight,
                        blockEntity, poseStack, buffer, packedLight, packedOverlay
                );
            }
            case POLE_INLINE -> renderInlinePoleSegment(
                    configuration, blockEntity, poseStack, buffer, packedLight, packedOverlay
            );
            case WALL -> renderModel(
                    CFRSignalModels.WALL_BRACKET,
                    blockEntity,
                    poseStack,
                    buffer,
                    packedLight,
                    packedOverlay
            );
        }
    }

    private void renderMastColumn(
            double offsetX,
            CFRSignalConfiguration configuration,
            int mastHeight,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        boolean mechanical = configuration.family() == SignalFamily.MECHANICAL_SEMAPHORE;
        for (int segment = 0; segment < mastHeight; segment++) {
            ModelResourceLocation model;
            if (configuration.finish() == SignalFinish.MODERN_GRAY) {
                model = CFRSignalModels.MODERN_GRAY_MAST;
            } else if (mechanical) {
                model = segment % 2 == 0
                        ? CFRSignalModels.MECHANICAL_MAST_RED
                        : CFRSignalModels.MECHANICAL_MAST_WHITE;
            } else {
                model = segment % 2 == 0 ? CFRSignalModels.MAST_RED : CFRSignalModels.MAST_WHITE;
            }
            poseStack.pushPose();
            poseStack.translate(offsetX, 0.25D + segment, 0.0D);
            renderModel(model, blockEntity, poseStack, buffer, packedLight, packedOverlay);
            poseStack.popPose();
        }
    }

    private void renderInlinePoleSegment(
            CFRSignalConfiguration configuration,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        boolean white = blockEntity.getLevel() != null
                && CFRSignalAssembly.inlineSegmentIsWhite(
                        blockEntity.getLevel(), blockEntity.getBlockPos()
                );
        ModelResourceLocation mastModel;
        if (configuration.finish() == SignalFinish.MODERN_GRAY) {
            mastModel = CFRSignalModels.MODERN_GRAY_MAST;
        } else if (configuration.family() == SignalFamily.MECHANICAL_SEMAPHORE) {
            mastModel = white
                    ? CFRSignalModels.MECHANICAL_MAST_WHITE
                    : CFRSignalModels.MECHANICAL_MAST_RED;
        } else {
            mastModel = white ? CFRSignalModels.MAST_WHITE : CFRSignalModels.MAST_RED;
        }
        renderModel(mastModel, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        poseStack.pushPose();
        ModelData ladderData = ModelData.EMPTY;
        if (configuration.mount() == SignalMount.POLE_INLINE && blockEntity.getLevel() != null) {
            int rotation = CFRSignalAssembly.inlineSupportRotation(blockEntity.getLevel(), blockEntity.getBlockPos());
            rotateAroundPole(poseStack, -45F * rotation);
            ladderData = CFRLadderModel.sectionData(blockEntity.getLevel(), blockEntity.getBlockPos());
        }
        renderModel(
                configuration.family() == SignalFamily.MECHANICAL_SEMAPHORE
                        ? CFRSignalModels.MECHANICAL_LADDER_SEGMENT
                        : CFRSignalModels.LADDER_SEGMENT,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay,
                ladderData
        );
        poseStack.popPose();
    }

    private void renderBeam(
            double firstX,
            int segments,
            int mastHeight,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        for (int segment = 0; segment < segments; segment++) {
            poseStack.pushPose();
            poseStack.translate(firstX + segment, mastHeight - 1.0D, 0.0D);
            renderModel(
                    CFRSignalModels.OVERHEAD_BEAM_SEGMENT,
                    blockEntity,
                    poseStack,
                    buffer,
                    packedLight,
                    packedOverlay
            );
            poseStack.popPose();
        }
    }

    private void renderAccessories(
            CFRSignalConfiguration configuration,
            int mastHeight,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        double supportX = 0.0D;
        if (configuration.mount().hasElevatedSupport() && configuration.ladderEnabled()) {
            for (int segment = 0; segment < mastHeight; segment++) {
                poseStack.pushPose();
                poseStack.translate(supportX, 0.25D + segment, 0.0D);
                renderModel(
                        configuration.family() == SignalFamily.MECHANICAL_SEMAPHORE
                                ? CFRSignalModels.MECHANICAL_LADDER_SEGMENT
                                : CFRSignalModels.LADDER_SEGMENT,
                        blockEntity,
                        poseStack,
                        buffer,
                        packedLight,
                        packedOverlay
                );
                poseStack.popPose();
            }
        }

        if (configuration.mount().hasElevatedSupport() && configuration.electricalBoxEnabled()) {
            poseStack.pushPose();
            poseStack.translate(supportX, 0.3D, 0.0D);
            renderModel(CFRSignalModels.ELECTRICAL_BOX, blockEntity, poseStack, buffer, packedLight, packedOverlay);
            poseStack.popPose();
        }

        if (configuration.identificationPlateEnabled()) {
            poseStack.pushPose();
            double plateY = switch (configuration.mount()) {
                case DWARF -> 0.05D;
                case WALL -> -0.35D;
                case MAST, CANTILEVER, POLE_INLINE -> CFRSignalVisualLayout.identificationPlateOffsetY(
                        configuration.family(), mastHeight, configuration.identificationPlatePosition()
                );
            };
            poseStack.translate(supportX, plateY, 0.0D);
            if (configuration.mount() == SignalMount.WALL) {
                renderModel(
                        CFRSignalModels.WALL_PLATE_BRACKET,
                        blockEntity,
                        poseStack,
                        buffer,
                        packedLight,
                        packedOverlay
                );
            }
            poseStack.translate(0.5D, 0.0D, 0.5D);
            float plateScale = configuration.mount() == SignalMount.DWARF
                    || configuration.mount() == SignalMount.WALL
                    ? 0.85F
                    : CFRSignalVisualLayout.identificationPlateScale();
            poseStack.scale(plateScale, plateScale, plateScale);
            poseStack.translate(-0.5D, 0.0D, -0.5D);
            renderModel(
                    CFRSignalModels.IDENTIFICATION_PLATE,
                    blockEntity,
                    poseStack,
                    buffer,
                    packedLight,
                    packedOverlay
            );
            if (shouldRenderIdentificationText(blockEntity)) {
                renderIdentificationText(configuration.identificationText(), poseStack, buffer, packedLight);
            }
            poseStack.popPose();
        }
    }

    private void renderHeadIdentificationPlate(
            CFRSignalConfiguration configuration,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay,
            boolean showPlateText
    ) {
        if (!configuration.identificationPlateEnabled()) {
            return;
        }
        poseStack.pushPose();
        boolean wallMounted = configuration.mount() == SignalMount.WALL;
        double plateX = configuration.mount() == SignalMount.MAST
                && configuration.family() != SignalFamily.MECHANICAL_SEMAPHORE
                ? CFRSignalVisualLayout.headOffsetX(configuration.headAlignment()) : 0;
        poseStack.translate(0, CFRSignalVisualLayout.plateOffset(configuration), 0);
        if (plateX != 0) {
            poseStack.pushPose();
            poseStack.translate(0.5, 0, 0.5);
            poseStack.scale(plateX < 0 ? -1 : 1, 1, 1);
            poseStack.translate(-0.5, 0, -0.5);
            renderModel(CFRSignalModels.SIDE_PLATE_SUPPORT, blockEntity, poseStack, buffer, packedLight, packedOverlay);
            poseStack.popPose();
            poseStack.translate(plateX, 0, 0);
        }
        if (wallMounted) {
            renderModel(
                    CFRSignalModels.WALL_PLATE_BRACKET,
                    blockEntity,
                    poseStack,
                    buffer,
                    packedLight,
                    packedOverlay
            );
        }
        poseStack.translate(0.5D, 0.0D, 0.5D);
        float plateScale = CFRSignalVisualLayout.plateScale(configuration.mount());
        poseStack.scale(plateScale, plateScale, plateScale);
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        renderModel(
                CFRSignalModels.IDENTIFICATION_PLATE,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        if (showPlateText) {
            renderIdentificationText(configuration.identificationText(), poseStack, buffer, packedLight);
        }
        poseStack.popPose();
    }

    private void renderFamilyHead(
            SignalFamily family,
            CFRSignalAspect aspect,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        switch (family) {
            case TWO_LIGHT -> renderTwoLightHead(
                    aspect, blockEntity, poseStack, buffer, packedLight, packedOverlay
            );
            case THREE_LIGHT -> renderThreeLightHead(
                    aspect, blockEntity, poseStack, buffer, packedLight, packedOverlay
            );
            case TMV -> renderTmvHead(
                    aspect, blockEntity, poseStack, buffer, packedLight, packedOverlay
            );
            case SHUNTING -> renderShuntingHead(
                    aspect, false, blockEntity, poseStack, buffer, packedLight, packedOverlay
            );
            case LEGACY_DWARF_ENTRY -> renderShuntingHead(
                    aspect, true, blockEntity, poseStack, buffer, packedLight, packedOverlay
            );
            case REPEATER -> renderRepeaterHead(
                    aspect, blockEntity, poseStack, buffer, packedLight, packedOverlay
            );
            case EMERGENCY -> renderEmergencyHead(
                    aspect, blockEntity, poseStack, buffer, packedLight, packedOverlay
            );
            case MECHANICAL_SEMAPHORE -> {
                // Rendered by the animated semaphore path before this switch.
            }
        }
    }

    private void renderTwoLightHead(
            CFRSignalAspect aspect,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        renderModel(CFRSignalModels.TWO_LIGHT_HEAD, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderModel(CFRSignalModels.TWO_LIGHT_HOODS, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderLamp(aspect == CFRSignalAspect.RED, CFRSignalModels.RED_LAMP_LIT,
                CFRSignalModels.RED_LAMP_DARK, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderLamp(aspect == CFRSignalAspect.GREEN, CFRSignalModels.GREEN_LAMP_LIT,
                CFRSignalModels.GREEN_LAMP_DARK, blockEntity, poseStack, buffer, packedLight, packedOverlay);
    }

    private void renderThreeLightHead(
            CFRSignalAspect aspect,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        renderModel(CFRSignalModels.THREE_LIGHT_HEAD, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderModel(CFRSignalModels.THREE_LIGHT_HOODS, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderLamp(aspect == CFRSignalAspect.RED, CFRSignalModels.THREE_LIGHT_RED_LIT,
                CFRSignalModels.THREE_LIGHT_RED_DARK, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderLamp(aspect == CFRSignalAspect.YELLOW, CFRSignalModels.THREE_LIGHT_YELLOW_LIT,
                CFRSignalModels.THREE_LIGHT_YELLOW_DARK, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderLamp(aspect == CFRSignalAspect.GREEN, CFRSignalModels.THREE_LIGHT_GREEN_LIT,
                CFRSignalModels.THREE_LIGHT_GREEN_DARK, blockEntity, poseStack, buffer, packedLight, packedOverlay);
    }

    private void renderTmvHead(
            CFRSignalAspect aspect,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        renderModel(CFRSignalModels.TMV_HEAD, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderModel(CFRSignalModels.THREE_LIGHT_HOODS, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderLamp(aspect == CFRSignalAspect.RED, CFRSignalModels.THREE_LIGHT_RED_LIT,
                CFRSignalModels.THREE_LIGHT_RED_DARK, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderLamp(aspect == CFRSignalAspect.YELLOW, CFRSignalModels.THREE_LIGHT_YELLOW_LIT,
                CFRSignalModels.THREE_LIGHT_YELLOW_DARK, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderLamp(aspect == CFRSignalAspect.GREEN, CFRSignalModels.THREE_LIGHT_GREEN_LIT,
                CFRSignalModels.THREE_LIGHT_GREEN_DARK, blockEntity, poseStack, buffer, packedLight, packedOverlay);
    }

    private void renderShuntingHead(
            CFRSignalAspect aspect,
            boolean legacyEntry,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        renderModel(CFRSignalModels.TWO_LIGHT_HEAD, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderModel(CFRSignalModels.TWO_LIGHT_HOODS, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderLamp(
                aspect == CFRSignalAspect.RED,
                legacyEntry ? CFRSignalModels.RED_LAMP_LIT : CFRSignalModels.SHUNTING_BLUE_LIT,
                legacyEntry ? CFRSignalModels.RED_LAMP_DARK : CFRSignalModels.SHUNTING_BLUE_DARK,
                blockEntity, poseStack, buffer, packedLight, packedOverlay
        );
        renderLamp(
                aspect == CFRSignalAspect.GREEN,
                CFRSignalModels.SHUNTING_LUNAR_LIT,
                CFRSignalModels.SHUNTING_LUNAR_DARK,
                blockEntity, poseStack, buffer, packedLight, packedOverlay
        );
    }

    private void renderRepeaterHead(
            CFRSignalAspect aspect,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        renderModel(CFRSignalModels.REPEATER_PANEL, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        ModelResourceLocation bars = switch (aspect) {
            case RED -> CFRSignalModels.REPEATER_STOP;
            case YELLOW -> CFRSignalModels.REPEATER_CAUTION;
            case GREEN -> CFRSignalModels.REPEATER_CLEAR;
            case OFF -> null;
        };
        if (bars != null) {
            renderModel(bars, blockEntity, poseStack, buffer, LightTexture.FULL_BRIGHT, packedOverlay);
        }
    }

    private void renderEmergencyHead(
            CFRSignalAspect aspect,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        renderModel(CFRSignalModels.EMERGENCY_DIAMOND, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        renderLamp(aspect == CFRSignalAspect.RED, CFRSignalModels.EMERGENCY_LAMP_LIT,
                CFRSignalModels.EMERGENCY_LAMP_DARK, blockEntity, poseStack, buffer, packedLight, packedOverlay);
    }

    private void renderAuxiliaryIndicator(
            double panelY,
            boolean upper,
            AuxiliaryIndicator indicator,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        poseStack.pushPose();
        poseStack.translate(0, panelY, 0);
        renderModel(CFRSignalModels.AUXILIARY_INDICATOR_PANEL, blockEntity, poseStack, buffer,
                packedLight, packedOverlay);
        poseStack.pushPose();
        if (upper) {
            poseStack.translate(0, -5.75 / 16, 0);
        }
        renderModel(CFRSignalModels.PANEL_LUGS, blockEntity, poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();
        if (!indicator.visible()) {
            poseStack.popPose();
            return;
        }
        String text = indicator.displayText();
        float scale = Math.min(0.024F, 0.34F / Math.max(1, font.width(text)));
        poseStack.translate(0.5D, -2.5 / 16, 6.85 / 16);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.scale(scale, -scale, scale);
        font.drawInBatch(
                text,
                -font.width(text) / 2.0F,
                -font.lineHeight / 2.0F,
                indicator.argbColor(),
                false,
                poseStack.last().pose(),
                buffer,
                Font.DisplayMode.POLYGON_OFFSET,
                0,
                LightTexture.FULL_BRIGHT
        );
        poseStack.popPose();
    }

    private void renderSemaphore(
            CFRSignalBlockEntity blockEntity,
            CFRSignalConfiguration configuration,
            CFRSignalAspect aspect,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        float armAngle = blockEntity.getConfiguration().family() == SignalFamily.MECHANICAL_SEMAPHORE
                ? blockEntity.getClientSemaphoreArmAngle(partialTick)
                : CFRSemaphoreAnimation.targetAngle(aspect);
        SignalHeadAlignment semaphoreAlignment = configuration.headAlignment();

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.75D, 0.5D);
        float semaphoreScale = CFRSignalVisualLayout.mechanicalSemaphoreScale();
        poseStack.scale(semaphoreScale, semaphoreScale, semaphoreScale);
        poseStack.translate(-0.5D, -0.75D, -0.5D);

        renderModel(
                CFRSignalModels.SEMAPHORE_MECHANISM_HOUSING,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        if (configuration.showsSemaphoreLamps()) {
            renderSemaphoreLamps(
                    blockEntity,
                    aspect,
                    semaphoreAlignment,
                    poseStack,
                    buffer,
                    packedLight,
                    packedOverlay
            );
        }

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.75D, 0.5D);
        applySemaphoreMounting(poseStack, semaphoreAlignment);
        poseStack.translate(-0.5D, -0.75D, -0.5D);
        poseStack.translate(0.4375D, 0.71875D, 0.546875D);
        poseStack.mulPose(Axis.ZP.rotationDegrees(CFRSemaphoreAnimation.linkageAngle(armAngle)));
        poseStack.translate(-0.4375D, -0.71875D, -0.546875D);
        renderModel(
                CFRSignalModels.SEMAPHORE_LINKAGE,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.75D, 0.5D);
        applySemaphoreMounting(poseStack, semaphoreAlignment);
        poseStack.mulPose(Axis.ZP.rotationDegrees(armAngle));
        poseStack.translate(-0.5D, -0.75D, -0.5D);
        renderModel(
                CFRSignalModels.SEMAPHORE_ARM,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.0D);
        renderModel(
                CFRSignalModels.SEMAPHORE_ARM_EXTENSION,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        renderModel(
                CFRSignalModels.SEMAPHORE_ARM_END,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        poseStack.popPose();
        renderModel(
                CFRSignalModels.SEMAPHORE_COUNTERWEIGHT,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        poseStack.popPose();

        renderModel(
                CFRSignalModels.SEMAPHORE_PIVOT,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        poseStack.popPose();
    }

    private void renderSemaphoreLamps(
            CFRSignalBlockEntity blockEntity,
            CFRSignalAspect aspect,
            SignalHeadAlignment semaphoreAlignment,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.75D, 0.5D);
        applySemaphoreMounting(poseStack, semaphoreAlignment);
        poseStack.translate(-0.5D, -0.75D, -0.5D);
        poseStack.translate(0.18D, -0.05D, 0.0D);
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.scale(0.62F, 0.62F, 0.62F);
        poseStack.translate(-0.5D, 0.0D, -0.5D);

        renderModel(
                CFRSignalModels.TWO_LIGHT_HEAD,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        renderModel(
                CFRSignalModels.TWO_LIGHT_HOODS,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        renderLamp(
                aspect == CFRSignalAspect.RED,
                CFRSignalModels.RED_LAMP_LIT,
                CFRSignalModels.RED_LAMP_DARK,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        renderLamp(
                aspect == CFRSignalAspect.GREEN,
                CFRSignalModels.GREEN_LAMP_LIT,
                CFRSignalModels.GREEN_LAMP_DARK,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        poseStack.popPose();
    }

    private static void applySemaphoreMounting(
            PoseStack poseStack,
            SignalHeadAlignment headAlignment
    ) {
        poseStack.scale(
                CFRSignalVisualLayout.mechanicalArmScaleX(headAlignment),
                1.0F,
                1.0F
        );
    }

    private void renderHeadMountingBracket(
            SignalHeadAlignment alignment,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        if (!CFRSignalVisualLayout.needsSideBracket(alignment)) {
            renderModel(
                    CFRSignalModels.HEAD_CENTER_MOUNT_BRACKET,
                    blockEntity,
                    poseStack,
                    buffer,
                    packedLight,
                    packedOverlay
            );
            return;
        }

        poseStack.pushPose();
        if (CFRSignalVisualLayout.mirrorSideBracket(alignment)) {
            poseStack.translate(0.5D, 0.0D, 0.0D);
            poseStack.scale(-1.0F, 1.0F, 1.0F);
            poseStack.translate(-0.5D, 0.0D, 0.0D);
        }
        renderModel(
                CFRSignalModels.HEAD_SIDE_MOUNT_BRACKET,
                blockEntity,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );
        poseStack.popPose();
    }

    private void renderIdentificationText(
            String text,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    ) {
        if (text.isEmpty()) {
            return;
        }
        float textScale = CFRSignalVisualLayout.identificationTextScale(font.width(text));
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.105D, CFRSignalVisualLayout.identificationTextOffsetZ());
        poseStack.mulPose(Axis.YP.rotationDegrees(CFRSignalVisualLayout.identificationTextYRotation()));
        poseStack.scale(textScale, -textScale, textScale);
        font.drawInBatch(
                text,
                -font.width(text) / 2.0F,
                -font.lineHeight / 2.0F,
                0xFF181818,
                false,
                poseStack.last().pose(),
                buffer,
                Font.DisplayMode.POLYGON_OFFSET,
                0,
                packedLight
        );
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CFRSignalBlockEntity signal) {
        // NeoForge checks the renderer's bounds even for off-screen block entities.
        AABB bounds = signal.getRenderBoundingBox();
        if (signal.getTrackOverlay() == OverlayState.SKIP || signal.getLevel() == null) {
            return bounds;
        }
        // The marker can be several blocks below the controller, or partway along a curve.
        BlockPos marker = signal.getTrackTargeting().getPositionForMapMarker();
        return bounds.minmax(new AABB(marker).inflate(1.0D));
    }

    @Override
    public boolean shouldRenderOffScreen(CFRSignalBlockEntity blockEntity) {
        // Mechanical arms and side-aligned heads extend outside the head block.
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    private static boolean shouldRenderIdentificationText(CFRSignalBlockEntity blockEntity) {
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        BlockPos position = blockEntity.getBlockPos();
        double deltaX = camera.x - (position.getX() + 0.5D);
        double deltaY = camera.y - (position.getY() + 0.5D);
        double deltaZ = camera.z - (position.getZ() + 0.5D);
        return CFRSignalVisualLayout.shouldRenderIdentificationText(
                deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ
        );
    }

    private void renderLamp(
            boolean lit,
            ModelResourceLocation litModel,
            ModelResourceLocation darkModel,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        renderModel(
                lit ? litModel : darkModel,
                blockEntity,
                poseStack,
                buffer,
                lit ? LightTexture.FULL_BRIGHT : packedLight,
                packedOverlay
        );
    }

    private static void rotateToFacing(PoseStack poseStack, Direction facing) {
        float rotation = switch (facing) {
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
        rotateAroundPole(poseStack, rotation);
    }

    private static void rotateAroundPole(PoseStack poseStack, float rotation) {
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotation));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
    }

    private void renderModel(
            ModelResourceLocation location,
            CFRSignalBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        renderModel(location, blockEntity, poseStack, buffer, packedLight, packedOverlay, ModelData.EMPTY);
    }

    private void renderModel(ModelResourceLocation location, CFRSignalBlockEntity blockEntity,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay, ModelData data) {
        ModelManager modelManager = Minecraft.getInstance().getModelManager();
        BakedModel model = modelManager.getModel(location);
        if (model == modelManager.getMissingModel()) {
            if (REPORTED_MISSING_MODELS.add(location)) {
                CFRSignals.LOGGER.error(
                        "CFR signal component {} was not baked; skipping the missing-model cube",
                        location
                );
            }
            return;
        }
        VertexConsumer vertices = buffer.getBuffer(MODEL_VERTEX_RENDER_TYPE);
        blockRenderer.getModelRenderer().renderModel(
                poseStack.last(),
                vertices,
                blockEntity.getBlockState(),
                model,
                1.0F,
                1.0F,
                1.0F,
                packedLight,
                packedOverlay,
                data,
                MODEL_RENDER_TYPE
        );
    }
}
