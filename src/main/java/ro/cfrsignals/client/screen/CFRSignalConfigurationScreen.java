package ro.cfrsignals.client.screen;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import com.simibubi.create.AllKeys;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;

import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import ro.cfrsignals.blockentity.CFRSignalBlockEntity;
import ro.cfrsignals.client.model.CFRSignalVisualLayout;
import ro.cfrsignals.client.renderer.CFRSignalRenderer;
import ro.cfrsignals.config.AuxiliaryIndicator;
import ro.cfrsignals.config.CFRSignalConfiguration;
import ro.cfrsignals.config.CFRSignalConfiguration.SignalFamily;
import ro.cfrsignals.config.IdentificationPlatePosition;
import ro.cfrsignals.config.SignalFacing;
import ro.cfrsignals.config.SignalFinish;
import ro.cfrsignals.config.SignalHeadAlignment;
import ro.cfrsignals.config.SignalMount;
import ro.cfrsignals.config.SignalOptionCompatibility;
import ro.cfrsignals.network.ApplySignalConfigurationPayload;
import ro.cfrsignals.network.OpenSignalConfigurationPayload;

public final class CFRSignalConfigurationScreen extends AbstractSimiScreen {
    private static final int WINDOW_WIDTH = 304;
    private static final int WINDOW_HEIGHT = 184;
    private static final int LEFT = 9;
    private static final int LIST_WIDTH = 137;
    private static final int PREVIEW_X = 153;
    private static final int PREVIEW_WIDTH = 142;
    private static final int PREVIEW_TOP = 20;
    private static final int PREVIEW_HEIGHT = 136;
    private static final int VIEWPORT_TOP = PREVIEW_TOP + 19;
    private static final int VIEWPORT_BOTTOM = PREVIEW_TOP + PREVIEW_HEIGHT - 3;
    private static final int VIEWPORT_CENTER = (VIEWPORT_TOP + VIEWPORT_BOTTOM) / 2;
    private static final float DEFAULT_ROTATION = -14;
    private static final float DEFAULT_PITCH = -12;
    private static final int FOOTER_TOP = WINDOW_HEIGHT - 24;
    private static final int HEADER_HEIGHT = 16;
    private static final int ROW_HEIGHT = 14;
    private static final int VALUE_COLUMN = 58;
    private static final int PLATE_FIELD_X = LEFT + VALUE_COLUMN;
    private static final int CANCEL_X = 253;
    private static final int INK = 0xFF3D3834;
    private static final int BRASS = 0xFFEFC984;
    private static final String KEY = "screen.cfrsignals.signal_configuration.";

    private boolean settings;
    private final Quaternionf orientation = new Quaternionf();
    private float zoom = 1;
    private float screenX;
    private float screenY;
    private int dragButton = -1;

    private final OpenSignalConfigurationPayload initial;
    private SignalFamily selectedFamily;
    private SignalFacing selectedFacing;
    private SignalHeadAlignment selectedHeadAlignment;
    private IdentificationPlatePosition selectedPlatePosition;
    private SignalMount selectedMount;
    private SignalFinish selectedFinish;
    private AuxiliaryIndicator selectedAuxiliaryIndicator;
    private boolean ladderEnabled;
    private boolean electricalBoxEnabled;
    private boolean identificationPlateEnabled;
    private String identificationPlateText;
    private CreateValueButton<Boolean> identificationPlateButton;
    private CreateValueButton<IdentificationPlatePosition> identificationPlatePositionButton;
    private EditBox identificationText;

    private CFRSignalConfigurationScreen(OpenSignalConfigurationPayload initial) {
        super(Component.translatable("screen.cfrsignals.signal_configuration"));
        this.initial = initial;
        selectedFamily = SignalFamily.fromNetworkId(initial.familyId());
        selectedFacing = SignalFacing.fromNetworkId(initial.facingId());
        selectedHeadAlignment = SignalHeadAlignment.fromNetworkId(initial.headAlignmentId());
        selectedPlatePosition = IdentificationPlatePosition.fromNetworkId(
                initial.identificationPlatePositionId()
        );
        selectedMount = SignalMount.fromNetworkId(initial.mountId());
        selectedFinish = SignalFinish.fromNetworkId(initial.finishId());
        selectedAuxiliaryIndicator = AuxiliaryIndicator.fromNetworkId(initial.auxiliaryIndicatorId());
        ladderEnabled = SignalOptionCompatibility.supportsLadder(selectedFamily, selectedMount);
        electricalBoxEnabled = SignalOptionCompatibility.supportsElectricalBox(selectedFamily, selectedMount);
        identificationPlateEnabled = initial.identificationPlateEnabled();
        identificationPlateText = initial.identificationText();
        normalizeDraft();
        resetView();
    }

