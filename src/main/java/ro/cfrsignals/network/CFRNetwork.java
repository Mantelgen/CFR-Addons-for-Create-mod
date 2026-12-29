package ro.cfrsignals.network;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.simibubi.create.AllBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import ro.cfrsignals.blockentity.CFRSignalBlockEntity;
import ro.cfrsignals.blockentity.CFRLevelCrossingBlockEntity;
import ro.cfrsignals.blockentity.CFRTracksideSignBlockEntity;
import ro.cfrsignals.blockentity.CFRStationSpeakerBlockEntity;
import ro.cfrsignals.block.CFRLevelCrossingBlock;
import ro.cfrsignals.block.CFRTracksideSignBlock;
import ro.cfrsignals.client.CFRClientPayloadHandler;
import ro.cfrsignals.config.CFRSignalConfiguration.SignalFamily;
import ro.cfrsignals.config.AuxiliaryIndicator;
import ro.cfrsignals.config.IdentificationPlatePosition;
import ro.cfrsignals.config.SignalFacing;
import ro.cfrsignals.config.SignalFinish;
import ro.cfrsignals.config.SignalHeadAlignment;
import ro.cfrsignals.config.SignalMount;
import ro.cfrsignals.config.TracksideInscription;
import ro.cfrsignals.railway.CFRCrossingGroups;
import ro.cfrsignals.railway.CFRRailMap;
import ro.cfrsignals.railway.CFRSpeakerNetwork;
import ro.cfrsignals.registry.CFRItems;

public final class CFRNetwork {
    public static final String VERSION = "21";
    private static final double MAX_CONFIGURATION_DISTANCE_SQUARED = 64.0D;
    private static final int LINK_SELECTION_TICKS = 20 * 60;
    private static final Map<ServerPlayer, LinkSelection> LINK_SELECTIONS = new WeakHashMap<>();
    private static final Map<ServerPlayer, LinkSelection> SPEAKER_LINK_SELECTIONS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_COVERAGE_REQUEST = new WeakHashMap<>();

