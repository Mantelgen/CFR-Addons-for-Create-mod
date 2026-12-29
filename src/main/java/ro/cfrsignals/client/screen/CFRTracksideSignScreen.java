package ro.cfrsignals.client.screen;

import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import ro.cfrsignals.block.CFRTracksideSignBlock;
import ro.cfrsignals.block.CFRTracksideSignBlock.Kind;
import ro.cfrsignals.block.CFRTracksideSignBlock.Mount;
import ro.cfrsignals.blockentity.CFRTracksideSignBlockEntity;
import ro.cfrsignals.client.renderer.CFRTracksideSignRenderer;
import ro.cfrsignals.config.TracksideInscription;
import ro.cfrsignals.network.TracksideSignPayload;

public final class CFRTracksideSignScreen extends AbstractSimiScreen {
    private static final String KEY = "screen.cfrsignals.trackside.";
    private static final int WIDTH = 254;
    private static final int HEIGHT = 124;
    private static final int FOOTER = 102;
    private static final int FIELD_WIDTH = 126;
    private final TracksideSignPayload.Open initial;
    private final Kind kind;
    private final Mount mount;
    private String first;
    private String second;
    private EditBox firstBox;
    private EditBox secondBox;
    private IconButton apply;
    private TracksideInscription preview;
    private boolean valid;

    private CFRTracksideSignScreen(TracksideSignPayload.Open initial, CFRTracksideSignBlockEntity sign) {
        super(sign.getBlockState().getBlock().getName());
        this.initial = initial;
        kind = sign.kind();
        mount = sign.getBlockState().getValue(CFRTracksideSignBlock.MOUNT);
        first = initial.inscription().first();
        second = initial.inscription().second();
        if (kind == Kind.SPEED && second.isEmpty()) {
            second = kind.defaultSecond;
        }
        preview = initial.inscription();
    }

    public static void open(TracksideSignPayload.Open payload) {
        var client = Minecraft.getInstance();
        if (client.level != null && client.level.getBlockEntity(payload.pos()) instanceof CFRTracksideSignBlockEntity sign) {
            client.setScreen(new CFRTracksideSignScreen(payload, sign));
        }
    }

    @Override
    protected void init() {
        setWindowSize(WIDTH, HEIGHT);
        super.init();
        firstBox = field(37, "first", first);
        firstBox.setResponder(value -> {
            first = value;
            refresh();
        });
        if (kind == Kind.HALT) {
            addRenderableWidget(CycleButton.<String>builder(Component::literal)
                    .withValues(TracksideInscription.HALTA, TracksideInscription.POINT_OF_STOP)
                    .withInitialValue(preview.haltHeading())
                    .create(guiLeft + 10, guiTop + 69, FIELD_WIDTH, 20, label("heading"), (button, value) -> {
                        second = value;
                        refresh();
                    }));
        } else if (kind.twoFields()) {
            secondBox = field(69, "second", second);
            secondBox.setResponder(value -> {
                second = value;
                refresh();
            });
        }
        var cancel = new IconButton(guiLeft + WIDTH - 43, guiTop + FOOTER + 2, AllIcons.I_CONFIG_BACK);
        cancel.setToolTip(Component.translatable(CFRConfigurationScreen.SIGNAL_KEY + "cancel.tooltip"));
        cancel.withCallback(this::onClose);
        addRenderableWidget(cancel);
        apply = new IconButton(guiLeft + WIDTH - 22, guiTop + FOOTER + 2, AllIcons.I_CONFIRM);
        apply.green = true;
        apply.setToolTip(Component.translatable(CFRConfigurationScreen.SIGNAL_KEY + "apply.tooltip"));
        apply.withCallback(this::save);
        addRenderableWidget(apply);
        setInitialFocus(firstBox);
        refresh();
    }

    private EditBox field(int y, String line, String value) {
        var box = new EditBox(font, guiLeft + 15, guiTop + y + 5, FIELD_WIDTH - 10, 12, label(line));
        box.setBordered(false);
        box.setMaxLength(Kind.MAX_TEXT);
        box.setValue(value);
        return addRenderableWidget(box);
    }

    private Component label(String field) {
        String type = kind.station() ? "station" : kind.getSerializedName();
        return Component.translatable(KEY + type + "." + field);
    }

