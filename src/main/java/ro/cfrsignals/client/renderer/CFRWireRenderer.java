package ro.cfrsignals.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.block.CFRCatenaryBlock;
import ro.cfrsignals.block.CFRCatenarySocket;
import ro.cfrsignals.blockentity.CFRCantileverBlockEntity;
import ro.cfrsignals.blockentity.CFRCantileverBlockEntity.Arm;

public final class CFRWireRenderer implements BlockEntityRenderer<CFRCantileverBlockEntity> {
    private static final RenderType WIRE = RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath(
            CFRSignals.MOD_ID, "textures/block/catenary/steel.png"));
    private static final double MESSENGER_HEIGHT = 1.5;

    public CFRWireRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public AABB getRenderBoundingBox(CFRCantileverBlockEntity arm) {
        var bounds = new AABB(arm.getBlockPos());
        for (var link : arm.links()) {
            bounds = bounds.minmax(new AABB(link.other()));
        }
        return bounds.inflate(6, 3, 6);
    }

    @Override
    public void render(CFRCantileverBlockEntity arm, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        var origin = arm.getBlockPos();
        if (arm.getBlockState().getValue(CFRCatenaryBlock.COUNTERWEIGHTED)) {
            drawTensioners(arm, pose.last(), buffers.getBuffer(WIRE), light);
        }
        for (var link : arm.links()) {
            // Both ends store the span. Draw it once, using the current arm positions after any adjustment.
            if (origin.compareTo(link.other()) >= 0
                    || !(arm.getLevel().getBlockEntity(link.other()) instanceof CFRCantileverBlockEntity other)
                    || !other.links().contains(link.reverse(origin))) {
                continue;
            }
            var start = arm.endpoint(link.arm());
            var end = other.endpoint(link.remote());
            var offset = Vec3.atLowerCornerOf(origin);
            drawSpan(pose.last(), buffers.getBuffer(WIRE), start.subtract(offset), end.subtract(offset),
                    link.arm() == Arm.UPPER, light);
        }
    }

    private static void drawTensioners(CFRCantileverBlockEntity mast, PoseStack.Pose pose, VertexConsumer buffer,
            int light) {
        var state = mast.getBlockState();
        var origin = mast.getBlockPos();
        double angle = (state.getValue(CFRCatenaryBlock.ROTATION) + 2) * Math.PI / 4;
        var direction = new Vec3(-Math.cos(angle), 0, -Math.sin(angle));
        Vec3 start = null;
        Vec3 end = null;
        for (var link : mast.links()) {
            if (link.arm() == Arm.UPPER
                    || !(mast.getLevel().getBlockEntity(link.other()) instanceof CFRCantileverBlockEntity other)
                    || !other.links().contains(link.reverse(origin))) {
                continue;
            }
            // A through mast can have two spans. Prefer the one running out past the tensioners.
            start = mast.endpoint(link.arm());
            end = other.endpoint(link.remote());
            if (direction.dot(end.subtract(start)) > 0) {
                break;
            }
        }
        Vec3 offset = Vec3.atLowerCornerOf(origin);
        if (end == null) {
            int sides = state.hasProperty(CFRCatenaryBlock.OPPOSITE_REACH) ? 2 : 1;
            for (int side = 0; side < sides; side++) {
                var socket = CFRCatenarySocket.forArm(origin, state, side == 1);
                if (mast.getLevel().getBlockEntity(socket.pos()) instanceof CFRCatenarySocket.Attachment
                        && ElectroEnergeticsWires.connected(mast.getLevel(), socket)) {
                    start = mast.endpoint(side == 0 ? Arm.MAIN : Arm.OPPOSITE).subtract(offset);
                    drawLinks(pose, buffer, angle, start, start.add(0, MESSENGER_HEIGHT, 0), light);
                    return;
                }
            }
            return;
        }
        double length = start.distanceTo(end);
        if (length < 0.01) {
            return;
        }
        double fraction = 1.0 / intervals(length);
        Vec3 contact = start.lerp(end, fraction).subtract(offset);
        drawLinks(pose, buffer, angle, contact, messenger(contact, length, fraction), light);
    }

    private static void drawLinks(PoseStack.Pose pose, VertexConsumer buffer, double angle, Vec3 contact,
            Vec3 messenger, int light) {
        tensionLink(pose, buffer, fitting(angle, 19.9, 11.35), contact, light);
        tensionLink(pose, buffer, fitting(angle, 31.2, 4.65), messenger, light);
    }

    // Both pulley models have a pivot at x=2.9, in model pixels.
    private static Vec3 fitting(double angle, double height, double depth) {
        double x = 2.9 - 8;
        double z = depth - 8;
        return new Vec3(0.5 + (x * Math.cos(angle) - z * Math.sin(angle)) / 16,
                height / 16,
                0.5 + (x * Math.sin(angle) + z * Math.cos(angle)) / 16);
    }

    private static void tensionLink(PoseStack.Pose pose, VertexConsumer buffer, Vec3 fitting, Vec3 target, int light) {
        double length = fitting.distanceTo(target);
        if (length < 0.01) {
            return;
        }
        // Keep the insulator close to its pulley and turn it with the cable as the arm moves.
        double scale = Math.min(1, length / 0.9);
        Vec3 axis = target.subtract(fitting).scale(scale / length);
        Vec3 ferrule = fitting.add(axis.scale(0.65));
        segment(pose, buffer, fitting, ferrule, 0.017, light);
        for (int i = 0; i < 4; i++) {
            Vec3 rib = fitting.add(axis.scale(0.44 + i * 0.042));
            segment(pose, buffer, rib, rib.add(axis.scale(0.028)), 0.041, light);
        }
        segment(pose, buffer, ferrule, target, 0.014, light);
        segment(pose, buffer, target.subtract(axis.scale(0.075)), target, 0.035, light);
    }

    private static int intervals(double length) {
        return Math.max(2, (int) Math.ceil(length / 2));
    }

    private static Vec3 messenger(Vec3 contact, double length, double fraction) {
        double sag = Math.min(0.9, length * 0.05) * 4 * fraction * (1 - fraction);
        return contact.add(0, MESSENGER_HEIGHT - sag, 0);
    }

    private static void drawSpan(PoseStack.Pose pose, VertexConsumer buffer, Vec3 start, Vec3 end,
            boolean single, int light) {
        double length = start.distanceTo(end);
        if (length < 0.01) {
            return;
        }
        segment(pose, buffer, start, end, 0.019, light);
        if (single) {
            return;
        }
        int intervals = intervals(length);
        Vec3 previous = start.add(0, MESSENGER_HEIGHT, 0);
        for (int i = 1; i <= intervals; i++) {
            double fraction = (double) i / intervals;
            var contact = start.lerp(end, fraction);
            var messenger = messenger(contact, length, fraction);
            segment(pose, buffer, previous, messenger, 0.017, light);
            if (i < intervals) {
                segment(pose, buffer, contact, messenger, 0.011, light);
            }
            previous = messenger;
        }
    }

    private static void segment(PoseStack.Pose pose, VertexConsumer buffer, Vec3 start, Vec3 end,
            double radius, int light) {
        Vec3 axis = end.subtract(start).normalize();
        Vec3 side = axis.cross(Math.abs(axis.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        strip(pose, buffer, start, end, side.scale(radius), light);
        strip(pose, buffer, start, end, axis.cross(side).scale(radius), light);
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vec3 start, Vec3 end, Vec3 side, int light) {
        vertex(pose, buffer, start.subtract(side), 0, 0, light);
        vertex(pose, buffer, end.subtract(side), 1, 0, light);
        vertex(pose, buffer, end.add(side), 1, 1, light);
        vertex(pose, buffer, start.add(side), 0, 1, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 point, float u, float v, int light) {
        buffer.addVertex(pose, (float) point.x, (float) point.y, (float) point.z)
                .setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, 0, 1, 0);
    }
}
