package ro.cfrsignals.client.screen;

import java.util.List;
import java.util.stream.IntStream;

import com.mojang.math.Axis;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import ro.cfrsignals.blockentity.CFRLevelCrossingBlockEntity;
import ro.cfrsignals.client.renderer.CFRLevelCrossingRenderer;
import ro.cfrsignals.config.CFRCrossingSettings;
import ro.cfrsignals.config.SignalFacing;
import ro.cfrsignals.network.CrossingConfigurationPayload;
import ro.cfrsignals.railway.CFRCrossingGroups;

public final class CFRCrossingConfigurationScreen extends AbstractSimiScreen {
    private static final String KEY = "screen.cfrsignals.crossing.";
    private static final String SIGNAL_KEY = "screen.cfrsignals.signal_configuration.";
    private static final int WIDTH = 300;
    private static final int HEIGHT = 202;
    private static final int FOOTER = 178;
    private static final int PREVIEW_BOTTOM = FOOTER - 3;
    private static final int PREVIEW_X = 126;
    private static final List<Integer> LENGTHS = IntStream.rangeClosed(
            CFRCrossingSettings.MIN_LENGTH, CFRCrossingSettings.MAX_LENGTH).boxed().toList();

    private final CrossingConfigurationPayload.Open initial;
    private CycleButton<Boolean> barrierButton;
    private CycleButton<Integer> lengthButton;
    private CycleButton<Boolean> sideButton;
    private CycleButton<SignalFacing> facingButton;
    private AbstractSliderButton rangeSlider;
    private boolean barrier;
    private int length;
    private boolean right;
    private SignalFacing facing;
    private int range;
    private boolean lowered = true;

    public CFRCrossingConfigurationScreen(CrossingConfigurationPayload.Open initial) {
        super(Component.translatable(KEY + "title"));
        this.initial = initial;
        barrier = initial.barrier();
        length = initial.settings().length();
        right = initial.settings().rightSide();
        facing = initial.settings().facing();
        range = initial.range();
    }

    @Override
    protected void init() {
        setWindowSize(WIDTH, HEIGHT);
        super.init();
        int x = guiLeft + 10;
        int y = guiTop;
        barrierButton = addRenderableWidget(CycleButton.<Boolean>builder(
                        value -> Component.translatable(KEY + (value ? "with_barrier" : "lights_only")))
                .withValues(true, false).withInitialValue(barrier).displayOnlyValue()
                .create(x, y + 31, 106, 17, Component.translatable(KEY + "mode"), (button, value) -> {
                    barrier = value;
                    updateWidgets();
                }));
        lengthButton = addRenderableWidget(CycleButton.<Integer>builder(
                        value -> Component.translatable(KEY + "blocks", value))
                .withValues(LENGTHS).withInitialValue(length).displayOnlyValue()
                .create(x, y + 62, 106, 17, Component.translatable(KEY + "length"), (button, value) -> length = value));
        sideButton = addRenderableWidget(CycleButton.<Boolean>builder(
                        value -> Component.translatable(KEY + (value ? "right" : "left")))
                .withValues(false, true).withInitialValue(right).displayOnlyValue()
                .create(x, y + 93, 106, 17, Component.translatable(KEY + "side"), (button, value) -> right = value));
        sideButton.setTooltip(Tooltip.create(Component.translatable(KEY + "side.tooltip")));
        facingButton = addRenderableWidget(CycleButton.<SignalFacing>builder(
                        value -> Component.translatable(SIGNAL_KEY + "facing." + value.getSerializedName()))
                .withValues(SignalFacing.values()).withInitialValue(facing).displayOnlyValue()
                .create(x, y + 124, 106, 17, Component.translatable(KEY + "angle"), (button, value) -> facing = value));
        facingButton.setTooltip(Tooltip.create(Component.translatable(KEY + "angle.tooltip")));
        int rangeSpan = CFRCrossingGroups.MAX_RANGE - CFRCrossingGroups.MIN_RANGE;
        rangeSlider = addRenderableWidget(new AbstractSliderButton(x, y + 155, 106, 17,
                Component.translatable(KEY + "blocks", range), (range - CFRCrossingGroups.MIN_RANGE) / (double) rangeSpan) {
            @Override
            protected void updateMessage() {
                setMessage(Component.translatable(KEY + "blocks", range));
            }

            @Override
            protected void applyValue() {
                range = CFRCrossingGroups.MIN_RANGE + (int) Math.round(value * rangeSpan);
            }
        });
        rangeSlider.setTooltip(Tooltip.create(Component.translatable(KEY + "range.tooltip")));
        IconButton back = new IconButton(guiLeft + WIDTH - 51, guiTop + FOOTER + 3, AllIcons.I_CONFIG_BACK);
        back.setToolTip(Component.translatable(SIGNAL_KEY + "cancel.tooltip"));
        back.withCallback(this::onClose);
        addRenderableWidget(back);
        IconButton apply = new IconButton(guiLeft + WIDTH - 28, guiTop + FOOTER + 3, AllIcons.I_CONFIRM);
        apply.green = true;
        apply.setToolTip(Component.translatable(SIGNAL_KEY + "apply.tooltip"));
        apply.withCallback(this::applyChanges);
        addRenderableWidget(apply);
        var link = Button.builder(Component.translatable(KEY + "link"), button -> changeLink(false))
                .bounds(x, guiTop + FOOTER + 4, 88, 16).build();
        link.setTooltip(Tooltip.create(Component.translatable(KEY + "link.tooltip")));
        addRenderableWidget(link);
        if (initial.postCount() > 1) {
            var unlink = Button.builder(Component.translatable(KEY + "unlink"), button -> changeLink(true))
                    .bounds(x + 94, guiTop + FOOTER + 4, 88, 16).build();
            unlink.setTooltip(Tooltip.create(Component.translatable(KEY + "unlink.tooltip")));
            addRenderableWidget(unlink);
        }
        addRenderableWidget(CycleButton.<Boolean>builder(
                        value -> Component.translatable(KEY + (value ? "lowered" : "raised")))
                .withValues(true, false).withInitialValue(lowered).displayOnlyValue()
                .create(guiLeft + PREVIEW_X + 5, y + PREVIEW_BOTTOM - 20, 80, 16, Component.translatable(KEY + "preview"),
                        (button, value) -> lowered = value));
        updateWidgets();
    }

