package ro.cfrsignals.client.screen;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.IntStream;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;
import ro.cfrsignals.blockentity.CFRLevelCrossingBlockEntity;
import ro.cfrsignals.client.renderer.CFRCrossingCoverage;
import ro.cfrsignals.client.renderer.CFRLevelCrossingRenderer;
import ro.cfrsignals.config.CFRCrossingSettings;
import ro.cfrsignals.config.SignalFacing;
import ro.cfrsignals.network.CrossingConfigurationPayload;
import ro.cfrsignals.railway.CFRCrossingBarrier;
import ro.cfrsignals.railway.CFRCrossingGroups;

public final class CFRCrossingConfigurationScreen extends CFRConfigurationScreen {
    private static final String KEY = "screen.cfrsignals.crossing.";
    private static final int RANGE_SPAN = CFRCrossingGroups.MAX_RANGE - CFRCrossingGroups.MIN_RANGE;
    private static final List<Integer> LENGTHS = IntStream.rangeClosed(
            CFRCrossingSettings.MIN_LENGTH, CFRCrossingSettings.MAX_LENGTH).boxed().toList();

    private final CrossingConfigurationPayload.Open initial;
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
        super.init();
        int left = guiLeft + LEFT;
        int top = guiTop + PREVIEW_TOP;
        addRenderableWidget(new Choice(left, top, 67, modeName(true), barrier, () -> selectMode(true)));
        addRenderableWidget(new Choice(left + 69, top, 68, modeName(false), !barrier, () -> selectMode(false)));

        addValue(0, "length", LENGTHS, length, CFRCrossingConfigurationScreen::blockCount,
                value -> length = value, barrier);
        addValue(1, "side", List.of(false, true), right,
                value -> Component.translatable(KEY + (value ? "right" : "left")), value -> right = value, barrier)
                .setTooltip(Tooltip.create(Component.translatable(KEY + "side.tooltip")));
        addValue(2, "angle", List.of(SignalFacing.values()), facing,
                value -> Component.translatable(SIGNAL_KEY + "facing." + value.getSerializedName()),
                value -> facing = value, true)
                .setTooltip(Tooltip.create(Component.translatable(KEY + "angle.tooltip")));
        var approach = addRenderableWidget(new RangeSlider());
        approach.setTooltip(Tooltip.create(Component.translatable(KEY + "range.tooltip")));
        addValue(4, barrier ? "preview" : "preview_status", List.of(false, true), lowered,
                this::previewStateName, value -> lowered = value, true);

        boolean linked = initial.postCount() > 1;
        addAction(left, guiTop + 124, linked ? 67 : LIST_WIDTH, "link", "link.tooltip", () -> changeLink(false));
        if (linked) {
            addAction(left + 69, guiTop + 124, 68, "unlink", "unlink.tooltip", () -> changeLink(true));
        }
        boolean showingCoverage = CFRCrossingCoverage.showing(initial.pos());
        addAction(left, guiTop + 141, LIST_WIDTH, showingCoverage ? "hide_coverage" : "show_coverage",
                showingCoverage ? "coverage.hide" : "coverage.show", this::toggleCoverage);

