package ro.cfrsignals.railway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

final class CFRCrossingGroupsTest {
    @Test
    void groupRangeAndMembershipSurviveSavingAndRemovingPosts() {
        var groups = new CFRCrossingGroups();
        var first = new BlockPos(12, 0, 0);
        var middle = new BlockPos(20, 0, 0);
        var last = new BlockPos(29, 0, 0);
        groups.setRange(first, 72);
        assertTrue(groups.link(first, middle));
        assertTrue(groups.link(middle, last));
        assertEquals(72, groups.groupAt(last).range());
        groups.setRange(last, 36);
        var loaded = CFRCrossingGroups.load(groups.save(new CompoundTag(), null), null);
        assertEquals(List.of(first, middle, last), loaded.groupAt(first).posts());
        assertEquals(36, loaded.groupAt(middle).range());
        loaded.unlink(middle);
        assertEquals(List.of(first, last), loaded.groupAt(last).posts());
        assertEquals(36, loaded.groupAt(middle).range());
        loaded.remove(first);
        assertEquals(List.of(last), loaded.groupAt(last).posts());
        assertEquals(36, loaded.groupAt(last).range());
        assertEquals(48, loaded.groupAt(first).range());
    }

    @Test
    void addingAnotherPostChecksTheEntireGroupSpan() {
        var groups = new CFRCrossingGroups();
        var east = new BlockPos(31, 0, 0);
        assertTrue(groups.link(BlockPos.ZERO, east));
        assertFalse(groups.link(east, new BlockPos(40, 0, 0)));
        assertEquals(2, groups.groupAt(east).posts().size());
    }

    @Test
    void joinsTwoExistingPairsAndAppliesTheSourceRangeToAllFourPosts() {
        var groups = new CFRCrossingGroups();
        var west = new BlockPos(-15, -60, -36);
        var westOtherLane = west.south(9);
        var east = west.east(14);
        var eastOtherLane = east.south(9);
        groups.setRange(west, 32);
        groups.setRange(east, 64);
        assertTrue(groups.link(west, westOtherLane));
        assertTrue(groups.link(east, eastOtherLane));
        assertTrue(groups.link(west, east));
        assertEquals(4, groups.groupAt(west).posts().size());
        assertEquals(groups.groupAt(west), groups.groupAt(eastOtherLane));
        assertEquals(32, groups.groupAt(eastOtherLane).range());
        assertFalse(groups.link(east, westOtherLane));
    }

    @Test
    void mergingChecksMembersBeyondTheTwoClickedPosts() {
        var groups = new CFRCrossingGroups();
        var westInner = BlockPos.ZERO.east(12);
        var eastInner = BlockPos.ZERO.east(24);
        var eastOuter = BlockPos.ZERO.east(36);
        assertTrue(groups.link(BlockPos.ZERO, westInner));
        assertTrue(groups.link(eastInner, eastOuter));
        assertFalse(groups.link(westInner, eastInner));
        assertEquals(2, groups.groupAt(westInner).posts().size());
        assertEquals(2, groups.groupAt(eastOuter).posts().size());
    }
}
