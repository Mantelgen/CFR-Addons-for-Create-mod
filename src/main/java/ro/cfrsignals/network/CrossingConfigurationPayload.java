package ro.cfrsignals.network;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.config.CFRCrossingSettings;
import ro.cfrsignals.railway.CFRCrossingGroups;
import ro.cfrsignals.railway.CFRLevelCrossing;

public final class CrossingConfigurationPayload {
    public static final double COVERAGE_VIEW_DISTANCE =
            CFRCrossingGroups.MAX_RANGE * Math.sqrt(2) + CFRCrossingGroups.MAX_SPAN + 16;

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

    public record RequestCoverage(BlockPos pos) implements CustomPacketPayload {
        public static final Type<RequestCoverage> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "request_crossing_coverage"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestCoverage> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, RequestCoverage::pos, RequestCoverage::new
        );

        @Override
        public Type<RequestCoverage> type() {
            return TYPE;
        }
    }

    public record Coverage(BlockPos anchor, List<BlockPos> posts, List<BlockPos> rails, List<BlockPos> warningStarts)
            implements CustomPacketPayload {
        public static final Type<Coverage> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "crossing_coverage"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Coverage> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Coverage::anchor,
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(CFRCrossingGroups.MAX_POSTS)), Coverage::posts,
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(CFRLevelCrossing.MAX_COVERAGE_BLOCKS)), Coverage::rails,
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(CFRLevelCrossing.MAX_COVERAGE_BLOCKS)), Coverage::warningStarts,
                Coverage::new
        );

        @Override
        public Type<Coverage> type() {
            return TYPE;
        }
    }
}