        addFooterButtons();
    }

    private <T> CreateValueButton<T> addValue(int row, String label, List<T> values, T current,
            Function<T, Component> formatter, Consumer<T> responder, boolean enabled) {
        var control = new CreateValueButton<>(guiLeft + LEFT, rowY(row), LIST_WIDTH, ROW_HEIGHT,
                values, current, formatter, responder, Component.translatable(KEY + label));
        control.active = enabled;
        return addRenderableWidget(control);
    }

    private void addAction(int x, int y, int width, String label, String tooltip, Runnable action) {
        var button = new Choice(x, y, width, Component.translatable(KEY + label), false, action);
        button.setTooltip(Tooltip.create(Component.translatable(KEY + tooltip)));
        addRenderableWidget(button);
    }

    private void selectMode(boolean withBarrier) {
        if (barrier != withBarrier) {
            barrier = withBarrier;
            rebuildWidgets();
        }
    }

    private static Component modeName(boolean withBarrier) {
        return Component.translatable(KEY + (withBarrier ? "with_barrier" : "lights_only"));
    }

    private static Component blockCount(int value) {
        return Component.translatable(KEY + "blocks", value);
    }

    private Component previewStateName(boolean warning) {
        if (barrier) {
            return Component.translatable(KEY + (warning ? "lowered" : "raised"));
        }
        return Component.translatable(KEY + (warning ? "preview_warning" : "preview_clear"));
    }

    @Override
    protected void applyChanges() {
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

    private void toggleCoverage() {
        sendChanges();
        CFRCrossingCoverage.toggle(initial.pos());
        onClose();
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawConfigurationFrame(graphics, initial.pos());
        var group = initial.postCount() > 1 ? Component.translatable(KEY + "post_count", initial.postCount())
                : Component.translatable(KEY + "single_post");
        graphics.drawString(font, group, guiLeft + LEFT + 4, guiTop + 113, 0xFFD8E5E8, false);
        drawPreviewFrame(graphics, modeName(barrier));
        renderPreview(graphics);
    }

    private void renderPreview(GuiGraphics graphics) {
        if (minecraft.level == null
                || !(minecraft.level.getBlockEntity(initial.pos()) instanceof CFRLevelCrossingBlockEntity crossing)
                || !(minecraft.getBlockEntityRenderDispatcher().getRenderer(crossing) instanceof CFRLevelCrossingRenderer renderer)) {
            return;
        }
        var settings = new CFRCrossingSettings(length, right, facing);
        float extent = barrier && !lowered ? Math.max(3.9F, length + 1.25F) : 3.9F;
        float scale = Math.min((VIEWPORT_BOTTOM - VIEWPORT_TOP - 12F) / extent,
                barrier && lowered ? (PREVIEW_WIDTH - 18F) / (length + 2) : 26);
        float xOffset = barrier && lowered ? (float) ((CFRCrossingBarrier.PIVOT_X - 0.5 + length) / 2) : 0;
        var center = new Vector3f(right ? -xOffset : xOffset, extent / 2, 0);
        center.rotateY((float) Math.toRadians(settings.angle(crossing.automaticAngle())));

        beginPreview(graphics, scale);
        graphics.pose().translate(-0.5F - center.x, -center.y, -0.5F - center.z);
        var buffer = minecraft.renderBuffers().bufferSource();
        renderer.renderPreview(crossing, settings, barrier, lowered, graphics.pose(), buffer);
        buffer.endBatch();
        endPreview(graphics);
    }

    private final class RangeSlider extends AbstractSliderButton {
        RangeSlider() {
            super(guiLeft + LEFT + VALUE_COLUMN, rowY(3), LIST_WIDTH - VALUE_COLUMN - 1, ROW_HEIGHT,
                    blockCount(range), (range - CFRCrossingGroups.MIN_RANGE) / (double) RANGE_SPAN);
        }

        @Override
        protected void updateMessage() {
            setMessage(blockCount(range));
        }

        @Override
        protected void applyValue() {
            range = CFRCrossingGroups.MIN_RANGE + (int) Math.round(value * RANGE_SPAN);
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            drawSettingRow(graphics, x - VALUE_COLUMN, y, Component.translatable(KEY + "range"), true, isFocused());
            panel(graphics, x, y + 1, width, height - 2, isHoveredOrFocused() ? 0xFF9EADBA : 0xFF65696B,
                    0xFF303437, 0xFF292D30);
            drawFittedText(graphics, getMessage(), x + 5, y + 2, width - 10, BRASS, true);
            int start = x + 4;
            int end = x + width - 4;
            int handle = start + (int) Math.round((end - start) * value);
            graphics.fill(start, y + 11, end, y + 12, 0xFF5C6265);
            graphics.fill(start, y + 11, handle, y + 12, BRASS);
            graphics.fill(handle - 1, y + 10, handle + 1, y + 13, BRASS);
        }
    }
}
