package ro.cfrsignals.network;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.railway.CFRStationAnnouncements.Mode;

public final class StationSpeakerPayload {
    public static final int MAX_STATIONS = 32;

    private StationSpeakerPayload() {}

    public record Settings(Optional<UUID> station, Mode mode) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Settings> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional), Settings::station,
                ByteBufCodecs.idMapper(id -> Mode.values()[id], Mode::ordinal), Settings::mode, Settings::new);
    }

    public record Option(UUID id, BlockPos pos, String name) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Option> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Option::id, BlockPos.STREAM_CODEC, Option::pos,
                ByteBufCodecs.stringUtf8(128), Option::name, Option::new);
    }

    public record Open(BlockPos pos, Settings settings, List<Option> stations, int speakers) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "open_station_speaker"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Open> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Open::pos, Settings.STREAM_CODEC, Open::settings,
                Option.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_STATIONS)), Open::stations,
                ByteBufCodecs.VAR_INT, Open::speakers, Open::new);

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    public record Apply(BlockPos pos, Settings settings) implements CustomPacketPayload {
        public static final Type<Apply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "apply_station_speaker"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Apply> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Apply::pos, Settings.STREAM_CODEC, Apply::settings, Apply::new);

        @Override
        public Type<Apply> type() {
            return TYPE;
        }
    }

    public record Link(BlockPos pos, boolean unlink) implements CustomPacketPayload {
        public static final Type<Link> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "link_station_speaker"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Link> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Link::pos, ByteBufCodecs.BOOL, Link::unlink, Link::new);

        @Override
        public Type<Link> type() {
            return TYPE;
        }
    }
}
