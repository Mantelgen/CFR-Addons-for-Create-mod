package ro.cfrsignals.client.renderer;

import java.util.ArrayList;
import java.util.List;

import net.createmod.catnip.outliner.BlockClusterOutline;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import ro.cfrsignals.network.CrossingConfigurationPayload;

public final class CFRCrossingCoverage {
    private static final Object RAIL_OUTLINE = new Object();
    private static final Object WARNING_OUTLINE = new Object();
    private static final List<Object> POST_OUTLINES = new ArrayList<>();
    private static final int REFRESH_TICKS = 30;
    private static final int POST_COLOR = 0xA8DC63;
    private static final int RAIL_COLOR = 0x649FFF;
    private static final int WARNING_COLOR = 0xFFAB3D;
    private static ClientLevel dimension;
    private static BlockPos anchor;
    private static CrossingConfigurationPayload.Coverage shown;
    private static int untilRefresh;

    private CFRCrossingCoverage() {
    }

    public static boolean showing(BlockPos pos) {
        return pos.equals(anchor) || shown != null && shown.posts().contains(pos);
    }

    public static void toggle(BlockPos pos) {
        boolean hide = showing(pos);
        clear();
        if (!hide) {
            dimension = Minecraft.getInstance().level;
            anchor = pos;
            request();
        }
    }

    public static void tick(ClientTickEvent.Post event) {
        if (anchor == null) {
            return;
        }
        var client = Minecraft.getInstance();
        double maximum = CrossingConfigurationPayload.COVERAGE_VIEW_DISTANCE;
        if (client.level != dimension || client.player == null
                || client.player.distanceToSqr(Vec3.atCenterOf(anchor)) > maximum * maximum) {
            clear();
            return;
        }
        if (--untilRefresh <= 0) {
            request();
        }
        var outliner = Outliner.getInstance();
        outliner.keep(RAIL_OUTLINE);
        outliner.keep(WARNING_OUTLINE);
        POST_OUTLINES.forEach(outliner::keep);
    }

    private static void request() {
        untilRefresh = REFRESH_TICKS;
        PacketDistributor.sendToServer(new CrossingConfigurationPayload.RequestCoverage(anchor));
    }

    public static void show(CrossingConfigurationPayload.Coverage coverage) {
        if (!coverage.anchor().equals(anchor) || Minecraft.getInstance().level != dimension) {
            return;
        }
        if (coverage.posts().isEmpty()) {
            clear();
            return;
        }
        if (coverage.equals(shown)) {
            return;
        }
        boolean first = shown == null;
        removeOutlines();
        shown = coverage;
        var outliner = Outliner.getInstance();
        for (BlockPos post : coverage.posts()) {
            Object key = new Object();
            POST_OUTLINES.add(key);
            outliner.showAABB(key, new AABB(post).inflate(0.04))
                    .colored(POST_COLOR).lineWidth(0.045F).lightmap(LightTexture.FULL_BRIGHT).disableLineNormals();
        }
        if (!coverage.rails().isEmpty()) {
            outliner.showOutline(RAIL_OUTLINE, new BlockClusterOutline(coverage.rails()))
                    .colored(RAIL_COLOR).lineWidth(0.045F).lightmap(LightTexture.FULL_BRIGHT).disableLineNormals();
        }
        if (!coverage.warningStarts().isEmpty()) {
            outliner.showOutline(WARNING_OUTLINE, new BlockClusterOutline(coverage.warningStarts()))
                    .colored(WARNING_COLOR).lineWidth(0.085F).lightmap(LightTexture.FULL_BRIGHT).disableLineNormals();
        }
        var player = Minecraft.getInstance().player;
        if (first && player != null) {
            player.displayClientMessage(Component.translatable("crossing.cfrsignals.coverage_visible"), true);
        }
    }

    private static void clear() {
        removeOutlines();
        anchor = null;
        dimension = null;
        shown = null;
    }

    private static void removeOutlines() {
        var outliner = Outliner.getInstance();
        outliner.remove(RAIL_OUTLINE);
        outliner.remove(WARNING_OUTLINE);
        POST_OUTLINES.forEach(outliner::remove);
        POST_OUTLINES.clear();
    }
}
