package ro.cfrsignals.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.block.CFRTracksideSignBlock;
import ro.cfrsignals.block.CFRTracksideSignBlock.Kind;
import ro.cfrsignals.block.CFRTracksideSignBlock.Mount;
import ro.cfrsignals.block.CFRTracksideSignBlock.Plate;
import ro.cfrsignals.blockentity.CFRTracksideSignBlockEntity;
import ro.cfrsignals.config.TracksideInscription;

public final class CFRTracksideSignRenderer implements BlockEntityRenderer<CFRTracksideSignBlockEntity> {
    private static final int LIGHT = 0xFFEFEDE2;
    private static final int INK = 0xFF17191B;
    private static final int GOLD = 0xFFFFDB7A;
    private static final ResourceLocation HALT_FASCIA = ResourceLocation.fromNamespaceAndPath(
            CFRSignals.MOD_ID, "textures/block/trackside/halt_fascia.png");
    private static final ResourceLocation STATION_ENAMEL = ResourceLocation.fromNamespaceAndPath(
            CFRSignals.MOD_ID, "textures/block/trackside/station_navy.png");
    private static final ResourceLocation STATION_FASCIA = ResourceLocation.fromNamespaceAndPath(
            CFRSignals.MOD_ID, "textures/block/trackside/station_blue.png");
    private static final RenderType MODEL_LAYER = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
    private final BlockRenderDispatcher blocks;
    private final Font font;