    public static void open(OpenSignalConfigurationPayload payload) {
        if (!SignalFamily.isValidNetworkId(payload.familyId())
                || !SignalFacing.isValidNetworkId(payload.facingId())
                || !SignalHeadAlignment.isValidNetworkId(payload.headAlignmentId())
                || !IdentificationPlatePosition.isValidNetworkId(payload.identificationPlatePositionId())
                || !SignalMount.isValidNetworkId(payload.mountId())
                || !SignalFinish.isValidNetworkId(payload.finishId())
                || !AuxiliaryIndicator.isValidNetworkId(payload.auxiliaryIndicatorId())
                || payload.cantileverSignalCount() < CFRSignalConfiguration.MIN_CANTILEVER_SIGNAL_COUNT
                || payload.cantileverSignalCount() > CFRSignalConfiguration.MAX_CANTILEVER_SIGNAL_COUNT
                || !CFRSignalConfiguration.isValidIdentificationText(payload.identificationText())) {
            return;
        }
        Minecraft.getInstance().setScreen(new CFRSignalConfigurationScreen(payload));
    }

    @Override
    protected void init() {
        setWindowSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        super.init();
        int left = guiLeft + LEFT;
        int top = guiTop + PREVIEW_TOP;
        addRenderableWidget(new Choice(left, top, 67, Component.translatable(KEY + "head"),
                !settings, () -> switchTab(false)));
        addRenderableWidget(new Choice(left + 69, top, 68, Component.translatable(KEY + "settings"),
                settings, () -> switchTab(true)));
        if (settings) {
            addSettings();
        } else {
            int row = 0;
            for (SignalFamily family : SignalFamily.values()) {
                Choice choice = new Choice(left, top + 16 + row++ * 15, LIST_WIDTH,
                        familyName(family), family == selectedFamily, () -> {
                            if (selectedFamily == family) {
                                return;
                            }
                            selectedFamily = family;
                            normalizeDraft();
                            rebuildWidgets();
                        });
                choice.family = family;
                addRenderableWidget(choice);
            }
        }

        IconButton reset = new IconButton(guiLeft + LEFT, guiTop + FOOTER_TOP + 3, AllIcons.I_CONFIG_RESET);
        reset.setToolTip(Component.translatable(KEY + "reset_view"));
        reset.withCallback(this::resetView);
        addRenderableWidget(reset);

        IconButton cancelButton = new IconButton(guiLeft + CANCEL_X, guiTop + FOOTER_TOP + 3, AllIcons.I_CONFIG_BACK);
        cancelButton.setToolTip(Component.translatable(KEY + "cancel.tooltip"));
        cancelButton.withCallback(this::onClose);
        addRenderableWidget(cancelButton);
        IconButton applyButton = new IconButton(guiLeft + 276, guiTop + FOOTER_TOP + 3, AllIcons.I_CONFIRM);
        applyButton.green = true;
        applyButton.setToolTip(Component.translatable(KEY + "apply.tooltip"));
        applyButton.withCallback(this::applyChanges);
        addRenderableWidget(applyButton);
    }

    private void resetView() {
        orientation.rotationX((float) Math.toRadians(DEFAULT_PITCH))
                .rotateY((float) Math.toRadians(DEFAULT_ROTATION));
        zoom = 1;
        screenX = screenY = 0;
    }

    private void switchTab(boolean next) {
        if (settings != next) {
            settings = next;
            rebuildWidgets();
        }
    }

