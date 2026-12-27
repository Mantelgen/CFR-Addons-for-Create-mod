package ro.cfrsignals.client.screen;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import com.simibubi.create.AllKeys;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

abstract class CFRConfigurationScreen extends AbstractSimiScreen {
    private static final int WINDOW_WIDTH = 304;
    private static final int WINDOW_HEIGHT = 184;
    protected static final int LEFT = 9;
    protected static final int LIST_WIDTH = 137;
    private static final int PREVIEW_X = 153;
    protected static final int PREVIEW_WIDTH = 142;
    protected static final int PREVIEW_TOP = 20;
    private static final int PREVIEW_HEIGHT = 136;
    protected static final int VIEWPORT_TOP = PREVIEW_TOP + 19;
    protected static final int VIEWPORT_BOTTOM = PREVIEW_TOP + PREVIEW_HEIGHT - 3;
    private static final int VIEWPORT_CENTER = (VIEWPORT_TOP + VIEWPORT_BOTTOM) / 2;
    private static final float DEFAULT_ROTATION = -14;
    private static final float DEFAULT_PITCH = -12;
    private static final int FOOTER_TOP = WINDOW_HEIGHT - 24;
    private static final int HEADER_HEIGHT = 16;
    protected static final int ROW_HEIGHT = 14;
    protected static final int VALUE_COLUMN = 58;
    private static final int CANCEL_X = 253;
    private static final int INK = 0xFF3D3834;
    protected static final int BRASS = 0xFFEFC984;
    protected static final String SIGNAL_KEY = "screen.cfrsignals.signal_configuration.";

    private final Quaternionf orientation = new Quaternionf();
    private float zoom = 1;
    private float screenX;
    private float screenY;
    private int dragButton = -1;

    CFRConfigurationScreen(Component title) {
        super(title);
        resetView();
    }

    @Override
    protected void init() {
        setWindowSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        super.init();
    }

    protected final void addFooterButtons() {
        IconButton reset = new IconButton(guiLeft + LEFT, guiTop + FOOTER_TOP + 3, AllIcons.I_CONFIG_RESET);
        reset.setToolTip(Component.translatable(SIGNAL_KEY + "reset_view"));
        reset.withCallback(this::resetView);
        addRenderableWidget(reset);

        IconButton cancelButton = new IconButton(guiLeft + CANCEL_X, guiTop + FOOTER_TOP + 3, AllIcons.I_CONFIG_BACK);
        cancelButton.setToolTip(Component.translatable(SIGNAL_KEY + "cancel.tooltip"));
        cancelButton.withCallback(this::onClose);
        addRenderableWidget(cancelButton);
        IconButton applyButton = new IconButton(guiLeft + 276, guiTop + FOOTER_TOP + 3, AllIcons.I_CONFIRM);
        applyButton.green = true;
        applyButton.setToolTip(Component.translatable(SIGNAL_KEY + "apply.tooltip"));
        applyButton.withCallback(this::applyChanges);
        addRenderableWidget(applyButton);
    }

    private void resetView() {
        orientation.rotationX((float) Math.toRadians(DEFAULT_PITCH))
                .rotateY((float) Math.toRadians(DEFAULT_ROTATION));
        zoom = 1;
        screenX = screenY = 0;
    }

    protected final int rowY(int row) {
        return guiTop + 36 + row * (ROW_HEIGHT + 1);
    }

    protected abstract void applyChanges();

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            applyChanges();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    protected final void drawConfigurationFrame(GuiGraphics graphics, BlockPos position) {
        int x = guiLeft;
        int y = guiTop;
        drawScheduleFrame(graphics, x, y, WINDOW_WIDTH, WINDOW_HEIGHT, FOOTER_TOP);
        String coordinates = position.toShortString();
        int coordinateX = x + WINDOW_WIDTH - 10 - font.width(coordinates);
        drawFittedText(graphics, title, x + 10, y + 4, coordinateX - x - 16, INK, false);
        graphics.drawString(font, coordinates, coordinateX, y + 4, 0xFF554F48, false);
        drawPreviewHelp(graphics, x, y);
    }

