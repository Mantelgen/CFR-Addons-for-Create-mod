package ro.cfrsignals.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.Test;
import ro.cfrsignals.config.CFRSignalConfiguration.SignalFamily;
import ro.cfrsignals.network.RailMapPayload.Kind;
import ro.cfrsignals.network.RailMapPayload.Marker;
import ro.cfrsignals.network.RailMapPayload.Page;
import ro.cfrsignals.network.RailMapPayload.Segment;
import ro.cfrsignals.network.RailMapPayload.Status;

class RailMapPayloadTest {
    @Test
    void preservesSignalTypesTrackTargetsAndLastKnownAspects() {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
        try {
            var markers = Arrays.stream(SignalFamily.values()).map(family -> new Marker(
                    new BlockPos(-98 + family.ordinal(), 71, 873), Kind.SIGNAL, "X" + family.ordinal(), family,
                    Status.YELLOW, Optional.of(new BlockPos(-100, 64, 870)), false)).toList();
            var page = new Page(7, true, true, List.of(new Segment(-100.5, 870.125, -94.25, 870.5)), markers);
            Page.STREAM_CODEC.encode(buffer, page);
            assertEquals(page, Page.STREAM_CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    void preservesMarkerUpdatesWithoutRailGeometry() {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
        try {
            var marker = new Marker(BlockPos.ZERO, Kind.STATION, "București Nord", SignalFamily.TWO_LIGHT,
                    Status.OFF, Optional.empty(), true);
            var halt = new Marker(new BlockPos(10, 64, -15), Kind.POINT_OF_STOP, "Negreni Șes",
                    SignalFamily.TWO_LIGHT, Status.OFF, Optional.empty(), false);
            var train = new Marker(new BlockPos(13, 64, -15), Kind.TRAIN, "InterRegio 1832",
                    SignalFamily.TWO_LIGHT, Status.OFF, Optional.empty(), true,
                    Optional.of(UUID.fromString("6b088f30-ccaf-471a-9e88-73d7556913e7")));
            var page = new Page(8, false, false, List.of(), List.of(marker, halt, train));
            Page.STREAM_CODEC.encode(buffer, page);
            assertEquals(page, Page.STREAM_CODEC.decode(buffer));
        } finally {
            buffer.release();
        }
    }
}
