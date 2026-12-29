package ro.cfrsignals.railway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import ro.cfrsignals.block.CFRStationSpeakerBlock.Station;

class CFRSpeakerQueueTest {
    private static final double RANGE = 48;
    private static final BlockPos FIRST = BlockPos.ZERO;
    private static final BlockPos SECOND = FIRST.east(60);
    private static final BlockPos DISTANT = FIRST.east(250);

    @Test
    void duplicateReportsFromLinkedSpeakersProduceOneChimeAndDistinctTrainsWait() {
        var queue = new CFRSpeakerQueue();
        var group = List.of(FIRST, SECOND);
        Function<BlockPos, List<BlockPos>> members = pos -> group;
        UUID station = UUID.randomUUID(), train = UUID.randomUUID();
        var arrival = new CFRSpeakerQueue.Event(station, train, true);
        var anotherArrival = new CFRSpeakerQueue.Event(station, UUID.randomUUID(), true);
        queue.enqueue(FIRST, Station.CRAI_NOU, arrival, 10, members);
        queue.enqueue(SECOND, Station.GLASUL_ROTILOR, arrival, 13, members);
        queue.enqueue(SECOND, Station.HORA_UNIRII, anotherArrival, 13, members);

        assertEquals(List.of(new CFRSpeakerQueue.Playback(group, Station.CRAI_NOU)), queue.advance(14, RANGE, members));
        long end = 14 + Station.CRAI_NOU.clipDurationTicks();
        assertTrue(queue.advance(end - 1, RANGE, members).isEmpty());
        assertEquals(List.of(new CFRSpeakerQueue.Playback(group, Station.HORA_UNIRII)), queue.advance(end, RANGE, members));
    }

    @Test
    void overlappingIndependentSpeakersWaitWhileDistantSitesCanPlay() {
        var queue = new CFRSpeakerQueue();
        queue.enqueue(FIRST, Station.GLASUL_ROTILOR, null, 0, List::of);
        queue.enqueue(SECOND, Station.HORA_UNIRII, null, 0, List::of);
        queue.enqueue(DISTANT, Station.CRAI_NOU, null, 0, List::of);
        assertEquals(List.of(new CFRSpeakerQueue.Playback(List.of(FIRST), Station.GLASUL_ROTILOR),
                new CFRSpeakerQueue.Playback(List.of(DISTANT), Station.CRAI_NOU)), queue.advance(0, RANGE, List::of));
        assertEquals(List.of(new CFRSpeakerQueue.Playback(List.of(SECOND), Station.HORA_UNIRII)),
                queue.advance(Station.GLASUL_ROTILOR.clipDurationTicks(), RANGE, List::of));
    }

    @Test
    void groupPersistsAndEachListenerGetsTheNearestSpeaker() {
        var network = new CFRSpeakerNetwork();
        assertTrue(network.link(FIRST, SECOND));
        var third = SECOND.east(60);
        assertTrue(network.link(SECOND, third));
        var saved = network.save(new CompoundTag(), RegistryAccess.EMPTY);
        var restored = CFRSpeakerNetwork.load(saved, RegistryAccess.EMPTY);
        var speakers = restored.members(FIRST);
        assertEquals(List.of(FIRST, SECOND, third), speakers);
        assertEquals(SECOND, CFRSpeakerNetwork.nearestSpeaker(speakers, new Vec3(59, .5, .5), RANGE));
        assertEquals(third, CFRSpeakerNetwork.nearestSpeaker(speakers, new Vec3(155, .5, .5), RANGE));
        assertNull(CFRSpeakerNetwork.nearestSpeaker(speakers, new Vec3(200, .5, .5), RANGE));
        restored.unlink(SECOND);
        assertEquals(List.of(FIRST, third), restored.members(third));
        assertEquals(List.of(SECOND), restored.members(SECOND));
    }
}
