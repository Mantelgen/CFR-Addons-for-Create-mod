package ro.cfrsignals.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.block.CFRTracksideSignBlock.Kind;
import ro.cfrsignals.config.TracksideInscription;

public final class TracksideSignPayload {
    private static final StreamCodec<RegistryFriendlyByteBuf, TracksideInscription> INSCRIPTION = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(Kind.MAX_TEXT), TracksideInscription::first,
            ByteBufCodecs.stringUtf8(Kind.MAX_TEXT), TracksideInscription::second,
            TracksideInscription::new);

    private TracksideSignPayload() {}

    public record RequestOpen(BlockPos pos) implements CustomPacketPayload {
        public static final Type<RequestOpen> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "request_trackside_sign"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestOpen> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, RequestOpen::pos, RequestOpen::new);

        @Override
        public Type<RequestOpen> type() {
            return TYPE;
        }
    }

    public record Open(BlockPos pos, TracksideInscription inscription) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "open_trackside_sign"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Open> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Open::pos, INSCRIPTION, Open::inscription, Open::new);

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    public record Apply(BlockPos pos, TracksideInscription inscription) implements CustomPacketPayload {
        public static final Type<Apply> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CFRSignals.MOD_ID, "apply_trackside_sign"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Apply> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Apply::pos, INSCRIPTION, Apply::inscription, Apply::new);

        @Override
        public Type<Apply> type() {
            return TYPE;
        }
    }
}