    private void addSettings() {
        addValueControl(0, SignalOptionCompatibility.allowedMounts(selectedFamily), selectedMount,
                CFRSignalConfigurationScreen::mountName, mount -> {
                    selectedMount = mount;
                    normalizeDraft();
                    rebuildWidgets();
                }, "mount");
        List<SignalFacing> facings = selectedMount == SignalMount.WALL
                ? List.of(SignalFacing.STRAIGHT) : List.of(SignalFacing.values());
        addValueControl(1, facings, selectedFacing,
                facing -> Component.translatable(KEY + "facing." + facing.getSerializedName()),
                facing -> selectedFacing = facing, "facing");
        addValueControl(2, SignalOptionCompatibility.allowedFinishes(selectedFamily), selectedFinish,
                CFRSignalConfigurationScreen::finishName, finish -> selectedFinish = finish, "finish");
        addValueControl(3, SignalOptionCompatibility.allowedHeadAlignments(selectedFamily, selectedMount),
                selectedHeadAlignment, CFRSignalConfigurationScreen::alignmentName,
                alignment -> selectedHeadAlignment = alignment, "head_alignment");
        boolean mechanical = selectedFamily == SignalFamily.MECHANICAL_SEMAPHORE;
        addValueControl(4, SignalOptionCompatibility.allowedIndicators(selectedFamily), selectedAuxiliaryIndicator,
                mechanical ? indicator -> enabledName(indicator != AuxiliaryIndicator.SEMAPHORE_ARM_ONLY)
                        : CFRSignalConfigurationScreen::indicatorName,
                indicator -> selectedAuxiliaryIndicator = indicator,
                mechanical ? "semaphore_lamps" : "auxiliary_indicator");
        identificationPlateButton = addValueControl(5, List.of(false, true), identificationPlateEnabled,
                CFRSignalConfigurationScreen::enabledName, enabled -> {
                    identificationPlateEnabled = enabled;
                    updateControlState();
                }, "identification_plate");
        identificationPlatePositionButton = addValueControl(6, List.of(IdentificationPlatePosition.values()),
                selectedPlatePosition, CFRSignalConfigurationScreen::platePositionName,
                position -> selectedPlatePosition = position, "plate_position");

        identificationText = new EditBox(font, guiLeft + PLATE_FIELD_X + 4, rowY(7) + 3, LIST_WIDTH - VALUE_COLUMN - 8, 10,
                Component.translatable(KEY + "plate_text"));
        identificationText.setBordered(false);
        identificationText.setTextColor(0xFFFFF1D2);
        identificationText.setTextColorUneditable(0xFF958E83);
        identificationText.setMaxLength(CFRSignalConfiguration.MAX_IDENTIFICATION_TEXT_LENGTH);
        identificationText.setFilter(CFRSignalConfiguration::isValidIdentificationText);
        identificationText.setValue(identificationPlateText);
        identificationText.setResponder(text -> identificationPlateText = text);
        identificationText.setTooltip(Tooltip.create(Component.translatable(
                KEY + "plate_text.tooltip", CFRSignalConfiguration.MAX_IDENTIFICATION_TEXT_LENGTH)));
        addRenderableWidget(identificationText);
        updateControlState();
    }

    private int rowY(int row) {
        return guiTop + 36 + row * (ROW_HEIGHT + 1);
    }

    private <T> CreateValueButton<T> addValueControl(int row, List<T> values, T initialValue,
            Function<T, Component> formatter, Consumer<T> responder, String key) {
        String label = switch (key) {
            case "head_alignment" -> selectedFamily == SignalFamily.MECHANICAL_SEMAPHORE ? "arm_side" : "alignment";
            case "auxiliary_indicator" -> "indicator";
            case "identification_plate" -> "plate";
            case "plate_position" -> "plate_height";
            default -> key;
        };
        CreateValueButton<T> control = new CreateValueButton<>(guiLeft + LEFT, rowY(row), LIST_WIDTH, ROW_HEIGHT,
                values, initialValue, formatter, responder, Component.translatable(KEY + label));
        control.active = values.size() > 1;
        control.setTooltip(Tooltip.create(Component.translatable(KEY + key + ".tooltip")));
        return addRenderableWidget(control);
    }

    private void updateControlState() {
        boolean supported = SignalOptionCompatibility.supportsIdentificationPlate(selectedFamily);
        identificationPlateButton.active = supported;
        identificationPlatePositionButton.active = supported && identificationPlateEnabled;
        identificationText.active = supported && identificationPlateEnabled;
    }