    private void refresh() {
        var parsed = TracksideInscription.parse(kind, first, second);
        parsed.ifPresent(value -> preview = value);
        valid = parsed.isPresent();
        apply.active = valid;
        if (secondBox != null) {
            secondBox.setEditable(kind != Kind.SPEED || !first.strip().equalsIgnoreCase("VS"));
        }
    }

    private void save() {
        if (valid) {
            PacketDistributor.sendToServer(new TracksideSignPayload.Apply(initial.pos(), preview));
            onClose();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            save();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        CFRConfigurationScreen.drawScheduleFrame(graphics, guiLeft, guiTop, WIDTH, HEIGHT, FOOTER);
        CFRConfigurationScreen.drawFittedText(graphics, title, guiLeft + 10, guiTop + 4, WIDTH - 20, 0xFF3D3834, false);
        drawField(graphics, firstBox, "first", 37, true);
        if (kind.twoFields()) {
            drawField(graphics, secondBox, "second", 69, kind != Kind.SPEED || !first.strip().equalsIgnoreCase("VS"));
        }
        var help = valid ? label(kind == Kind.HALT ? "hint." + mount.getSerializedName() : "hint") : label("invalid");
        CFRConfigurationScreen.drawFittedText(graphics, help, guiLeft + 10, guiTop + FOOTER + 7, WIDTH - 58,
                valid ? 0xFF3D3834 : 0xFF8F3027, false);
        drawPreview(graphics);
    }

    private void drawField(GuiGraphics graphics, EditBox field, String line, int y, boolean enabled) {
        CFRConfigurationScreen.drawFittedText(graphics, label(line), guiLeft + 11, guiTop + y - 11,
                FIELD_WIDTH, enabled ? 0xFFF2F0EA : 0xFFB4B5B6, false);
        CFRConfigurationScreen.panel(graphics, guiLeft + 10, guiTop + y, FIELD_WIDTH, 19,
                field.isFocused() && enabled ? 0xFFE1BC78 : 0xFF737476, 0xFF36383A, 0xFF252729);
    }

    private void drawPreview(GuiGraphics graphics) {
        int x = guiLeft + 145;
        int y = guiTop + 23;
        int w = 100;
        int h = 72;
        CFRConfigurationScreen.panel(graphics, x, y, w, h, 0xFF607981, 0xFF344C58, 0xFF233740);
        for (int line = 8; line < w - 3; line += 8) {
            graphics.fill(x + line, y + 2, x + line + 1, y + h - 2, 0x2389AAB5);
        }
        for (int line = 8; line < h - 3; line += 8) {
            graphics.fill(x + 2, y + line, x + w - 2, y + line + 1, 0x2389AAB5);
        }
        var plate = kind.plate(mount);
        double scale = Math.min(87 / plate.width(), 56 / plate.height());
        int boardWidth = (int) (scale * plate.width());
        int boardHeight = (int) (scale * plate.height());
        int left = x + (w - boardWidth) / 2;
        int top = y + (h - boardHeight) / 2;
        graphics.fill(left - 1, top - 1, left + boardWidth + 1, top + boardHeight + 1, 0xFF18252D);
        graphics.fill(left, top, left + boardWidth, top + boardHeight, CFRTracksideSignRenderer.faceColor(kind));
        var wallTexture = mount == Mount.WALL ? CFRTracksideSignRenderer.wallBoardTexture(kind) : null;
        if (kind == Kind.GRADIENT) {
            graphics.blit(CFRTracksideSignRenderer.arrow(preview), left, top, boardWidth, boardHeight,
                    0, 0, 32, 32, 32, 32);
        } else if (wallTexture != null) {
            graphics.blit(wallTexture, left, top, boardWidth, boardHeight,
                    0, 0, 128, 64, 128, 64);
        }
        for (var line : CFRTracksideSignRenderer.lines(kind, mount, preview)) {
            var label = line.label(kind, mount);
            int labelWidth = font.width(label);
            int allowed = Math.round(boardWidth * line.width());
            float aspect = line.aspect(kind, mount);
            float textScale = Math.min(boardHeight * line.height() / font.lineHeight,
                    allowed / (Math.max(1, labelWidth) * aspect));
            graphics.pose().pushPose();
            graphics.pose().translate(left + boardWidth * line.x(), top + boardHeight * line.y(), 0);
            graphics.pose().scale(textScale * aspect, textScale, 1);
            graphics.drawString(font, label, -labelWidth / 2, -font.lineHeight / 2, line.color(), false);
            graphics.pose().popPose();
        }
    }
}
