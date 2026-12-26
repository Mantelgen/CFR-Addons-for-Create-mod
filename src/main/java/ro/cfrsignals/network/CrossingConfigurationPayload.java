package ro.cfrsignals.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.config.CFRCrossingSettings;

public final class CrossingConfigurationPayload {
    private CrossingConfigurationPayload() {
    }

    public record Open(BlockPos pos, boolean barrier, CFRCrossingSettings settings,
            int range, int postCount) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "open_crossing_configuration"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Open> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Open::pos,
                ByteBufCodecs.BOOL, Open::barrier,
                CFRCrossingSettings.STREAM_CODEC, Open::settings,
                ByteBufCodecs.VAR_INT, Open::range,
                ByteBufCodecs.VAR_INT, Open::postCount,
                Open::new
        );

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    public record Apply(BlockPos pos, boolean barrier, CFRCrossingSettings settings, int range)
            implements CustomPacketPayload {
        public static final int UNCHANGED_RANGE = 0;
        public static final Type<Apply> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "apply_crossing_configuration"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Apply> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Apply::pos,
                ByteBufCodecs.BOOL, Apply::barrier,
                CFRCrossingSettings.STREAM_CODEC, Apply::settings,
                ByteBufCodecs.VAR_INT, Apply::range,
                Apply::new
        );

        @Override
        public Type<Apply> type() {
            return TYPE;
        }
    }

    public record Link(BlockPos pos, boolean unlink) implements CustomPacketPayload {
        public static final Type<Link> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "link_level_crossing"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Link> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Link::pos,
                ByteBufCodecs.BOOL, Link::unlink,
                Link::new
        );

        @Override
        public Type<Link> type() {
            return TYPE;
        }
    }
}