    private CFRNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(VERSION)
                .playToServer(RailMapPayload.Request.TYPE, RailMapPayload.Request.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (context.player() instanceof ServerPlayer player) {
                                CFRRailMap.send(player, payload);
                            }
                        }))
                .playToClient(RailMapPayload.Page.TYPE, RailMapPayload.Page.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> CFRClientPayloadHandler.railMap(payload)))
                .playToServer(StationSpeakerPayload.Apply.TYPE, StationSpeakerPayload.Apply.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (context.player() instanceof ServerPlayer player) {
                                applyStationSpeaker(player, payload);
                            }
                        }))
                .playToClient(StationSpeakerPayload.Open.TYPE, StationSpeakerPayload.Open.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> CFRClientPayloadHandler.openStationSpeaker(payload)))
                .playToServer(StationSpeakerPayload.Link.TYPE, StationSpeakerPayload.Link.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (context.player() instanceof ServerPlayer player) {
                                selectSpeakerLink(player, payload);
                            }
                        }))
                .playToServer(
                        ApplySignalConfigurationPayload.TYPE,
                        ApplySignalConfigurationPayload.STREAM_CODEC,
                        CFRNetwork::handleApplyConfiguration
                )
                .playToServer(CrossingConfigurationPayload.Apply.TYPE, CrossingConfigurationPayload.Apply.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (context.player() instanceof ServerPlayer player) {
                                applyCrossingConfiguration(player, payload);
                            }
                        }))
                .playToServer(CrossingConfigurationPayload.Link.TYPE, CrossingConfigurationPayload.Link.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (context.player() instanceof ServerPlayer player) {
                                selectCrossingLink(player, payload);
                            }
                        }))
                .playToServer(CrossingConfigurationPayload.RequestCoverage.TYPE,
                        CrossingConfigurationPayload.RequestCoverage.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (context.player() instanceof ServerPlayer player) {
                                sendCoverage(player, payload.pos());
                            }
                        }))
                .playToServer(TracksideSignPayload.RequestOpen.TYPE, TracksideSignPayload.RequestOpen.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (context.player() instanceof ServerPlayer player && !player.isShiftKeyDown()
                                    && player.getMainHandItem().isEmpty() && canEditTracksideSign(player, payload.pos())
                                    && payload.pos().equals(CFRTracksideSignBlock.pickFreestandingBoard(player))
                                    && player.serverLevel().getBlockEntity(payload.pos()) instanceof CFRTracksideSignBlockEntity sign) {
                                openTracksideSign(player, sign);
                            }
                        }))
                .playToServer(TracksideSignPayload.Apply.TYPE, TracksideSignPayload.Apply.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (context.player() instanceof ServerPlayer player) {
                                applyTracksideSign(player, payload);
                            }
                        }))
                // Both sides must know the clientbound payloads, or players cannot join a dedicated server.
                // Keep these as lambdas: a method reference would load the client handler on the server.
                .playToClient(OpenSignalConfigurationPayload.TYPE, OpenSignalConfigurationPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(
                                () -> CFRClientPayloadHandler.openSignalConfiguration(payload)))
                .playToClient(CrossingConfigurationPayload.Open.TYPE, CrossingConfigurationPayload.Open.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(
                                () -> CFRClientPayloadHandler.openCrossingConfiguration(payload)))
                .playToClient(CrossingConfigurationPayload.Coverage.TYPE,
                        CrossingConfigurationPayload.Coverage.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(
                                () -> CFRClientPayloadHandler.showCrossingCoverage(payload)))
                .playToClient(TracksideSignPayload.Open.TYPE, TracksideSignPayload.Open.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(
                                () -> CFRClientPayloadHandler.openTracksideSign(payload)));
    }

    public static void openTracksideSign(ServerPlayer player, CFRTracksideSignBlockEntity sign) {
        if (canEditTracksideSign(player, sign.getBlockPos())) {
            PacketDistributor.sendToPlayer(player, new TracksideSignPayload.Open(sign.getBlockPos(), sign.inscription()));
        }
    }

    public static void openStationSpeaker(ServerPlayer player, CFRStationSpeakerBlockEntity speaker) {
        BlockPos pos = speaker.getBlockPos();
        if (!canEditStationSpeaker(player, pos)) {
            return;
        }
        var level = player.serverLevel();
        var network = CFRSpeakerNetwork.get(level);
        var selection = SPEAKER_LINK_SELECTIONS.remove(player);
        if (selection != null && selection.source.dimension().equals(level.dimension())
                && level.getGameTime() <= selection.expiresAt) {
            BlockPos source = selection.source.pos();
            if (source.equals(pos)) {
                speakerMessage(player, "link_cancelled");
            } else if (network.members(pos).contains(source)) {
                speakerMessage(player, "already_linked");
            } else if (level.isLoaded(source) && level.getBlockEntity(source) instanceof CFRStationSpeakerBlockEntity
                    && canEditSpeakers(player, network.members(source)) && canEditSpeakers(player, network.members(pos))
                    && network.link(source, pos)) {
                speakerMessage(player, "linked", network.members(pos).size());
            } else {
                speakerMessage(player, "link_failed", CFRSpeakerNetwork.LINK_REACH, CFRSpeakerNetwork.MAX_SPEAKERS);
            }
            return;
        }
        PacketDistributor.sendToPlayer(player, new StationSpeakerPayload.Open(pos, speaker.settings(),
                speaker.nearbyStations(level), network.members(pos).size()));
    }

    private static void selectSpeakerLink(ServerPlayer player, StationSpeakerPayload.Link payload) {
        var pos = payload.pos();
        var level = player.serverLevel();
        if (!canEditStationSpeaker(player, pos) || !(level.getBlockEntity(pos) instanceof CFRStationSpeakerBlockEntity)) {
            return;
        }
        var network = CFRSpeakerNetwork.get(level);
        if (payload.unlink()) {
            SPEAKER_LINK_SELECTIONS.remove(player);
            network.unlink(pos);
            speakerMessage(player, "unlinked_speaker");
        } else if (canEditSpeakers(player, network.members(pos))) {
            SPEAKER_LINK_SELECTIONS.put(player,
                    new LinkSelection(GlobalPos.of(level.dimension(), pos), level.getGameTime() + LINK_SELECTION_TICKS));
            speakerMessage(player, "select_speaker");
        }
    }

    private static boolean canEditSpeakers(ServerPlayer player, List<BlockPos> speakers) {
        return speakers.stream().allMatch(pos -> player.serverLevel().mayInteract(player, pos));
    }

    private static void speakerMessage(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("station_speaker.cfrsignals." + key, args), true);
    }

    private static void applyStationSpeaker(ServerPlayer player, StationSpeakerPayload.Apply payload) {
        var level = player.serverLevel();
        if (canEditStationSpeaker(player, payload.pos())
                && level.getBlockEntity(payload.pos()) instanceof CFRStationSpeakerBlockEntity speaker
                && !speaker.configure(level, payload.settings())) {
            player.displayClientMessage(Component.translatable("station_speaker.cfrsignals.invalid_link"), true);
        }
    }

    private static boolean canEditStationSpeaker(ServerPlayer player, BlockPos pos) {
        return canEditTracksideSign(player, pos)
                && (player.getMainHandItem().is(AllBlocks.CLIPBOARD.asItem()) || player.getOffhandItem().is(AllBlocks.CLIPBOARD.asItem()));
    }

    private static void applyTracksideSign(ServerPlayer player, TracksideSignPayload.Apply payload) {
        BlockPos pos = payload.pos();
        var level = player.serverLevel();
        if (!canEditTracksideSign(player, pos) || !(level.getBlockEntity(pos) instanceof CFRTracksideSignBlockEntity sign)) {
            return;
        }
        TracksideInscription.parse(sign.kind(), payload.inscription().first(), payload.inscription().second())
                .ifPresent(value -> {
                    if (!sign.kind().board()) {
                        sign.setInscription(value);
                        return;
                    }
                    var previous = sign.inscription();
                    player.getTextFilter().processStreamMessage(value.first()).whenCompleteAsync((text, failure) -> {
                        if (player.isRemoved() || player.serverLevel() != level || !canEditTracksideSign(player, pos)
                                || level.getBlockEntity(pos) != sign || sign.inscription() != previous) {
                            return;
                        }
                        if (failure != null || text.isFiltered()) {
                            player.displayClientMessage(Component.translatable("screen.cfrsignals.trackside.rejected"), true);
                        } else {
                            sign.setInscription(value);
                        }
                    }, level.getServer());
                });
    }

    private static boolean canEditTracksideSign(ServerPlayer player, BlockPos pos) {
        return player.mayBuild() && !player.isSpectator()
                && player.distanceToSqr(Vec3.atCenterOf(pos)) <= MAX_CONFIGURATION_DISTANCE_SQUARED
                && player.serverLevel().isLoaded(pos) && player.serverLevel().mayInteract(player, pos);
    }

    private static void sendCoverage(ServerPlayer player, BlockPos pos) {
        double maximum = CrossingConfigurationPayload.COVERAGE_VIEW_DISTANCE;
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) > maximum * maximum) {
            return;
        }
        var level = player.serverLevel();
        int tick = level.getServer().getTickCount();
        Integer previous = LAST_COVERAGE_REQUEST.get(player);
        if (previous != null && tick - previous < 10) {
            return;
        }
        LAST_COVERAGE_REQUEST.put(player, tick);
        if (!level.isLoaded(pos)) {
            return;
        }
        if (level.getBlockEntity(pos) instanceof CFRLevelCrossingBlockEntity crossing) {
            var group = crossing.crossingGroup(level);
            var coverage = crossing.trackCoverage(level, group);
            PacketDistributor.sendToPlayer(player, new CrossingConfigurationPayload.Coverage(
                    pos, group.posts(), coverage.rails(), coverage.warningStarts()));
        } else {
            PacketDistributor.sendToPlayer(player,
                    new CrossingConfigurationPayload.Coverage(pos, List.of(), List.of(), List.of()));
        }
    }

    public static void openCrossingConfiguration(ServerPlayer player, CFRLevelCrossingBlockEntity crossing) {
        BlockPos pos = crossing.getBlockPos();
        if (!canConfigure(player, pos)) {
            return;
        }
        LinkSelection selection = LINK_SELECTIONS.remove(player);
        var level = player.serverLevel();
        var group = crossing.crossingGroup(level);
        if (selection != null && selection.source.dimension().equals(level.dimension())
                && level.getGameTime() <= selection.expiresAt) {
            BlockPos source = selection.source.pos();
            if (source.equals(pos)) {
                crossingMessage(player, "link_cancelled");
            } else if (group.posts().contains(source)) {
                crossingMessage(player, "already_linked");
            } else if (level.isLoaded(source) && level.getBlockEntity(source) instanceof CFRLevelCrossingBlockEntity first
                    && canEditGroup(player, first.crossingGroup(level)) && canEditGroup(player, group)
                    && CFRCrossingGroups.get(level).link(source, pos)) {
                crossingMessage(player, "linked", CFRCrossingGroups.get(level).groupAt(source).posts().size());
            } else {
                crossingMessage(player, "link_failed", CFRCrossingGroups.MAX_SPAN, CFRCrossingGroups.MAX_POSTS);
            }
            return;
        }
        PacketDistributor.sendToPlayer(player, new CrossingConfigurationPayload.Open(pos,
                crossing.getBlockState().getValue(CFRLevelCrossingBlock.BARRIER), crossing.settings(),
                group.range(), group.posts().size()));
    }

    private static void applyCrossingConfiguration(ServerPlayer player, CrossingConfigurationPayload.Apply payload) {
        boolean changeRange = payload.range() != CrossingConfigurationPayload.Apply.UNCHANGED_RANGE;
        if (!canConfigure(player, payload.pos())
                || !(player.level().getBlockEntity(payload.pos()) instanceof CFRLevelCrossingBlockEntity crossing)
                || changeRange && (payload.range() < CFRCrossingGroups.MIN_RANGE || payload.range() > CFRCrossingGroups.MAX_RANGE)) {
            return;
        }
        var level = player.serverLevel();
        if (changeRange && canEditGroup(player, crossing.crossingGroup(level))) {
            CFRCrossingGroups.get(level).setRange(payload.pos(), payload.range());
        }
        crossing.configure(payload.barrier(), payload.settings());
    }

    private static void selectCrossingLink(ServerPlayer player, CrossingConfigurationPayload.Link payload) {
        BlockPos pos = payload.pos();
        if (!canConfigure(player, pos)
                || !(player.level().getBlockEntity(pos) instanceof CFRLevelCrossingBlockEntity crossing)) {
            return;
        }
        var group = crossing.crossingGroup(player.serverLevel());
        if (!canEditGroup(player, group)) {
            return;
        }
        if (payload.unlink()) {
            LINK_SELECTIONS.remove(player);
            CFRCrossingGroups.get(player.serverLevel()).unlink(pos);
            crossingMessage(player, "unlinked_post");
        } else {
            var source = GlobalPos.of(player.level().dimension(), pos);
            LINK_SELECTIONS.put(player, new LinkSelection(source, player.level().getGameTime() + LINK_SELECTION_TICKS));
            crossingMessage(player, "select_post", CFRCrossingGroups.MAX_SPAN);
        }
    }

    private static void crossingMessage(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("crossing.cfrsignals." + key, args), true);
    }

    private record LinkSelection(GlobalPos source, long expiresAt) {}

    private static boolean canEditGroup(ServerPlayer player, CFRCrossingGroups.Group group) {
        return group.posts().stream().allMatch(pos -> player.level().mayInteract(player, pos));
    }

    private static boolean canConfigure(ServerPlayer player, BlockPos pos) {
        return player.mayBuild() && player.level().isLoaded(pos) && player.level().mayInteract(player, pos)
                && (CFRItems.isSignalConfigurationTool(player.getMainHandItem())
                        || CFRItems.isSignalConfigurationTool(player.getOffhandItem()))
                && player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D)
                        <= MAX_CONFIGURATION_DISTANCE_SQUARED;
    }

    public static void openConfiguration(ServerPlayer player, CFRSignalBlockEntity blockEntity) {
        PacketDistributor.sendToPlayer(
                player,
                new OpenSignalConfigurationPayload(blockEntity.getBlockPos(), blockEntity.getConfiguration())
        );
    }

    private static void handleApplyConfiguration(
            ApplySignalConfigurationPayload payload,
            net.neoforged.neoforge.network.handling.IPayloadContext context
    ) {
        context.enqueueWork(() -> applyConfiguration(payload, context.player()));
    }

    static boolean applyConfiguration(ApplySignalConfigurationPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)
                || !payload.hasValidValues()
                || !serverPlayer.mayBuild()
                || !serverPlayer.level().mayInteract(serverPlayer, payload.position())
                || (!CFRItems.isSignalConfigurationTool(serverPlayer.getMainHandItem())
                && !CFRItems.isSignalConfigurationTool(serverPlayer.getOffhandItem()))
                || serverPlayer.distanceToSqr(
                        payload.position().getX() + 0.5D,
                        payload.position().getY() + 0.5D,
                        payload.position().getZ() + 0.5D
                ) > MAX_CONFIGURATION_DISTANCE_SQUARED
                || !serverPlayer.level().isLoaded(payload.position())
                || !(serverPlayer.level().getBlockEntity(payload.position()) instanceof CFRSignalBlockEntity blockEntity)) {
            return false;
        }

        var current = blockEntity.getConfiguration();
        blockEntity.setConfiguration(current.withEditorSettings(
                SignalFamily.fromNetworkId(payload.familyId()),
                payload.ladderEnabled(),
                payload.electricalBoxEnabled(),
                payload.identificationPlateEnabled(),
                payload.identificationText(),
                SignalHeadAlignment.fromNetworkId(payload.headAlignmentId()),
                IdentificationPlatePosition.fromNetworkId(payload.identificationPlatePositionId()),
                SignalMount.fromNetworkId(payload.mountId()),
                SignalFinish.fromNetworkId(payload.finishId()),
                AuxiliaryIndicator.fromNetworkId(payload.auxiliaryIndicatorId()),
                payload.cantileverSignalCount()
        ).withFacing(SignalFacing.fromNetworkId(payload.facingId())));
        serverPlayer.displayClientMessage(Component.translatable("message.cfrsignals.configuration_saved"), true);
        return true;
    }
}