    private void updateWidgets() {
        lengthButton.active = barrier;
        sideButton.active = barrier;
    }

    private void applyChanges() {
        sendChanges();
        onClose();
    }

    private void sendChanges() {
        int updatedRange = range == initial.range() ? CrossingConfigurationPayload.Apply.UNCHANGED_RANGE : range;
        PacketDistributor.sendToServer(new CrossingConfigurationPayload.Apply(initial.pos(), barrier,
                new CFRCrossingSettings(length, right, facing), updatedRange));
    }

    private void changeLink(boolean unlink) {
        sendChanges();
        PacketDistributor.sendToServer(new CrossingConfigurationPayload.Link(initial.pos(), unlink));
        onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            applyChanges();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        CFRSignalConfigurationScreen.drawScheduleFrame(graphics, guiLeft, guiTop, WIDTH, HEIGHT, FOOTER);
        graphics.drawString(font, title, guiLeft + 10, guiTop + 4, 0xFF3D3834, false);
        String coordinates = initial.pos().toShortString();
        graphics.drawString(font, coordinates, guiLeft + WIDTH - 10 - font.width(coordinates), guiTop + 4,
                0xFF554F48, false);
        drawLabel(graphics, barrierButton, "mode");
        drawLabel(graphics, lengthButton, "length");
        drawLabel(graphics, sideButton, "side");
        drawLabel(graphics, facingButton, "angle");
        drawLabel(graphics, rangeSlider, "range");
        int x = guiLeft + PREVIEW_X;
        int y = guiTop + 21;
        int rightEdge = guiLeft + WIDTH - 9;
        graphics.fill(x, y, rightEdge, guiTop + PREVIEW_BOTTOM, 0xFF4A626C);
        graphics.fill(x + 1, y + 1, rightEdge - 1, guiTop + PREVIEW_BOTTOM - 1, 0xFF233B46);
        for (int line = x + 12; line < rightEdge - 1; line += 12) {
            graphics.fill(line, y + 1, line + 1, guiTop + PREVIEW_BOTTOM - 2, 0xFF2D4854);
        }
        for (int line = y + 12; line < guiTop + PREVIEW_BOTTOM - 2; line += 12) {
            graphics.fill(x + 1, line, rightEdge - 1, line + 1, 0xFF2D4854);
        }
        renderPreview(graphics, x + 2, y + 2, rightEdge - 2, guiTop + PREVIEW_BOTTOM - 22);
        if (initial.postCount() > 1) {
            var count = Component.translatable(KEY + "post_count", initial.postCount());
            graphics.drawString(font, count, rightEdge - 6 - font.width(count), guiTop + PREVIEW_BOTTOM - 16,
                    0xFFC9DEE5, false);
        }
    }

    private void drawLabel(GuiGraphics graphics, AbstractWidget button, String key) {
        graphics.drawString(font, Component.translatable(KEY + key), button.getX(), button.getY() - 10,
                button.active ? 0xFFF2F0EA : 0xFFB4B5B6, false);
    }

    private void renderPreview(GuiGraphics graphics, int left, int top, int rightEdge, int bottom) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null
                || !(client.level.getBlockEntity(initial.pos()) instanceof CFRLevelCrossingBlockEntity crossing)
                || !(client.getBlockEntityRenderDispatcher().getRenderer(crossing) instanceof CFRLevelCrossingRenderer renderer)) {
            return;
        }
        var settings = new CFRCrossingSettings(length, right, facing);
        float extent = barrier && !lowered ? Math.max(3.9F, length + 1.1F) : 3.9F;
        float scale = Math.min((bottom - top - 8F) / extent,
                barrier && lowered ? (rightEdge - left - 12F) / (length + 2) : 24);
        float xOffset = barrier && lowered ? (0.4375F + length / 2F) * (right ? -1 : 1) : 0;
        var center = new Vector3f(xOffset, extent / 2, 0);
        center.rotateY((float) Math.toRadians(settings.angle(crossing.automaticAngle())));

        graphics.enableScissor(left, top, rightEdge, bottom);
        graphics.pose().pushPose();
        graphics.pose().translate((left + rightEdge) / 2F, (top + bottom) / 2F, 300);
        graphics.pose().scale(-scale, -scale, -scale);
        graphics.pose().mulPose(Axis.XP.rotationDegrees(-12));
        graphics.pose().mulPose(Axis.YP.rotationDegrees(-17));
        graphics.pose().translate(-0.5F - center.x, -center.y, -0.5F - center.z);
        var buffer = client.renderBuffers().bufferSource();
        renderer.renderPreview(crossing, settings, barrier, lowered, graphics.pose(), buffer);
        buffer.endBatch();
        graphics.pose().popPose();
        graphics.disableScissor();
    }
}
