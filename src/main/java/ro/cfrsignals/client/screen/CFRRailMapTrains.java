package ro.cfrsignals.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.simibubi.create.compat.trainmap.TrainMapSync;
import com.simibubi.create.compat.trainmap.TrainMapSyncClient;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class CFRRailMapTrains {
    private CFRRailMapTrains() {}

    static List<Coach> coaches(UUID id, ResourceKey<Level> dimension) {
        var entry = TrainMapSyncClient.currentData.get(id);
        if (entry == null || entry.dimensions == null || entry.positions == null) {
            return List.of();
        }
        double progress = Math.clamp((AnimationTickHolder.getTicks() + AnimationTickHolder.getPartialTicks()
                - TrainMapSyncClient.lastPacket) / TrainMapSync.lightPacketInterval, 0, 1);
        int count = Math.min(entry.dimensions.size(), entry.positions.length / 6);
        List<Coach> coaches = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int index = entry.backwards ? count - 1 - i : i;
            if (!dimension.equals(entry.dimensions.get(index))) {
                continue;
            }
            // A carriage entering this dimension starts at its new position.
            double time = entry.prevDims != null && index < entry.prevDims.size() && dimension.equals(entry.prevDims.get(index))
                    ? progress : 1;
            coaches.add(new Coach(entry.getPosition(index, !entry.backwards, time),
                    entry.getPosition(index, entry.backwards, time), i == 0));
        }
        return coaches;
    }

    record Coach(Vec3 front, Vec3 rear, boolean locomotive) {
        Vec3 center() {
            return front.lerp(rear, .5);
        }
    }
}
