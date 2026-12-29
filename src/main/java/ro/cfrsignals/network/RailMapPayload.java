package ro.cfrsignals.network;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.config.CFRSignalConfiguration.SignalFamily;

public final class RailMapPayload {
    public static final int PAGE_SIZE = 512;

    private RailMapPayload() {}

    public record Request(int id, boolean tracks) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "rail_map_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Request::id, ByteBufCodecs.BOOL, Request::tracks, Request::new);

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }

    public record Page(int id, boolean tracks, boolean last, List<Segment> rails, List<Marker> markers)
            implements CustomPacketPayload {
        public static final Type<Page> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "rail_map_page"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Page> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Page::id, ByteBufCodecs.BOOL, Page::tracks, ByteBufCodecs.BOOL, Page::last,
                Segment.STREAM_CODEC.apply(ByteBufCodecs.list(PAGE_SIZE)), Page::rails,
                Marker.STREAM_CODEC.apply(ByteBufCodecs.list(PAGE_SIZE)), Page::markers, Page::new);

        @Override
        public Type<Page> type() {
            return TYPE;
        }
    }

    public record Segment(double fromX, double fromZ, double toX, double toZ) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Segment> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Segment::fromX, ByteBufCodecs.DOUBLE, Segment::fromZ,
                ByteBufCodecs.DOUBLE, Segment::toX, ByteBufCodecs.DOUBLE, Segment::toZ, Segment::new);
    }

    public enum Kind {
        SIGNAL, STATION, TRAIN, BARRIER, LIGHTS, HALT, POINT_OF_STOP, STATION_BOARD;

        public boolean stop() {
            return this == STATION || this == HALT || this == POINT_OF_STOP || this == STATION_BOARD;
        }
    }

    public enum Status {
        OFF, RED, YELLOW, GREEN, CLEAR, WARNING, DOWN, OPENING
    }

    public record Marker(BlockPos pos, Kind kind, String name, SignalFamily family, Status status,
            Optional<BlockPos> track, boolean live, Optional<UUID> trainId) {
        public Marker(BlockPos pos, Kind kind, String name, SignalFamily family, Status status,
                Optional<BlockPos> track, boolean live) {
            this(pos, kind, name, family, status, track, live, Optional.empty());
        }

        private static final StreamCodec<RegistryFriendlyByteBuf, Marker> STREAM_CODEC = StreamCodec.of(
                (buf, marker) -> {
                    buf.writeBlockPos(marker.pos());
                    buf.writeEnum(marker.kind());
                    buf.writeUtf(marker.name(), 128);
                    buf.writeEnum(marker.family());
                    buf.writeEnum(marker.status());
                    buf.writeOptional(marker.track(), (out, pos) -> out.writeBlockPos(pos));
                    buf.writeBoolean(marker.live());
                    buf.writeOptional(marker.trainId(), (out, id) -> out.writeUUID(id));
                },
                buf -> new Marker(buf.readBlockPos(), buf.readEnum(Kind.class), buf.readUtf(128),
                        buf.readEnum(SignalFamily.class), buf.readEnum(Status.class),
                        buf.readOptional(in -> in.readBlockPos()), buf.readBoolean(),
                        buf.readOptional(in -> in.readUUID())));

        public Marker withLive(boolean live) {
            return new Marker(pos, kind, name, family, status, track, live, trainId);
        }
    }
}
