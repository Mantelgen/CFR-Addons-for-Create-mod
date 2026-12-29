package ro.cfrsignals.client.model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

class PonderTrackClearanceTest {
    @Test
    void tracksideEquipmentLeavesTwoClearBlocksFromTheRail() throws IOException {
        var root = Path.of("src/main/resources/assets/cfrsignals/ponder");
        for (String scene : List.of("build_signal", "level_crossing", "level_crossing_groups", "crossing_approach_signs",
                "trackside_signs", "catenary_cantilever", "catenary_gantry", "catenary_wiring", "station_speaker")) {
            var nbt = NbtIo.readCompressed(root.resolve(scene + ".nbt"), NbtAccounter.unlimitedHeap());
            var palette = nbt.getList("palette", Tag.TAG_COMPOUND);
            var blocks = nbt.getList("blocks", Tag.TAG_COMPOUND);
            var rails = new ArrayList<BlockPos>();
            var equipment = new ArrayList<BlockPos>();
            for (int i = 0; i < blocks.size(); i++) {
                var block = blocks.getCompound(i);
                var name = palette.getCompound(block.getInt("state")).getString("Name");
                var coordinates = block.getList("pos", Tag.TAG_INT);
                var pos = new BlockPos(coordinates.getInt(0), coordinates.getInt(1), coordinates.getInt(2));
                if (name.equals("create:track")) {
                    rails.add(pos);
                } else if (name.startsWith("cfrsignals:") && !name.equals("cfrsignals:catenary_gantry_beam")
                        && !name.equals("cfrsignals:catenary_gantry_hanger")) {
                    equipment.add(pos);
                }
            }
            assertFalse(rails.isEmpty(), scene);
            assertFalse(equipment.isEmpty(), scene);
            for (BlockPos pos : equipment) {
                assertTrue(rails.stream().allMatch(rail -> Math.abs(pos.getX() - rail.getX())
                                + Math.abs(pos.getZ() - rail.getZ()) >= 3),
                        () -> scene + " equipment enters the rail clearance at " + pos.toShortString());
            }
        }
    }
}
