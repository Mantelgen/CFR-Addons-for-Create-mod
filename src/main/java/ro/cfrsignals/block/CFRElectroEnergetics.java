package ro.cfrsignals.block;

import com.george_vi.electroenergetics.content.railway_electrification.catenary.CatenaryConnection;
import com.george_vi.electroenergetics.content.railway_electrification.catenary.CatenaryHolderBlock;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import ro.cfrsignals.block.CFRCatenaryHolderMount.Move;

/** Loaded only for installed Electro Energetics holders. */
final class CFRElectroEnergetics {
    private CFRElectroEnergetics() {}

    static void useSingleWireHolder(ServerLevel level, BlockPos socket) {
        var state = level.getBlockState(socket);
        level.setBlockAndUpdate(socket, state.setValue(CatenaryHolderBlock.STYLE, CatenaryHolderBlock.Style.LOW));
    }

    static boolean moveHolders(ServerLevel level, List<Move> moves) {
        var network = InfrastructureSavedData.load(level);
        Map<BlockPos, BlockPos> positions = new HashMap<>();
        for (Move move : moves) {
            positions.put(move.from().pos(), move.to().pos());
        }
        var spans = network.getAllCatenaryConnections().stream()
                .filter(span -> positions.containsKey(span.pos1()) || positions.containsKey(span.pos2())).toList();
        for (var span : spans) {
            if (!level.isLoaded(span.pos1()) || !level.isLoaded(span.pos2())) {
                return false;
            }
        }
        // Create the destination nodes before touching the old network. A half-step can keep the same node.
        List<BlockPos> placed = new ArrayList<>(moves.size());
        for (Move move : moves) {
            BlockPos target = move.to().pos();
            if (!target.equals(move.from().pos())) {
                var state = move.holder().setValue(BlockStateProperties.WATERLOGGED, false);
                if (level.setBlockAndUpdate(target, state)) {
                    placed.add(target);
                }
                if (!(level.getBlockEntity(target) instanceof CFRCatenarySocket.Attachment)) {
                    placed.forEach(pos -> level.removeBlock(pos, false));
                    return false;
                }
            }
        }
        for (Move move : moves) {
            BlockPos target = move.to().pos();
            var attachment = (CFRCatenarySocket.Attachment) level.getBlockEntity(target);
            attachment.cfrsignals$setOffset(move.to().offset());
            if (!target.equals(move.from().pos())) {
                network.registerOrUpdateNodes(target, List.of(0));
                network.migrateConnections(new InWorldNode(0, move.from().pos()), new InWorldNode(0, target));
            }
        }
        // The addon migrates ordinary wires separately. Rebuild each catenary once, including both sides
        // of a shared holder, so its client visuals and server contact geometry use the new endpoints.
        for (var span : spans) {
            var old = network.wireSimulationState.getConnection(nodes(span));
            network.removeCatenary(span.pos1(), span.pos2());
            BlockPos first = positions.getOrDefault(span.pos1(), span.pos1());
            BlockPos second = positions.getOrDefault(span.pos2(), span.pos2());
            network.connectCatenary(first, second);
            var updated = network.wireSimulationState.getConnection(nodes(new CatenaryConnection(first, second)));
            if (old != null && updated != null) {
                updated.wireData.temperature = old.wireData.temperature;
            }
        }
        for (Move move : moves) {
            if (!move.from().pos().equals(move.to().pos())) {
                network.removeNodes(move.from().pos());
                level.removeBlock(move.from().pos(), false);
            }
        }
        network.setDirty();
        return true;
    }

    private static InWorldNodeConnection nodes(CatenaryConnection span) {
        return new InWorldNodeConnection(new InWorldNode(0, span.pos1()), new InWorldNode(0, span.pos2()));
    }
}