    private void normalizeDraft() {
        selectedMount = SignalOptionCompatibility.normalizeMount(selectedFamily, selectedMount);
        if (selectedMount == SignalMount.WALL) {
            selectedFacing = SignalFacing.STRAIGHT;
        }
        selectedFinish = SignalOptionCompatibility.normalizeFinish(selectedFamily, selectedFinish);
        selectedAuxiliaryIndicator = SignalOptionCompatibility.normalizeIndicator(
                selectedFamily,
                selectedAuxiliaryIndicator
        );
        selectedHeadAlignment = SignalOptionCompatibility.normalizeHeadAlignment(
                selectedFamily,
                selectedMount,
                selectedHeadAlignment
        );
        ladderEnabled = SignalOptionCompatibility.supportsLadder(selectedFamily, selectedMount);
        electricalBoxEnabled = SignalOptionCompatibility.supportsElectricalBox(selectedFamily, selectedMount);
        if (!SignalOptionCompatibility.supportsIdentificationPlate(selectedFamily)) {
            identificationPlateEnabled = false;
        }
    }

    private void applyChanges() {
        PacketDistributor.sendToServer(new ApplySignalConfigurationPayload(
                initial.position(),
                selectedFamily,
                ladderEnabled,
                electricalBoxEnabled,
                identificationPlateEnabled,
                identificationPlateText,
                selectedHeadAlignment,
                selectedPlatePosition,
                selectedMount,
                selectedFinish,
                selectedAuxiliaryIndicator,
                CFRSignalConfiguration.DEFAULT_CANTILEVER_SIGNAL_COUNT,
                selectedFacing
        ));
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
        int x = guiLeft;
        int y = guiTop;
        drawScheduleFrame(graphics, x, y, WINDOW_WIDTH, WINDOW_HEIGHT, FOOTER_TOP);
        graphics.drawString(font, title, x + 10, y + 4, INK, false);
        String coordinates = initial.position().toShortString();
        int coordinateX = x + 294 - font.width(coordinates);
        graphics.drawString(font, coordinates, coordinateX, y + 4, 0xFF554F48, false);
        drawPreviewHelp(graphics, x, y);
        if (settings) {
            int plateY = rowY(7);
            drawSettingRow(graphics, x + LEFT, plateY, Component.translatable(KEY + "plate_text"),
                    identificationText.active, identificationText.isFocused());
            panel(graphics, x + PLATE_FIELD_X, plateY + 1, LIST_WIDTH - VALUE_COLUMN - 1, ROW_HEIGHT - 2,
                    identificationText.isFocused() ? BRASS : 0xFF686C6F, 0xFF272B2D, 0xFF303437);
        }
        renderPreview(graphics, x + PREVIEW_X, y + PREVIEW_TOP);
        String magnification = Math.round(zoom * 100) + "%";
        graphics.drawString(font, magnification, x + PREVIEW_X + PREVIEW_WIDTH - 6 - font.width(magnification),
                y + PREVIEW_TOP + 6, 0xFFD8E5E8, false);
    }

