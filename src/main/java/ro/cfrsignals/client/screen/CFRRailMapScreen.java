package ro.cfrsignals.client.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.compat.trainmap.TrainMapSyncClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import ro.cfrsignals.client.CFRRailMapPreferences;
import ro.cfrsignals.client.CFRRailMapPreferences.Stops;
import ro.cfrsignals.network.RailMapPayload;
import ro.cfrsignals.network.RailMapPayload.Kind;
import ro.cfrsignals.network.RailMapPayload.Marker;
import ro.cfrsignals.network.RailMapPayload.Segment;

public final class CFRRailMapScreen extends Screen {
    private static final String KEY = "screen.cfrsignals.rail_map.";
    private static final int GOLD = 0xFFF3C775;
    private static final int TEXT = 0xFFE6EDF0;
    private static final int MUTED = 0xFF9FB5BB;
    private static final int BORDER = 0xFF3B5367;
    private static final int PLAYER = 0xFF6AE5DC;
    private static final int TOP = 0;
    private static final int BROWSE_TOP = 43;
    private static final int LIST_TOP = 93;
    private static final int MARGIN = 12;
    private static final int ROW = 18;
    private static final int POLL_TICKS = 40;
    private static int nextRequestId;
    private final List<Segment> incomingRails = new ArrayList<>();
    private final List<Marker> incomingMarkers = new ArrayList<>();
    private final Map<UUID, List<CFRRailMapTrains.Coach>> frameTrains = new HashMap<>();
    private List<Segment> rails = List.of();
    private List<Marker> markers = List.of();
    private List<Marker> visible = List.of();
    private EditBox search;
    private Button layerButton;
    private Button browseButton;
    private String query = "";
    private Layer layer = Layer.ALL;
    private Stops stops = CFRRailMapPreferences.stops();
    private boolean labels = CFRRailMapPreferences.labels();
    private boolean browsing;
    private boolean legend;
    private Marker selection;
    private int requestId;
    private int ticks = POLL_TICKS;
    private int rowOffset;
    private boolean loaded;
    private boolean refreshTracks = true;
    private ResourceLocation dimension;
    private double centerX;
    private double centerZ;
    private double scale = 1;
    private double pressX;
    private double pressY;
    private boolean dragging;

    public CFRRailMapScreen() {
        super(label("title"));
    }

