package ro.cfrsignals.client.screen;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import org.joml.Vector3f;


import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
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

public final class CFRSignalConfigurationScreen extends CFRConfigurationScreen {
    private static final int PLATE_FIELD_X = LEFT + VALUE_COLUMN;
    private static final String KEY = SIGNAL_KEY;

    private boolean settings;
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
                        }) {
                    @Override
                    protected boolean drawIcon(GuiGraphics graphics, int x, int y) {
                        drawHeadIcon(graphics, x, y, family);
                        return true;
                    }
                };
                addRenderableWidget(choice);
            }
        }

        addFooterButtons();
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

    @Override
    protected void applyChanges() {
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
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawConfigurationFrame(graphics, initial.position());
        if (settings) {
            int plateY = rowY(7);
            drawSettingRow(graphics, guiLeft + LEFT, plateY, Component.translatable(KEY + "plate_text"),
                    identificationText.active, identificationText.isFocused());
            panel(graphics, guiLeft + PLATE_FIELD_X, plateY + 1, LIST_WIDTH - VALUE_COLUMN - 1, ROW_HEIGHT - 2,
                    identificationText.isFocused() ? BRASS : 0xFF686C6F, 0xFF272B2D, 0xFF303437);
        }
        drawPreviewFrame(graphics, familyName(selectedFamily));
        renderPreview(graphics);
    }

    private void renderPreview(GuiGraphics graphics) {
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
        float scale = 32;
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
            scale = (float) Math.min(46, (VIEWPORT_BOTTOM - VIEWPORT_TOP - 14) / (modelTop - modelBottom));
        }
        float centerX = mechanical ? (selectedHeadAlignment == SignalHeadAlignment.LEFT ? -0.5F : 1.5F) : 0.5F;
        float centerZ = 0.5F;
        if (!mechanical) {
            centerZ += (float) CFRSignalVisualLayout.headForwardOffsetZ(selectedMount) / 2;
            if (mast) {
                centerX += (float) CFRSignalVisualLayout.headOffsetX(selectedHeadAlignment) / 2;
            }
        }
        beginPreview(graphics, scale);
        // Keep offset heads and semaphore arms centered as they turn around the pole.
        var center = new Vector3f(centerX - 0.5F, centerY, centerZ - 0.5F);
        center.rotateY((float) Math.toRadians(signal.headRotationDegrees(draft.facing())));
        graphics.pose().translate(-center.x - 0.5F, -center.y, -center.z - 0.5F);
        var buffer = minecraft.renderBuffers().bufferSource();
        renderer.renderPreview(signal, draft, graphics.pose(), buffer);
        buffer.endBatch();
        endPreview(graphics);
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
}
