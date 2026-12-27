package ro.cfrsignals.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.createmod.ponder.api.level.PonderLevel;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import ro.cfrsignals.block.CFRLevelCrossingBlock;
import ro.cfrsignals.blockentity.CFRLevelCrossingBlockEntity;
import ro.cfrsignals.client.model.CFRSignalModels;
import ro.cfrsignals.config.CFRCrossingSettings;
import ro.cfrsignals.railway.CFRCrossingBarrier;

public final class CFRLevelCrossingRenderer implements BlockEntityRenderer<CFRLevelCrossingBlockEntity> {
    private static final float OPEN_ANGLE = 90;
    private static final double ARM_PIVOT_Y = 17.7 / 16;
    private static final double SEGMENT_LENGTH = 1.2;
    private static final RenderType MODEL_LAYER = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
    private final BlockRenderDispatcher blocks;
    private final Font font;

    public CFRLevelCrossingRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
        font = context.getFont();
    }

    @Override
    public void render(CFRLevelCrossingBlockEntity crossing, float partialTick, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        var state = crossing.getBlockState();
        boolean warning = state.getValue(CFRLevelCrossingBlock.POWERED);
        boolean ponder = crossing.getLevel() instanceof PonderLevel;
        long time = crossing.getLevel() instanceof PonderLevel demo
                ? demo.scene.getCurrentTime() : crossing.getLevel().getGameTime();
        pose.pushPose();
        float yaw = CFRCrossingBarrier.baseYaw(state.getValue(CFRLevelCrossingBlock.FACING));
        float arm = ponder ? crossing.previewArmProgress(partialTick) : crossing.armProgress(partialTick);
        renderModel(crossing, crossing.settings(), state.getValue(CFRLevelCrossingBlock.BARRIER), warning,
                ponder || crossing.isLinked(), time, arm, yaw, pose, buffer, light, overlay);
        pose.popPose();
    }

    public void renderPreview(CFRLevelCrossingBlockEntity crossing, CFRCrossingSettings settings, boolean barrier,
            boolean lowered, PoseStack pose, MultiBufferSource buffer) {
        pose.pushPose();
        renderModel(crossing, settings, barrier, lowered, true, 0, lowered ? 1 : 0,
                0, pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private void renderModel(CFRLevelCrossingBlockEntity crossing, CFRCrossingSettings settings, boolean barrier,
            boolean warning, boolean linked, long time, float arm, float yaw,
            PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw + settings.angle(crossing.automaticAngle())));
        pose.translate(-0.5, 0, -0.5);
        draw(CFRSignalModels.CROSSING_BASE, crossing, pose, buffer, light, overlay);
        pose.pushPose();
        pose.translate(0, 2, 0);
        draw(CFRSignalModels.CROSSING_POST, crossing, pose, buffer, light, overlay);
        pose.popPose();
        pose.pushPose();
        pose.translate(0.5, 1.3125, 0.2);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(0.013F, -0.013F, 0.013F);
        font.drawInBatch("STOP", -font.width("STOP") / 2F, -font.lineHeight / 2F, 0xFFFFFFFF,
                false, pose.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, light);
        pose.popPose();
        boolean left = (time / 10) % 2 == 0;
        lamp(crossing, pose, buffer, light, overlay, -0.55, 2.5, warning && left, false);
        lamp(crossing, pose, buffer, light, overlay, 0.55, 2.5, warning && !left, false);
        lamp(crossing, pose, buffer, light, overlay, 0, 3.5625,
                linked && !warning && time % 36 < 12, true);
        if (barrier) {
            renderBarrier(crossing, settings, arm, warning, left, pose, buffer, light, overlay);
        }
    }

    private void renderBarrier(CFRLevelCrossingBlockEntity crossing, CFRCrossingSettings settings,
            float arm, boolean warning, boolean left,
            PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        if (settings.rightSide()) {
            pose.translate(1, 0, 0);
            pose.scale(-1, 1, 1);
        }
        draw(CFRSignalModels.CROSSING_PIVOT, crossing, pose, buffer, light, overlay);
        pose.translate(CFRCrossingBarrier.PIVOT_X, ARM_PIVOT_Y, CFRCrossingBarrier.PIVOT_Z);
        pose.mulPose(Axis.ZP.rotationDegrees(OPEN_ANGLE * (1 - arm)));
        draw(CFRSignalModels.CROSSING_ARM_ROOT, crossing, pose, buffer, light, overlay);
        int segments = (int) Math.ceil(settings.length() / SEGMENT_LENGTH);
        var armModel = blocks.getBlockModelShaper().getModelManager().getModel(CFRSignalModels.CROSSING_ARM);
        var armVertices = buffer.getBuffer(MODEL_LAYER);
        var state = crossing.getBlockState();
        pose.pushPose();
        pose.scale((float) (settings.length() / (segments * SEGMENT_LENGTH)), 1, 1);
        for (int segment = 0; segment < segments; segment++) {
            draw(armModel, state, pose, armVertices, light, overlay);
            pose.translate(SEGMENT_LENGTH, 0, 0);
        }
        pose.popPose();

        drawArmLamp(crossing, settings.length() / 3.0, warning && left, false, pose, buffer, light, overlay);
        drawArmLamp(crossing, settings.length() * 2.0 / 3.0, warning && !left, false, pose, buffer, light, overlay);
        drawArmLamp(crossing, settings.length() - 0.1, warning, true, pose, buffer, light, overlay);
    }

    private void drawArmLamp(CFRLevelCrossingBlockEntity crossing, double x, boolean lit, boolean tip,
            PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        pose.pushPose();
        pose.translate(x, 0, 0);
        draw(CFRSignalModels.CROSSING_ARM_LAMP, crossing, pose, buffer, light, overlay);
        pose.translate(0, 0, -0.103);
        pose.scale(0.5F, 0.5F, 0.5F);
        draw(lit ? CFRSignalModels.CROSSING_RED : CFRSignalModels.CROSSING_DARK,
                crossing, pose, buffer, lit ? LightTexture.FULL_BRIGHT : light, overlay);
        if (tip) {
            pose.translate(0, 0, 0.412);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            draw(lit ? CFRSignalModels.CROSSING_AMBER : CFRSignalModels.CROSSING_DARK,
                    crossing, pose, buffer, lit ? LightTexture.FULL_BRIGHT : light, overlay);
        }
        pose.popPose();
    }

    private void lamp(CFRLevelCrossingBlockEntity crossing, PoseStack pose, MultiBufferSource buffer,
            int light, int overlay, double x, double y, boolean lit, boolean white) {
        pose.pushPose();
        pose.translate(0.5 + x, y, 0.09375);
        if (white) {
            pose.scale(0.89F, 0.89F, 1);
        }
        var model = white
                ? (lit ? CFRSignalModels.CROSSING_WHITE : CFRSignalModels.CROSSING_WHITE_DARK)
                : (lit ? CFRSignalModels.CROSSING_RED : CFRSignalModels.CROSSING_DARK);
        draw(model, crossing, pose, buffer, lit ? LightTexture.FULL_BRIGHT : light, overlay);
        pose.popPose();
    }

    private void draw(ModelResourceLocation id, CFRLevelCrossingBlockEntity crossing, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        var model = blocks.getBlockModelShaper().getModelManager().getModel(id);
        draw(model, crossing.getBlockState(), pose, buffer.getBuffer(MODEL_LAYER), light, overlay);
    }

    private void draw(BakedModel model, BlockState state, PoseStack pose, VertexConsumer vertices, int light, int overlay) {
        blocks.getModelRenderer().renderModel(pose.last(), vertices, state,
                model, 1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.cutout());
    }

    @Override
    public AABB getRenderBoundingBox(CFRLevelCrossingBlockEntity crossing) {
        double reach = crossing.settings().length() + 1;
        return new AABB(crossing.getBlockPos()).inflate(reach, 0, reach).expandTowards(0, reach, 0);
    }

    @Override
    public boolean shouldRenderOffScreen(CFRLevelCrossingBlockEntity crossing) {
        return true;
    }
}