    private void drawPreviewHelp(GuiGraphics graphics, int x, int y) {
        Component help = Component.translatable(SIGNAL_KEY + "preview_help");
        int width = font.width(help);
        int start = x + LEFT + 18 + 7;
        int end = x + CANCEL_X - 7;
        float scale = Math.min(1F, (end - start) / (float) Math.max(1, width));
        graphics.pose().pushPose();
        graphics.pose().translate(Math.round((start + end - width * scale) / 2), y + FOOTER_TOP + 8, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, help, 0, 0, INK, false);
        graphics.pose().popPose();
    }

    protected static void drawScheduleFrame(GuiGraphics graphics, int x, int y, int width, int height, int footerTop) {
        // The schedule footer includes a baked slot and confirm button. Use the clean
        // title strip at both ends, stretching only the solid center of each slice.
        drawFrameBar(graphics, x, y, width, HEADER_HEIGHT);
        drawFrameBar(graphics, x, y + footerTop, width, height - footerTop);
        var atlas = AllGuiTextures.SCHEDULE.location;
        int bodyHeight = footerTop - HEADER_HEIGHT;
        int bodyY = y + HEADER_HEIGHT;
        graphics.blit(atlas, x, bodyY, 14, 15, 3, bodyHeight);
        graphics.blit(atlas, x + 3, bodyY, 17, 15, 218, bodyHeight);
        graphics.blit(atlas, x + 221, bodyY, 17, 15, width - 224, bodyHeight);
        graphics.blit(atlas, x + width - 3, bodyY, 235, 15, 3, bodyHeight);
    }

    private static void drawFrameBar(GuiGraphics graphics, int x, int y, int width, int height) {
        var atlas = AllGuiTextures.SCHEDULE.location;
        for (int i = 0; i < 3; i++) {
            int u = i == 0 ? 13 : i == 1 ? 17 : 234;
            int dest = i == 0 ? 0 : i == 1 ? 4 : width - 4;
            int sliceWidth = i == 1 ? width - 8 : 4;
            int sourceWidth = i == 1 ? 1 : 4;
            graphics.blit(atlas, x + dest, y, sliceWidth, 2, u, 0, sourceWidth, 2, 256, 256);
            graphics.blit(atlas, x + dest, y + 2, sliceWidth, height - 4, u, 3, sourceWidth, 1, 256, 256);
            graphics.blit(atlas, x + dest, y + height - 2, sliceWidth, 2, u, 13, sourceWidth, 2, 256, 256);
        }
    }

    protected static void panel(GuiGraphics graphics, int x, int y, int width, int height,
            int border, int top, int bottom) {
        // Stepped corners keep the silhouette clean at integer GUI scales.
        int right = x + width;
        int end = y + height;
        graphics.fill(x + 2, y, right - 2, end, border);
        graphics.fill(x, y + 2, right, end - 2, border);
        graphics.fill(x + 1, y + 1, right - 1, end - 1, border);
        graphics.fillGradient(x + 1, y + 2, right - 1, end - 2, top, bottom);
        graphics.fill(x + 2, y + 1, right - 2, y + 2, top);
        graphics.fill(x + 2, end - 2, right - 2, end - 1, bottom);
    }

    protected static void drawSettingRow(GuiGraphics graphics, int x, int y, Component label,
            boolean active, boolean focused) {
        panel(graphics, x, y, LIST_WIDTH, ROW_HEIGHT, focused ? BRASS : 0xFF656768,
                0xFF535557, 0xFF464849);
        drawFittedText(graphics, label, x + 5, y + 3, VALUE_COLUMN - 9,
                active ? 0xFFF2F0EA : 0xFFB4B5B6, false);
    }

