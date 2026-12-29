package ro.cfrsignals.client.renderer;

import com.george_vi.electroenergetics.client.WireRenderer;
import com.george_vi.electroenergetics.content.railway_electrification.catenary.CatenaryHolderBlock;
import net.minecraft.world.level.Level;
import ro.cfrsignals.block.CFRCatenarySocket;

/** Only loaded for an Electro Energetics holder at a CFR socket. */
final class ElectroEnergeticsWires {
    private ElectroEnergeticsWires() {
    }

    static boolean connected(Level level, CFRCatenarySocket socket) {
        var state = level.getBlockState(socket.pos());
        if (!(state.getBlock() instanceof CatenaryHolderBlock) || state.getValue(CatenaryHolderBlock.STYLE).isLow()
                || !socket.offset().equals(CFRCatenarySocket.offsetAt(level, socket.pos()))) {
            return false;
        }
        for (var span : WireRenderer.CATENARY) {
            if (span.isAny(socket.pos())) {
                return true;
            }
        }
        return false;
    }
}