    public CFRTracksideSignRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
        font = context.getFont();
    }

    @Override
    public void render(CFRTracksideSignBlockEntity sign, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        Kind kind = sign.kind();
        var state = sign.getBlockState();
        Mount mount = state.getValue(CFRTracksideSignBlock.MOUNT);
        Plate plate = kind.plate(mount);
        if (kind.hasExtendedModel(mount)) {
            pose.pushPose();
            pose.scale(1, plate.modelScaleY(), 1);
            blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(MODEL_LAYER), state,
                    blocks.getBlockModel(state), 1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.cutout());
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-mount.facing(state.getValue(CFRTracksideSignBlock.ROTATION)) * 45));
        pose.translate(-0.5, 0, -0.5);
        face(pose, buffers, kind, mount, plate, sign.inscription(), (float) mount.front / 16F - 0.0015F, light);
        if ((kind.board() || kind == Kind.PLATFORM) && mount == Mount.POST) {
            pose.translate(1, 0, (2 * mount.front + plate.depth()) / 16);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            face(pose, buffers, kind, mount, plate, sign.inscription(), (float) mount.front / 16F - 0.0015F, light);
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CFRTracksideSignBlockEntity sign) {
        Kind kind = sign.kind();
        Mount mount = sign.getBlockState().getValue(CFRTracksideSignBlock.MOUNT);
        if (!kind.hasExtendedModel(mount)) {
            return new AABB(sign.getBlockPos());
        }
        Plate plate = kind.plate(mount);
        double extra = Math.max(0.5, (plate.width() - 16) / 32);
        return new AABB(sign.getBlockPos()).inflate(extra, 0, extra)
                .expandTowards(0, Math.max(0, plate.placedTop() / 16 - 1), 0);
    }

    @Override
    public boolean shouldRenderOffScreen(CFRTracksideSignBlockEntity sign) {
        return sign.kind().station() && sign.getBlockState().getValue(CFRTracksideSignBlock.MOUNT) == Mount.WALL;
    }

    private void face(PoseStack pose, MultiBufferSource buffers, Kind kind, Mount mount, Plate plate,
            TracksideInscription text, float z, int light) {
        float width = (float) plate.width() / 16F;
        float height = (float) plate.height() / 16F;
        float top = (float) plate.placedTop() / 16F;
        if (kind == Kind.GRADIENT) {
            var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(arrow(text)));
            var transform = pose.last();
            vertex(vertices, transform, 0.5F + width / 2, top, z, 0, 0, light);
            vertex(vertices, transform, 0.5F - width / 2, top, z, 1, 0, light);
            vertex(vertices, transform, 0.5F - width / 2, top - height, z, 1, 1, light);
            vertex(vertices, transform, 0.5F + width / 2, top - height, z, 0, 1, light);
        }
        for (Line line : lines(kind, mount, text)) {
            Component label = line.label(kind, mount);
            int labelWidth = font.width(label);
            float aspect = line.aspect(kind, mount);
            float scale = Math.min(width * line.width / (Math.max(1, labelWidth) * aspect),
                    height * line.height / font.lineHeight);
            pose.pushPose();
            pose.translate(0.5 + width * (0.5 - line.x), top - height * line.y, z - 0.0015);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.scale(scale * aspect, -scale, scale);
            font.drawInBatch(label, -labelWidth / 2F, -font.lineHeight / 2F,
                    line.color, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
            pose.popPose();
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v,
            int light) {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, 0, 0, -1);
    }

    public static ResourceLocation arrow(TracksideInscription text) {
        String shape = text.first().equals("0") ? "level" : text.first().startsWith("-") ? "down" : "up";
        return ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "textures/trackside/grade_" + shape + ".png");
    }

    public static int faceColor(Kind kind) {
        return switch (kind) {
            case STATION -> 0xFF343A43;
            case STATION_BLUE -> 0xFF182143;
            case HALT, PLATFORM -> 0xFF235282;
            case GRADIENT -> 0xFF242628;
            default -> 0xFFE4DFCD;
        };
    }

    public static ResourceLocation wallBoardTexture(Kind kind) {
        return switch (kind) {
            case HALT -> HALT_FASCIA;
            case STATION -> STATION_ENAMEL;
            case STATION_BLUE -> STATION_FASCIA;
            default -> null;
        };
    }

    public static List<Line> lines(Kind kind, Mount mount, TracksideInscription text) {
        return switch (kind) {
            case KILOMETRE -> List.of(new Line(text.first(), 0.34F, 0.86F, 0.32F, INK));
            case HECTOMETRE -> numbers(text, INK);
            case SPEED -> text.first().equals("VS") ? List.of(new Line("VS", 0.5F, 0.77F, 0.54F, INK)) : numbers(text, INK);
            case GRADIENT -> text.first().equals("0")
                    ? List.of(new Line(text.second(), 0.5F, 0.55F, 0.38F, INK))
                    : List.of(new Line(text.first().replace("-", ""), 0.37F, 0.46F, 0.25F, 0xFF982B28),
                            new Line(text.second(), 0.63F, 0.44F, 0.23F, INK));
            case HALT -> haltLines(mount, text);
            case PLATFORM -> text.second().equals("0")
                    ? List.of(new Line("PERON " + text.first(), 0.5F, 0.87F, 0.62F, LIGHT))
                    : List.of(new Line("PERON " + text.first(), 0.29F, 0.87F, 0.40F, LIGHT),
                            new Line("LINIA " + text.second(), 0.73F, 0.80F, 0.31F, GOLD));
            case STATION -> mount == Mount.WALL
                    ? List.of(new Line(text.first(), 0.5F, 0.92F, 0.82F, LIGHT))
                    : List.of(new Line(text.first(), 0.52F, 0.9F, 0.74F, LIGHT));
            case STATION_BLUE -> mount == Mount.WALL
                    ? List.of(new Line(text.first(), 0.68F, 0.38F, 0.57F, 0.58F, LIGHT))
                    : List.of(new Line(text.first(), 0.5F, 0.92F, 0.74F, LIGHT));
        };
    }

    private static List<Line> haltLines(Mount mount, TracksideInscription text) {
        String name = text.first();
        String heading = text.haltHeading();
        if (mount == Mount.WALL) {
            String suffix = heading.equals(TracksideInscription.HALTA) ? "HALTĂ" : heading;
            String upper = name.toUpperCase(java.util.Locale.ROOT);
            String title = upper.endsWith(" " + suffix) || upper.endsWith(" " + heading) ? name : name + " " + suffix;
            return List.of(new Line(title, 0.65F, 0.36F, 0.62F, 0.50F, LIGHT));
        }
        if (mount == Mount.POST) {
            return List.of(new Line(heading, 0.28F, 0.72F, 0.36F, GOLD),
                    new Line(name, 0.70F, 0.88F, 0.40F, GOLD));
        }
        return List.of(new Line(heading, 0.30F, 0.8F, 0.25F, GOLD),
                new Line(name, 0.65F, 0.91F, 0.32F, GOLD));
    }

    private static List<Line> numbers(TracksideInscription text, int color) {
        return List.of(new Line(text.first(), 0.28F, 0.81F, 0.34F, color),
                new Line(text.second(), 0.72F, 0.77F, 0.3F, color));
    }

    public record Line(String text, float x, float y, float width, float height, int color) {
        private Line(String text, float y, float width, float height, int color) {
            this(text, 0.5F, y, width, height, color);
        }

        public float aspect(Kind kind, Mount mount) {
            return kind == Kind.HALT && mount == Mount.POST ? 0.8F : 1F;
        }

        public Component label(Kind kind, Mount mount) {
            var label = Component.literal(text);
            return kind == Kind.STATION_BLUE || (kind == Kind.STATION && mount != Mount.WALL)
                    ? label.withStyle(ChatFormatting.BOLD) : label;
        }
    }
}
