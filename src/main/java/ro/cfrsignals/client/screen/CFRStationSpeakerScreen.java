package ro.cfrsignals.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import ro.cfrsignals.network.StationSpeakerPayload;
import ro.cfrsignals.network.StationSpeakerPayload.Settings;
import ro.cfrsignals.railway.CFRStationAnnouncements.Mode;

public final class CFRStationSpeakerScreen extends AbstractSimiScreen {
    private static final String KEY = "screen.cfrsignals.station_speaker.";
    private static final int WIDTH = 254;
    private static final int HEIGHT = 162;
    private static final int FOOTER = 138;
    private final StationSpeakerPayload.Open initial;
    private final List<Choice> choices = new ArrayList<>();
    private Choice station;
    private Mode mode;

    public CFRStationSpeakerScreen(StationSpeakerPayload.Open initial) {
        super(label("title"));
        this.initial = initial;
        choices.add(new Choice(Optional.empty(), label("none"), label("none")));
        for (var option : initial.stations()) {
            Component name = Component.literal(option.name());
            choices.add(new Choice(Optional.of(option.id()), name,
                    label("station_location", name, option.pos().toShortString())));
        }
        Optional<UUID> selected = initial.settings().station();
        station = choices.stream().filter(choice -> choice.id.equals(selected)).findFirst().orElseGet(() -> {
            var missing = new Choice(selected, label("missing"), label("missing"));
            choices.add(missing);
            return missing;
        });
        mode = initial.settings().mode();
    }

    @Override
    protected void init() {
        setWindowSize(WIDTH, HEIGHT);
        super.init();
        addRenderableWidget(CycleButton.<Choice>builder(choice -> Component.literal(
                        font.plainSubstrByWidth(choice.name.getString(), WIDTH - 36)))
                .withValues(choices).withInitialValue(station).displayOnlyValue()
                .withTooltip(choice -> Tooltip.create(choice.tooltip))
                .create(guiLeft + 10, guiTop + 40, WIDTH - 20, 18, label("station"), (button, value) -> station = value));
        addRenderableWidget(CycleButton.<Mode>builder(value -> label("event." + value.name().toLowerCase(Locale.ROOT)))
                .withValues(Mode.values()).withInitialValue(mode).displayOnlyValue()
                .create(guiLeft + 10, guiTop + 78, WIDTH - 20, 18, label("events"), (button, value) -> mode = value));
        int groupY = guiTop + 114;
        addRenderableWidget(Button.builder(label("link_speakers"), button -> link(false))
                .bounds(guiLeft + 10, groupY, 115, 18).build());
        var unlink = Button.builder(label("unlink_speaker"), button -> link(true))
                .bounds(guiLeft + 129, groupY, 115, 18).build();
        unlink.active = initial.speakers() > 1;
        addRenderableWidget(unlink);
        var cancel = new IconButton(guiLeft + WIDTH - 43, guiTop + FOOTER + 2, AllIcons.I_CONFIG_BACK);
        cancel.setToolTip(Component.translatable(CFRConfigurationScreen.SIGNAL_KEY + "cancel.tooltip"));
        cancel.withCallback(this::onClose);
        addRenderableWidget(cancel);
        var confirm = new IconButton(guiLeft + WIDTH - 22, guiTop + FOOTER + 2, AllIcons.I_CONFIRM);
        confirm.green = true;
        confirm.setToolTip(Component.translatable(CFRConfigurationScreen.SIGNAL_KEY + "apply.tooltip"));
        confirm.withCallback(this::save);
        addRenderableWidget(confirm);
    }

    private void save() {
        PacketDistributor.sendToServer(new StationSpeakerPayload.Apply(initial.pos(), new Settings(station.id, mode)));
        onClose();
    }

    private void link(boolean unlink) {
        PacketDistributor.sendToServer(new StationSpeakerPayload.Link(initial.pos(), unlink));
        onClose();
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
        graphics.drawString(font, label("station"), guiLeft + 10, guiTop + 29, 0xFFF2F0EA, false);
        graphics.drawString(font, label("events"), guiLeft + 10, guiTop + 67, 0xFFF2F0EA, false);
        graphics.drawString(font, label("speaker_count", initial.speakers()), guiLeft + 10, guiTop + 103, 0xFFF2F0EA, false);
        String help = initial.stations().isEmpty() ? "no_stations" : "help";
        CFRConfigurationScreen.drawFittedText(graphics, label(help), guiLeft + 10, guiTop + FOOTER + 7, WIDTH - 57, 0xFF3D3834, false);
    }

    private static Component label(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    private record Choice(Optional<UUID> id, Component name, Component tooltip) {}
}