    private boolean overPreview(double mouseX, double mouseY) {
        return mouseX >= guiLeft + PREVIEW_X + 3 && mouseX < guiLeft + PREVIEW_X + PREVIEW_WIDTH - 3
                && mouseY >= guiTop + VIEWPORT_TOP && mouseY < guiTop + VIEWPORT_BOTTOM;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if ((button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)
                && overPreview(mouseX, mouseY)) {
            setFocused(null);
            dragButton = button;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dragButton < 0 || button != dragButton) {
            return super.mouseDragged(mouseX, mouseY, button, dx, dy);
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            screenX = Math.clamp(screenX + (float) dx, -55, 55);
            screenY = Math.clamp(screenY + (float) dy, -40, 40);
            return true;
        }
        // Rotate in view space so a point facing the viewer follows the pointer,
        // even after the model has been turned around.
        orientation.rotateLocalY((float) Math.toRadians(dx * 2))
                .rotateLocalX((float) Math.toRadians(-dy * 2))
                .normalize();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (overPreview(mouseX, mouseY) && scrollY != 0) {
            zoom = Math.clamp(zoom * (float) Math.pow(1.12, scrollY), 0.4F, 2.5F);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragButton >= 0 && button == dragButton) {
            dragButton = -1;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    protected final void drawPreviewFrame(GuiGraphics graphics, Component name) {
        int x = guiLeft + PREVIEW_X;
        int y = guiTop + PREVIEW_TOP;
        int previewHeight = PREVIEW_HEIGHT;
        int bottom = y + previewHeight;
        int right = x + PREVIEW_WIDTH;
        panel(graphics, x, y, PREVIEW_WIDTH, previewHeight, 0xFF788B92, 0xFF3C5662, 0xFF283E49);
        for (int line = x + 10; line < right - 2; line += 12) {
            graphics.fill(line, y + 19, line + 1, bottom - 2, 0x2081A9BA);
        }
        for (int line = y + 25; line < bottom - 2; line += 12) {
            graphics.fill(x + 2, line, right - 2, line + 1, 0x2081A9BA);
        }
        graphics.fill(x + 2, y + 2, right - 2, y + 18, 0xFF233943);
        graphics.fill(x + 2, y + 18, right - 2, y + 19, 0xFF3F5A63);
        graphics.fill(right - 41, y + 5, right - 40, y + 15, 0xFF4A626C);
        drawFittedText(graphics, name, x + 7, y + 6, PREVIEW_WIDTH - 48, BRASS, false);
        String magnification = Math.round(zoom * 100) + "%";
        graphics.drawString(font, magnification, right - 6 - font.width(magnification), y + 6, 0xFFD8E5E8, false);
    }

    protected final void beginPreview(GuiGraphics graphics, float baseScale) {
        int x = guiLeft + PREVIEW_X;
        graphics.enableScissor(x + 3, guiTop + VIEWPORT_TOP, x + PREVIEW_WIDTH - 3, guiTop + VIEWPORT_BOTTOM);
        graphics.pose().pushPose();
        graphics.pose().translate(x + PREVIEW_WIDTH / 2F + screenX, guiTop + VIEWPORT_CENTER + screenY, 300);
        float scale = baseScale * zoom;
        graphics.pose().scale(-scale, -scale, -scale);
        graphics.pose().mulPose(orientation);
    }

    protected final void endPreview(GuiGraphics graphics) {
        graphics.pose().popPose();
        graphics.disableScissor();
    }

    protected static void drawFittedText(GuiGraphics graphics, Component text, int x, int y, int width, int color,
            boolean centered) {
        Font font = Minecraft.getInstance().font;
        int textWidth = font.width(text);
        float scale = Math.min(1F, width / (float) Math.max(1, textWidth));
        graphics.pose().pushPose();
        graphics.pose().translate(centered ? x + Math.round((width - textWidth * scale) / 2) : x, y, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    protected static class Choice extends AbstractButton {
        private final boolean selected;
        private final Runnable action;

        Choice(int x, int y, int width, Component label, boolean selected, Runnable action) {
            super(x, y, width, 14, label);
            this.selected = selected;
            this.action = action;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            boolean pressed = active && isHovered() && AllKeys.isMouseButtonDown(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            boolean hover = active && isHoveredOrFocused();
            if (selected) {
                panel(graphics, x, y, width, height, 0xFFB59A65, 0xFF67563F, 0xFF574831);
            } else if (pressed || hover) {
                panel(graphics, x, y, width, height, 0xFF9298AD, 0xFF616984, 0xFF505875);
            } else {
                panel(graphics, x, y, width, height, 0xFF686868, 0xFF565656, 0xFF4A4A4A);
            }
            if (isFocused() && !selected) {
                graphics.fill(x + 4, y + height - 1, x + width - 4, y + height, BRASS);
            }
            boolean hasIcon = drawIcon(graphics, x + 5, y + 1);
            if (hasIcon && selected) {
                graphics.fill(x + width - 6, y + 4, x + width - 4, y + 10, BRASS);
            }
            int textX = x + (hasIcon ? 22 : 4);
            int available = width - (hasIcon ? 30 : 8);
            int ink = selected ? BRASS : active ? 0xFFF1F2F1 : 0xFFB4B5B6;
            drawFittedText(graphics, getMessage(), textX, y + 3, available, ink, !hasIcon);
        }

        protected boolean drawIcon(GuiGraphics graphics, int x, int y) {
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    protected static final class CreateValueButton<T> extends AbstractButton {
        private final List<T> values;
        private final Function<T, Component> formatter;
        private final Consumer<T> responder;
        private final Component label;
        private int valueIndex;

        CreateValueButton(
                int x,
                int y,
                int width,
                int height,
                List<T> values,
                T initialValue,
                Function<T, Component> formatter,
                Consumer<T> responder,
                Component label
        ) {
            super(x, y, width, height, Component.empty());
            if (values.isEmpty()) {
                throw new IllegalArgumentException("Create value control requires at least one value");
            }
            this.values = List.copyOf(values);
            this.formatter = formatter;
            this.responder = responder;
            this.label = label;
            valueIndex = Math.max(0, this.values.indexOf(initialValue));
            setMessage(formatter.apply(this.values.get(valueIndex)));
        }

        @Override
        public void onPress() {
            cycleValue(1);
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            cycleValue(mouseX < getX() + VALUE_COLUMN + 14 ? -1 : 1);
        }

        @Override
        public boolean mouseScrolled(
                double mouseX,
                double mouseY,
                double scrollX,
                double scrollY
        ) {
            if (!active || !isMouseOver(mouseX, mouseY) || scrollY == 0.0D) {
                return false;
            }
            cycleValue(scrollY > 0.0D ? -1 : 1);
            return true;
        }

        private void cycleValue(int direction) {
            valueIndex = Math.floorMod(valueIndex + direction, values.size());
            T value = values.get(valueIndex);
            setMessage(formatter.apply(value));
            responder.accept(value);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            boolean hovered = active && isHovered();
            drawSettingRow(graphics, x, y, label, active, isFocused());
            int left = x + VALUE_COLUMN;
            int right = x + width - 1;
            int face = hovered ? 0xFF3D4950 : 0xFF303437;
            panel(graphics, left, y + 1, right - left, height - 2,
                    hovered ? 0xFF9EADBA : 0xFF65696B, face, 0xFF292D30);

            if (active) {
                drawArrow(graphics, left + 6, y + 6, -1, hovered && mouseX < left + 14);
                drawArrow(graphics, right - 6, y + 6, 1, hovered && mouseX >= left + 14);
            }
            Font font = Minecraft.getInstance().font;
            int valueWidth = font.width(getMessage());
            int available = right - left - (active ? 22 : 6);
            float scale = Math.min(1F, available / (float) Math.max(1, valueWidth));
            graphics.pose().pushPose();
            graphics.pose().translate(Math.round((left + right - valueWidth * scale) / 2F), y + 3, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, getMessage(), 0, 0, active ? BRASS : 0xFFB4B5B6, false);
            graphics.pose().popPose();
        }

        private static void drawArrow(GuiGraphics graphics, int x, int y, int direction, boolean hovered) {
            int color = hovered ? BRASS : 0xFFB8C0C4;
            for (int step = 0; step < 3; step++) {
                int column = x + direction * (1 - step);
                graphics.fill(column, y - step, column + 1, y + step + 1, color);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

}