    @Override
    protected void init() {
        dimension = minecraft.level.dimension().location();
        int right = sidebar();
        int listWidth = sidebarRight() - right - 16;
        search = new EditBox(font, right + 8, BROWSE_TOP + 8, listWidth, 18, label("search"));
        search.setMaxLength(128);
        search.setHint(label("search"));
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            filter();
        });
        addRenderableWidget(search);
        layerButton = button(layerLabel(), right + 8, BROWSE_TOP + 29, listWidth, clicked -> {
            Layer[] layers = Layer.values();
            layer = layers[(layer.ordinal() + 1) % layers.length];
            clicked.setMessage(layerLabel());
            filter();
        });
        browseButton = button(label("browse"), width - 146, 14, 53, clicked -> {
            browsing = !browsing;
            updateBrowser();
            if (browsing) {
                setFocused(search);
            } else {
                setFocused(clicked);
            }
        });
        updateBrowser();
        button(label("refresh"), width - 89, 14, 53, clicked -> {
            refreshTracks = true;
            if (ticks >= 24) {
                tickMap();
            }
        });
        button(Component.literal("×"), width - 32, 14, 20, clicked -> onClose())
                .setTooltip(net.minecraft.client.gui.components.Tooltip.create(label("close")));

        int y = toolbarY();
        button(label("center"), MARGIN, y, 42, clicked -> centerOnPlayer());
        button(label("fit"), MARGIN + 46, y, 28, clicked -> fit());
        button(stopLabel(), MARGIN + 78, y, 101, clicked -> {
            stops = stops.next();
            CFRRailMapPreferences.setStops(stops);
            clicked.setMessage(stopLabel());
            filter();
        }).setTooltip(net.minecraft.client.gui.components.Tooltip.create(label("stop_source.tooltip")));
        button(labelsLabel(), MARGIN + 183, y, 59, clicked -> {
            labels = !labels;
            CFRRailMapPreferences.setLabels(labels);
            clicked.setMessage(labelsLabel());
        });
        button(label("legend"), MARGIN + 246, y, 48, clicked -> {
            legend = !legend;
            clicked.setMessage(label(legend ? "hide_legend" : "legend"));
        });
        button(Component.literal("+"), width - 32, zoomY(), 20, clicked -> zoom(mapCenterX(), mapCenterY(), 1))
                .setTooltip(net.minecraft.client.gui.components.Tooltip.create(label("zoom_in")));
        button(Component.literal("−"), width - 32, zoomY() + 62, 20, clicked -> zoom(mapCenterX(), mapCenterY(), -1))
                .setTooltip(net.minecraft.client.gui.components.Tooltip.create(label("zoom_out")));
    }

    private Button button(Component message, int x, int y, int width, Button.OnPress action) {
        return addRenderableWidget(new Button(x, y, width, 19, message, action, narration -> narration.get()) {
            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
                int ink = isHoveredOrFocused() ? GOLD : TEXT;
                int border = isHoveredOrFocused() ? 0xFF987544 : BORDER;
                CFRConfigurationScreen.panel(g, getX(), getY(), getWidth(), getHeight(), border, 0xF5223448, 0xF5111F30);
                String caption = font.plainSubstrByWidth(getMessage().getString(), getWidth() - 6);
                int left = getX() + (getWidth() - font.width(caption)) / 2;
                g.drawString(font, caption, left, getY() + 6, ink, false);
            }
        });
    }

    private Component layerLabel() {
        return label(layer.name().toLowerCase(Locale.ROOT));
    }

    private Component stopLabel() {
        return label("stop_source." + stops.name().toLowerCase(Locale.ROOT));
    }

    private Component labelsLabel() {
        return label(labels ? "labels_on" : "labels_off");
    }

    private void updateBrowser() {
        search.visible = browsing;
        layerButton.visible = browsing;
        browseButton.setMessage(label(browsing ? "hide_browse" : layer != Layer.ALL || !query.isBlank() ? "filtered" : "browse"));
    }

    private void centerOnPlayer() {
        if (minecraft.player != null) {
            centerX = minecraft.player.getX();
            centerZ = minecraft.player.getZ();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (minecraft.level == null || !minecraft.level.dimension().location().equals(dimension)) {
            onClose();
        } else {
            TrainMapSyncClient.requestData();
            if (++ticks >= POLL_TICKS) {
                tickMap();
            }
        }
    }

    @Override
    public void removed() {
        TrainMapSyncClient.stopRequesting();
        super.removed();
    }

    private void tickMap() {
        if (minecraft.getConnection() != null) {
            ticks = 0;
            requestId = ++nextRequestId;
            incomingRails.clear();
            incomingMarkers.clear();
            PacketDistributor.sendToServer(new RailMapPayload.Request(requestId, refreshTracks));
        }
    }

    public void receive(RailMapPayload.Page page) {
        if (page.id() != requestId) {
            return;
        }
        incomingRails.addAll(page.rails());
        incomingMarkers.addAll(page.markers());
        if (!page.last()) {
            return;
        }
        if (page.tracks()) {
            rails = List.copyOf(incomingRails);
            refreshTracks = false;
        }
        markers = incomingMarkers.stream().sorted(Comparator.comparing(this::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(marker -> marker.pos())).toList();
        if (selection != null) {
            Marker previous = selection;
            selection = markers.stream().filter(marker -> marker.kind() == previous.kind() &&
                    (marker.kind() == Kind.TRAIN ? marker.trainId().equals(previous.trainId()) : marker.pos().equals(previous.pos())))
                    .findFirst().orElse(null);
        }
        updateVisible();
        if (!loaded) {
            loaded = true;
            fit();
        }
        incomingRails.clear();
        incomingMarkers.clear();
    }

    private void filter() {
        rowOffset = 0;
        updateVisible();
        if (selection != null && !visible.contains(selection)) {
            selection = null;
        }
        updateBrowser();
    }

    private void updateVisible() {
        String text = query.strip().toLowerCase(Locale.ROOT);
        visible = markers.stream().filter(marker -> stops.shows(marker.kind())).filter(this::inLayer).filter(marker -> text.isEmpty()
                || (name(marker) + " " + type(marker).getString()).toLowerCase(Locale.ROOT).contains(text)).toList();
        rowOffset = Math.min(rowOffset, Math.max(0, visible.size() - rows()));
    }

    private boolean inLayer(Marker marker) {
        return switch (layer) {
            case ALL -> true;
            case STATIONS -> marker.kind().stop();
            case TRAINS -> marker.kind() == Kind.TRAIN;
            case SIGNALS -> marker.kind() == Kind.SIGNAL;
            case CROSSINGS -> marker.kind() == Kind.BARRIER || marker.kind() == Kind.LIGHTS;
        };
    }

    private void fit() {
        if (rails.isEmpty() && visible.isEmpty()) {
            centerOnPlayer();
            scale = 1;
            return;
        }
        double minX = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (Segment rail : rails) {
            minX = Math.min(minX, Math.min(rail.fromX(), rail.toX()));
            maxX = Math.max(maxX, Math.max(rail.fromX(), rail.toX()));
            minZ = Math.min(minZ, Math.min(rail.fromZ(), rail.toZ()));
            maxZ = Math.max(maxZ, Math.max(rail.fromZ(), rail.toZ()));
        }
        for (Marker marker : visible) {
            minX = Math.min(minX, marker.pos().getX() + .5);
            maxX = Math.max(maxX, marker.pos().getX() + .5);
            minZ = Math.min(minZ, marker.pos().getZ() + .5);
            maxZ = Math.max(maxZ, marker.pos().getZ() + .5);
        }
        centerX = (minX + maxX) / 2;
        centerZ = (minZ + maxZ) / 2;
        scale = Math.clamp(Math.min((mapRight() - 52) / Math.max(12, maxX - minX),
                (mapBottom() - 90) / Math.max(12, maxZ - minZ)), .000001, 12);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        frameTrains.clear();
        if (minecraft.level != null) {
            for (Marker marker : visible) {
                marker.trainId().ifPresent(id -> frameTrains.put(id, CFRRailMapTrains.coaches(id, minecraft.level.dimension())));
            }
        }
        g.fillGradient(0, 0, width, height, 0xFF0D2034, 0xFF08131F);
        g.enableScissor(0, 0, mapRight(), mapBottom());
        drawGrid(g);
        var buffer = g.bufferSource().getBuffer(RenderType.gui());
        var pose = g.pose().last().pose();
        boolean detail = scale >= 2.8;
        double halfGauge = Math.min(5, scale * .36);
        drawTracks(buffer, pose, detail ? halfGauge * 2 + 3 : 3, 0, 0xFF09121E);
        if (detail) {
            drawTracks(buffer, pose, halfGauge * 2 + 1, 0, 0xFF273441);
            drawTracks(buffer, pose, 1, -halfGauge, 0xFFDDC4A8);
            drawTracks(buffer, pose, 1, halfGauge, 0xFFDDC4A8);
        } else {
            drawTracks(buffer, pose, 1.5, 0, 0xFFCAB09B);
        }
        if (selection != null) {
            selection.track().ifPresent(pos -> line(buffer, pose, x(selection), y(selection), screenX(pos.getX() + .5),
                    screenZ(pos.getZ() + .5), 1, 0, GOLD));
        }
        g.flush();
        Marker hover = onMap(mouseX, mouseY) ? nearest(mouseX, mouseY) : null;
        for (Marker marker : visible) {
            if (marker.kind() != Kind.TRAIN) {
                drawMarker(g, marker, marker.equals(selection) || marker.equals(hover));
            }
        }
        for (Marker marker : visible) {
            if (marker.kind() == Kind.TRAIN) {
                drawTrain(g, marker, marker.equals(selection) || marker.equals(hover));
            }
        }
        if (labels) {
            drawLabels(g);
        }
        drawPlayer(g);
        if (!loaded || rails.isEmpty() && markers.isEmpty()) {
            g.drawCenteredString(font, label(loaded ? "empty" : "loading"), mapRight() / 2, (TOP + mapBottom()) / 2, TEXT);
        }
        g.disableScissor();
        drawChrome(g);
        super.render(g, mouseX, mouseY, partialTick);
        if (hover != null) {
            Component title = Component.literal(name(hover));
            Component kind = type(hover);
            g.renderComponentTooltip(font, title.getString().equals(kind.getString()) ? List.of(title) : List.of(title, kind),
                    mouseX, mouseY);
        }
    }

    private void drawChrome(GuiGraphics g) {
        g.fillGradient(0, 0, width, 39, 0xE7050F1B, 0x00050F1B);
        g.fillGradient(0, height - 39, width, height, 0x00050F1B, 0xEE050F1B);
        g.fill(12, 14, 14, 35, GOLD);
        text(g, title, 21, 15, width - 175, TEXT);
        text(g, label("north_up"), 21, 27, width - 175, MUTED);
        int x = width - 22;
        g.vLine(x, zoomY() + 24, zoomY() + 57, BORDER);
        double progress = Math.clamp((Math.log(scale) - Math.log(.0125)) / Math.log(16 / .0125), 0, 1);
        int level = zoomY() + 56 - (int) Math.round(progress * 30);
        g.fill(x - 4, level, x + 5, level + 2, GOLD);
        if (legend) {
            drawLegend(g);
        }
        if (browsing) {
            drawSidebar(g);
        }
        if (selection != null) {
            drawDetails(g);
        }
    }

    private void drawPlayer(GuiGraphics g) {
        if (minecraft.player == null) {
            return;
        }
        int x = (int) Math.round(screenX(minecraft.player.getX()));
        int y = (int) Math.round(screenZ(minecraft.player.getZ()));
        if (!insideCanvas(x, y)) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(minecraft.player.getYRot() + 180));
        g.fill(-4, -2, 5, 5, 0xFF08131F);
        g.fill(-2, -6, 3, 4, 0xFF08131F);
        g.fill(0, -5, 1, -2, PLAYER);
        g.fill(-1, -3, 2, 3, PLAYER);
        g.fill(-3, -1, 4, 2, PLAYER);
        g.pose().popPose();
    }

    private void drawTracks(VertexConsumer buffer, org.joml.Matrix4f pose, double thickness, double offset, int color) {
        for (Segment rail : rails) {
            line(buffer, pose, screenX(rail.fromX()), screenZ(rail.fromZ()), screenX(rail.toX()), screenZ(rail.toZ()),
                    thickness, offset, color);
        }
    }

    private void drawLabels(GuiGraphics g) {
        List<LabelBox> occupied = new ArrayList<>();
        for (Marker marker : visible) {
            int x = x(marker), y = y(marker);
            if (insideCanvas(x, y)) {
                occupied.add(new LabelBox(x - 8, y - 8, x + 8, y + 9));
            }
        }
        for (Marker marker : visible) {
            boolean showName = marker.kind().stop() || marker.kind() == Kind.TRAIN && scale >= 1.5;
            if (!showName || marker.name().isBlank()) {
                continue;
            }
            int x = x(marker), y = y(marker);
            if (!onMap(x, y)) {
                continue;
            }
            String name = font.plainSubstrByWidth(marker.name(), 112);
            int labelWidth = font.width(name) + 6;
            for (LabelBox box : LabelBox.around(x, y, labelWidth)) {
                if (!onMap(box.left, box.top) || !onMap(box.right, box.bottom)
                        || occupied.stream().anyMatch(box::intersects)) {
                    continue;
                }
                occupied.add(box);
                g.fill(box.left, box.top, box.right, box.bottom, 0xE817252C);
                g.drawString(font, name, box.left + 3, box.top + 2, color(marker), false);
                break;
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    private void drawGrid(GuiGraphics g) {
        double spacing = 16 * scale;
        while (spacing < 50) {
            spacing *= 2;
        }
        for (double x = screenX(0) % spacing; x < mapRight(); x += spacing) {
            g.vLine((int) x, TOP, mapBottom(), 0x401D3A54);
        }
        for (double y = screenZ(0) % spacing; y < mapBottom(); y += spacing) {
            g.hLine(0, mapRight(), (int) y, 0x401D3A54);
        }
    }

    private void drawSidebar(GuiGraphics g) {
        int left = sidebar() + 8;
        int right = sidebarRight();
        int available = right - left - 8;
        CFRConfigurationScreen.panel(g, sidebar(), BROWSE_TOP, right - sidebar(), browseBottom() - BROWSE_TOP,
                BORDER, 0xFB132539, 0xFB0D1B2A);
        for (int i = 0; i < rows() && rowOffset + i < visible.size(); i++) {
            Marker marker = visible.get(rowOffset + i);
            int y = LIST_TOP + i * ROW;
            g.fill(left, y, right - 8, y + ROW - 2, marker.equals(selection) ? 0xFF534737 : 0xFF1E3042);
            icon(g, marker, left + 8, y + 7);
            text(g, Component.literal(name(marker)), left + 19, y + 4, available - 22, TEXT);
        }
        if (loaded && visible.isEmpty()) {
            text(g, label("no_results"), left, LIST_TOP + 4, available, MUTED);
        }
    }

    private void drawLegend(GuiGraphics g) {
        CFRConfigurationScreen.panel(g, MARGIN, BROWSE_TOP, 122, 88, BORDER, 0xFA16293D, 0xFA0C1928);
        text(g, label("legend"), MARGIN + 9, BROWSE_TOP + 8, 104, GOLD);
        legendRow(g, "player", PLAYER, BROWSE_TOP + 21);
        legendRow(g, "kind.train", GOLD, BROWSE_TOP + 31);
        legendRow(g, "signals", 0xFF69F59F, BROWSE_TOP + 41);
        legendRow(g, "legend.station", 0xFF80C6FA, BROWSE_TOP + 51);
        legendRow(g, "legend.sign", 0xFFEACD79, BROWSE_TOP + 61);
        legendRow(g, "crossings", 0xFFFF725B, BROWSE_TOP + 71);
    }

    private void legendRow(GuiGraphics g, String key, int color, int y) {
        g.fill(MARGIN + 10, y + 1, MARGIN + 15, y + 6, color);
        text(g, label(key), MARGIN + 22, y, 92, TEXT);
    }

    private void drawDetails(GuiGraphics g) {
        int x = MARGIN + 9, y = detailsY() + 8;
        int available = detailsWidth() - 18;
        CFRConfigurationScreen.panel(g, MARGIN, detailsY(), detailsWidth(), 68, BORDER, 0xFA15283C, 0xFA0C1927);
        text(g, Component.literal(name(selection)), x, y, available, GOLD);
        y += 11;
        if (!selection.name().isBlank()) {
            text(g, type(selection), x, y, available, MUTED);
            y += 11;
        }
        text(g, coordinates(BlockPos.containing(position(selection))), x, y, available, TEXT);
        y += 11;
        if (selection.status() != RailMapPayload.Status.OFF || selection.kind() == Kind.SIGNAL) {
            Component status = label("status." + CFRRailMapSymbols.aspectKey(selection));
            int color = selection.live() && selection.status() != RailMapPayload.Status.OFF ? color(selection) : MUTED;
            text(g, selection.live() ? status : label("last_known", status), x, y, available, color);
            y += 11;
        }
        if (selection.kind() == Kind.SIGNAL) {
            Component track = selection.track().map(pos -> label("track", coordinates(pos))).orElseGet(() -> label("unlinked"));
            text(g, track, x, y, available, MUTED);
        }
    }

    private void drawMarker(GuiGraphics g, Marker marker, boolean focused) {
        int x = x(marker), y = y(marker);
        if (x < 8 || x >= mapRight() || y < TOP || y >= mapBottom()) {
            return;
        }
        int color = color(marker);
        if (focused || scale >= 1.25 || marker.kind().stop()) {
            g.fill(x - 7, y - 7, x + 7, y + 7, focused ? GOLD : 0xD91B2730);
            if (focused) {
                g.fill(x - 6, y - 6, x + 6, y + 6, 0xFF1B2730);
            }
            icon(g, marker, x, y);
        } else {
            g.fill(x - 3, y - 3, x + 4, y + 4, 0xFF0F2128);
            g.fill(x - 1, y - 1, x + 2, y + 2, color);
        }
    }

    private void icon(GuiGraphics g, Marker marker, int x, int y) {
        int color = color(marker);
        if (marker.kind() == Kind.SIGNAL) {
            CFRRailMapSymbols.signal(g, marker, x, y);
        } else if (marker.kind().stop()) {
            CFRRailMapSymbols.stop(g, marker.kind(), x, y, color);
        } else if (marker.kind() == Kind.TRAIN) {
            g.fill(x - 5, y - 3, x + 5, y + 3, color);
            g.fill(x + 1, y - 2, x + 3, y, 0xFF172731);
        } else {
            g.hLine(x - 4, x + 4, y, color);
            g.vLine(x, y - 4, y + 4, color);
        }
    }

    private static int color(Marker marker) {
        if (!marker.live()) {
            return 0xFF85949A;
        }
        return switch (marker.kind()) {
            case SIGNAL -> CFRRailMapSymbols.aspect(marker);
            case STATION -> 0xFF80C6FA;
            case HALT, POINT_OF_STOP -> 0xFFEACD79;
            case STATION_BOARD -> 0xFFAACEE2;
            case TRAIN -> 0xFFF3C775;
            default -> switch (marker.status()) {
                case RED, WARNING, DOWN -> 0xFFFA6A59;
                case YELLOW, OPENING -> 0xFFF7D060;
                case GREEN, CLEAR -> 0xFF75DFA0;
                case OFF -> 0xFF85949A;
            };
        };
    }

    private void drawTrain(GuiGraphics g, Marker marker, boolean focused) {
        var coaches = coaches(marker);
        if (coaches.isEmpty()) {
            drawMarker(g, marker, focused);
            return;
        }
        int count = scale >= .85 ? coaches.size() : 1;
        for (int i = count - 1; i >= 0; i--) {
            var coach = coaches.get(i);
            Vec3 center = coach.center();
            double x = screenX(center.x), y = screenZ(center.z);
            var direction = coach.front().subtract(coach.rear());
            int halfLength = (int) Math.clamp(Math.ceil(Math.hypot(direction.x, direction.z) * scale / 2 + 2), 5, 96);
            if (x + halfLength < 8 || x - halfLength > mapRight() || y + halfLength < TOP || y - halfLength > mapBottom()) {
                continue;
            }
            var pose = g.pose();
            pose.pushPose();
            pose.translate(x, y, 0);
            pose.mulPose(Axis.ZP.rotation((float) Math.atan2(direction.z, direction.x)));
            int roof = coach.locomotive() ? GOLD : 0xFF83AABF;
            g.fill(-halfLength, -4, halfLength, 5, focused ? GOLD : 0xFF101A20);
            g.fill(-halfLength + 1, -3, halfLength - 1, 4, roof);
            g.fill(-halfLength + 2, 2, halfLength - 2, 3, coach.locomotive() ? 0xFFAD752B : 0xFF456579);
            if (coach.locomotive()) {
                g.fill(halfLength - 4, -2, halfLength - 2, 2, 0xFF2C3B41);
                g.fill(halfLength - 1, -1, halfLength, 2, 0xFFFFF7CF);
            }
            pose.popPose();
        }
    }

    private void line(VertexConsumer buffer, org.joml.Matrix4f pose, double x1, double y1, double x2, double y2,
            double thickness, double offset, int color) {
        double margin = thickness + Math.abs(offset);
        if (Math.max(x1, x2) < 8 - margin || Math.min(x1, x2) > mapRight() + margin
                || Math.max(y1, y2) < TOP - margin || Math.min(y1, y2) > mapBottom() + margin) {
            return;
        }
        double dx = x2 - x1, dy = y2 - y1;
        double length = Math.hypot(dx, dy);
        if (length == 0) {
            return;
        }
        double nx = -dy / length, ny = dx / length;
        double left = offset - thickness / 2, right = offset + thickness / 2;
        buffer.addVertex(pose, (float) (x1 + nx * left), (float) (y1 + ny * left), 0).setColor(color);
        buffer.addVertex(pose, (float) (x1 + nx * right), (float) (y1 + ny * right), 0).setColor(color);
        buffer.addVertex(pose, (float) (x2 + nx * right), (float) (y2 + ny * right), 0).setColor(color);
        buffer.addVertex(pose, (float) (x2 + nx * left), (float) (y2 + ny * left), 0).setColor(color);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0) {
            return false;
        }
        if (onMap(mouseX, mouseY)) {
            dragging = true;
            pressX = mouseX;
            pressY = mouseY;
            return true;
        }
        int row = (int) (mouseY - LIST_TOP) / ROW;
        int index = rowOffset + row;
        if (browsing && mouseX >= sidebar() && mouseX < sidebarRight()
                && mouseY >= LIST_TOP && row < rows() && index < visible.size()) {
            selection = visible.get(index);
            var pos = position(selection);
            centerX = pos.x;
            centerZ = pos.z;
            scale = Math.max(scale, 2);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (!dragging || button != 0) {
            return super.mouseDragged(mouseX, mouseY, button, dx, dy);
        }
        centerX -= dx / scale;
        centerZ -= dy / scale;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!dragging || button != 0) {
            return super.mouseReleased(mouseX, mouseY, button);
        }
        dragging = false;
        if (Math.hypot(mouseX - pressX, mouseY - pressY) < 3) {
            selection = nearest(mouseX, mouseY);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (onMap(mouseX, mouseY)) {
            zoom(mouseX, mouseY, vertical);
            return true;
        }
        if (browsing && mouseX >= sidebar() && mouseX < sidebarRight() && mouseY >= LIST_TOP && mouseY < browseBottom()) {
            rowOffset = Math.clamp(rowOffset - (int) Math.signum(vertical), 0, Math.max(0, visible.size() - rows()));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    private void zoom(double x, double y, double direction) {
        double next = Math.clamp(scale * Math.pow(1.25, direction), .000001, 16);
        centerX += (x - mapCenterX()) * (1 / scale - 1 / next);
        centerZ += (y - mapCenterY()) * (1 / scale - 1 / next);
        scale = next;
    }

    private Marker nearest(double mouseX, double mouseY) {
        Marker nearest = null;
        double distance = 9;
        for (Marker marker : visible) {
            double next = Math.hypot(x(marker) - mouseX, y(marker) - mouseY);
            if (next < distance) {
                nearest = marker;
                distance = next;
            }
        }
        return nearest;
    }

    private String name(Marker marker) {
        return marker.name().isBlank() ? type(marker).getString() : marker.name();
    }

    private static Component type(Marker marker) {
        return marker.kind() == Kind.SIGNAL ? Component.translatable("family.cfrsignals." + marker.family().getSerializedName())
                : label("kind." + marker.kind().name().toLowerCase(Locale.ROOT));
    }

    private void text(GuiGraphics g, Component text, int x, int y, int available, int color) {
        String label = text.getString();
        if (font.width(label) > available && available >= font.width("…")) {
            label = font.plainSubstrByWidth(label, available - font.width("…")) + "…";
        }
        g.drawString(font, label, x, y, color, false);
    }

    private int sidebar() { return sidebarRight() - Math.min(184, width / 2 - 5); }
    private int sidebarRight() { return width - 41; }
    private int browseBottom() { return toolbarY() - 10; }
    private int detailsY() { return toolbarY() - 76; }
    private int detailsWidth() { return browsing ? Math.min(178, sidebar() - MARGIN - 6) : 178; }
    private int toolbarY() { return height - 31; }
    private int zoomY() { return toolbarY() - 92; }
    private int mapRight() { return width; }
    private int mapBottom() { return height; }
    private int rows() { return Math.max(0, (browseBottom() - LIST_TOP - 6) / ROW); }
    private double mapCenterX() { return mapRight() / 2.0; }
    private double mapCenterY() { return (TOP + mapBottom()) / 2.0; }
    private double screenX(double x) { return mapCenterX() + (x - centerX) * scale; }
    private double screenZ(double z) { return mapCenterY() + (z - centerZ) * scale; }
    private List<CFRRailMapTrains.Coach> coaches(Marker marker) {
        return marker.trainId().map(frameTrains::get).orElse(List.of());
    }

    private Vec3 position(Marker marker) {
        var coaches = coaches(marker);
        return coaches.isEmpty() ? Vec3.atCenterOf(marker.pos()) : coaches.getFirst().center();
    }

    private int x(Marker marker) { return (int) Math.round(screenX(position(marker).x)); }
    private int y(Marker marker) { return (int) Math.round(screenZ(position(marker).z)); }
    private boolean insideCanvas(double x, double y) {
        return x >= 0 && x < mapRight() && y >= TOP && y < mapBottom();
    }

    private boolean onMap(double x, double y) {
        if (!insideCanvas(x, y) || y < 39 || y >= toolbarY()) {
            return false;
        }
        if (browsing && x >= sidebar() && x < sidebarRight() && y >= BROWSE_TOP && y < browseBottom()) {
            return false;
        }
        if (x >= width - 34 && y >= zoomY() && y < zoomY() + 83) {
            return false;
        }
        if (legend && x >= MARGIN && x < MARGIN + 122 && y >= BROWSE_TOP && y < BROWSE_TOP + 88) {
            return false;
        }
        return selection == null || x < MARGIN || x >= MARGIN + detailsWidth() || y < detailsY() || y >= detailsY() + 68;
    }

    private static Component coordinates(BlockPos pos) {
        return Component.literal(pos.toShortString());
    }

    private static Component label(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    private enum Layer { ALL, STATIONS, TRAINS, SIGNALS, CROSSINGS }

    private record LabelBox(int left, int top, int right, int bottom) {
        static List<LabelBox> around(int x, int y, int width) {
            int center = x - width / 2;
            return List.of(new LabelBox(x + 9, y - 6, x + 9 + width, y + 6),
                    new LabelBox(center, y - 22, center + width, y - 10),
                    new LabelBox(center, y + 10, center + width, y + 22),
                    new LabelBox(x - 9 - width, y - 6, x - 9, y + 6));
        }

        boolean intersects(LabelBox other) {
            return left < other.right && right > other.left && top < other.bottom && bottom > other.top;
        }
    }
}