    private void drawPreviewHelp(GuiGraphics graphics, int x, int y) {
        Component help = Component.translatable(KEY + "preview_help");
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

    static void drawScheduleFrame(GuiGraphics graphics, int x, int y, int width, int height, int footerTop) {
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

    private static void panel(GuiGraphics graphics, int x, int y, int width, int height,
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

    private static void drawSettingRow(GuiGraphics graphics, int x, int y, Component label,
            boolean active, boolean focused) {
        panel(graphics, x, y, LIST_WIDTH, ROW_HEIGHT, focused ? BRASS : 0xFF656768,
                0xFF535557, 0xFF464849);
        Font font = Minecraft.getInstance().font;
        float scale = Math.min(1F, (VALUE_COLUMN - 9F) / Math.max(1, font.width(label)));
        graphics.pose().pushPose();
        graphics.pose().translate(x + 5, y + 3, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, label, 0, 0, active ? 0xFFF2F0EA : 0xFFB4B5B6, false);
        graphics.pose().popPose();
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

    private void renderPreview(GuiGraphics graphics, int x, int y) {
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
        Component name = familyName(selectedFamily);
        graphics.pose().pushPose();
        graphics.pose().translate(x + 7, y + 6, 0);
        float nameScale = Math.min(1F, (PREVIEW_WIDTH - 48F) / Math.max(1, font.width(name)));
        graphics.pose().scale(nameScale, nameScale, 1);
        graphics.drawString(font, name, 0, 0, BRASS, false);
        graphics.pose().popPose();
        if (minecraft.level == null
                || !(minecraft.level.getBlockEntity(initial.position()) instanceof CFRSignalBlockEntity signal)
                || !(minecraft.getBlockEntityRenderDispatcher().getRenderer(signal) instanceof CFRSignalRenderer renderer)) {
            return;
        }
        CFRSignalConfiguration draft = signal.getConfiguration().withEditorSettings(
                selectedFamily, ladderEnabled, electricalBoxEnabled, identificationPlateEnabled,
                identificationPlateText, selectedHeadAlignment, selectedPlatePosition,
                selectedMount, selectedFinish, selectedAuxiliaryIndicator).withFacing(selectedFacing);
        boolean mechanical = selectedFamily == SignalFamily.MECHANICAL_SEMAPHORE;
        boolean mast = selectedMount == SignalMount.MAST;
        float scale = 32 * zoom;
        float centerY = mast ? 0.1F : 0.6F;
        if (!mechanical) {
            var layout = CFRSignalVisualLayout.headLayout(draft);
            double modelBottom = layout.bottom();
            if (draft.identificationPlateEnabled()) {
                modelBottom = Math.min(modelBottom, CFRSignalVisualLayout.plateOffset(draft));
            }
            double modelTop = layout.top();
            centerY = (float) ((modelTop + modelBottom) / 2 - (mast ? 0.5 : 0));
            // Reserve room for the hoods when the model is tilted, then apply the user's zoom.
            scale = (float) Math.min(46, (VIEWPORT_BOTTOM - VIEWPORT_TOP - 14) / (modelTop - modelBottom)) * zoom;
        }
        float centerX = mechanical ? (selectedHeadAlignment == SignalHeadAlignment.LEFT ? -0.5F : 1.5F) : 0.5F;
        float centerZ = 0.5F;
        if (!mechanical && selectedMount == SignalMount.MAST) {
            centerZ += (float) CFRSignalVisualLayout.headForwardOffsetZ() / 2;
            centerX += (float) CFRSignalVisualLayout.headOffsetX(selectedHeadAlignment) / 2;
        }
        graphics.enableScissor(x + 3, guiTop + VIEWPORT_TOP, right - 3, guiTop + VIEWPORT_BOTTOM);
        graphics.pose().pushPose();
        graphics.pose().translate(x + PREVIEW_WIDTH / 2F + screenX, guiTop + VIEWPORT_CENTER + screenY, 300);
        graphics.pose().scale(-scale, -scale, -scale);
        graphics.pose().mulPose(orientation);
        // Keep offset heads and semaphore arms centered as they turn around the pole.
        var center = new Vector3f(centerX - 0.5F, centerY, centerZ - 0.5F);
        center.rotateY((float) Math.toRadians(signal.headRotationDegrees(draft.facing())));
        graphics.pose().translate(-center.x - 0.5F, -center.y, -center.z - 0.5F);
        var buffer = minecraft.renderBuffers().bufferSource();
        renderer.renderPreview(signal, draft, graphics.pose(), buffer);
        buffer.endBatch();
        graphics.pose().popPose();
        graphics.disableScissor();
    }

    private static Component familyName(SignalFamily family) {
        return Component.translatable("family.cfrsignals." + family.getSerializedName());
    }

    private static Component alignmentName(SignalHeadAlignment alignment) {
        return Component.translatable("alignment.cfrsignals." + alignment.getSerializedName());
    }

    private static Component platePositionName(IdentificationPlatePosition position) {
        return Component.translatable("plate_position.cfrsignals." + position.getSerializedName());
    }

    private static Component mountName(SignalMount mount) {
        return switch (mount) {
            case CANTILEVER, POLE_INLINE, WALL -> Component.translatable(KEY + "mount." + mount.getSerializedName());
            default -> Component.translatable("mount.cfrsignals." + mount.getSerializedName());
        };
    }

    private static Component finishName(SignalFinish finish) {
        return Component.translatable(KEY + "finish." + finish.getSerializedName());
    }

    private static Component indicatorName(AuxiliaryIndicator indicator) {
        return switch (indicator) {
            case SHORT_DISTANCE, LEFT_TRACK, NEXT_SPEED_30, NEXT_SPEED_60 ->
                    Component.translatable(KEY + "indicator." + indicator.getSerializedName());
            default -> Component.translatable("indicator.cfrsignals." + indicator.getSerializedName());
        };
    }

    private static Component enabledName(Boolean enabled) {
        return Component.translatable(KEY + (enabled ? "on" : "off"));
    }

    private static void drawHeadIcon(GuiGraphics g, int x, int y, SignalFamily family) {
        int dark = 0xFF202427;
        int white = 0xFFFFF8D8;
        int red = 0xFFF35C4B;
        int steel = 0xFFB7B6AC;
        if (family == SignalFamily.MECHANICAL_SEMAPHORE) {
            g.fill(x + 2, y + 1, x + 3, y + 11, steel);
            g.fill(x + 2, y + 2, x + 11, y + 5, red);
            g.fill(x + 4, y + 3, x + 10, y + 4, white);
            g.fill(x + 9, y + 1, x + 11, y + 6, red);
            return;
        }
        g.fill(x + 5, y + 4, x + 7, y + 11, steel);
        if (family == SignalFamily.EMERGENCY) {
            for (int i = -3; i <= 3; i++) {
                int half = 3 - Math.abs(i);
                g.fill(x + 5 - half, y + 4 + i, x + 6 + half, y + 5 + i, dark);
            }
            g.fill(x + 4, y + 3, x + 7, y + 6, red);
            return;
        }
        if (family == SignalFamily.REPEATER) {
            g.fill(x + 2, y + 1, x + 9, y + 9, dark);
            g.fill(x + 4, y + 2, x + 5, y + 8, white);
            g.fill(x + 4, y + 2, x + 8, y + 3, white);
            return;
        }
        boolean triple = family == SignalFamily.THREE_LIGHT || family == SignalFamily.TMV;
        boolean shunting = family == SignalFamily.SHUNTING || family == SignalFamily.LEGACY_DWARF_ENTRY;
        g.fill(x + 3, y + (triple ? 0 : 3), x + 9, y + 10, dark);
        if (triple) {
            g.fill(x + 5, y + 1, x + 7, y + 3, 0xFFFFC835);
        }
        g.fill(x + 5, y + 4, x + 7, y + 6, shunting ? white : 0xFF55E68F);
        g.fill(x + 5, y + 7, x + 7, y + 9, family == SignalFamily.SHUNTING ? 0xFF6CAEFF : red);
        if (family == SignalFamily.TMV) {
            g.fill(x + 2, y + 9, x + 9, y + 11, dark);
            g.fill(x + 4, y + 10, x + 7, y + 11, 0xFFFFC835);
        } else if (family == SignalFamily.LEGACY_DWARF_ENTRY) {
            g.fill(x + 2, y + 9, x + 9, y + 11, steel);
        }
    }

    private static final class Choice extends AbstractButton {
        private final boolean selected;
        private final Runnable action;
        private SignalFamily family;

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
            boolean pressed = isHovered() && AllKeys.isMouseButtonDown(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            boolean hover = isHoveredOrFocused();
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
            Font font = Minecraft.getInstance().font;
            int textX = x + 22;
            if (family != null) {
                drawHeadIcon(graphics, x + 5, y + 1, family);
                if (selected) {
                    graphics.fill(x + width - 6, y + 4, x + width - 4, y + 10, BRASS);
                }
            }
            int available = family == null ? width - 8 : width - 30;
            float scale = Math.min(1F, available / (float) Math.max(1, font.width(getMessage())));
            graphics.pose().pushPose();
            if (family == null) {
                textX = x + Math.round((width - font.width(getMessage()) * scale) / 2);
            }
            graphics.pose().translate(textX, y + 3, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, getMessage(), 0, 0, selected ? BRASS : 0xFFF1F2F1, false);
            graphics.pose().popPose();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private static final class CreateValueButton<T> extends AbstractButton {
        private final List<T> values;
        private final Function<T, Component> formatter;
        private final Consumer<T> responder;
        private final Component label;
        private int valueIndex;

        private CreateValueButton(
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
