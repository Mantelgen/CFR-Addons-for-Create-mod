package ro.cfrsignals.blockentity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import ro.cfrsignals.block.CFRCatenaryBlock;
import ro.cfrsignals.block.CFRCatenarySocket;
import ro.cfrsignals.registry.CFRBlockEntities;

public final class CFRCantileverBlockEntity extends BlockEntity {
    public static final int MAX_SPAN = 64;

    public enum Arm {
        MAIN, OPPOSITE, UPPER;

        public boolean supportedBy(BlockState state) {
            return this != OPPOSITE || state.hasProperty(CFRCatenaryBlock.OPPOSITE_REACH);
        }
    }

    public record Link(Arm arm, BlockPos other, Arm remote) {
        public Link reverse(BlockPos origin) {
            return new Link(remote, origin, arm);
        }
    }

    private final List<Link> links = new ArrayList<>();

    public CFRCantileverBlockEntity(BlockPos pos, BlockState state) {
        super(CFRBlockEntities.CANTILEVER.get(), pos, state);
    }

    public List<Link> links() {
        return links;
    }

    public Vec3 endpoint(Arm arm) {
        var socket = arm == Arm.UPPER
                ? CFRCatenarySocket.forAuxiliaryArm(worldPosition, getBlockState())
                : CFRCatenarySocket.forArm(worldPosition, getBlockState(), arm == Arm.OPPOSITE);
        return socket.pos().getBottomCenter().add(socket.offset());
    }

    public boolean toggle(Arm arm, CFRCantileverBlockEntity other, Arm remote) {
        var link = new Link(arm, other.worldPosition, remote);
        var reverse = link.reverse(worldPosition);
        boolean local = links.remove(link);
        boolean remoteConnected = other.links.remove(reverse);
        boolean connected = local && remoteConnected;
        if (!connected) {
            links.add(link);
            other.links.add(reverse);
        }
        sync();
        other.sync();
        return !connected;
    }

    public void disconnect() {
        for (Link link : links) {
            if (level.isLoaded(link.other()) && level.getBlockEntity(link.other()) instanceof CFRCantileverBlockEntity other
                    && other.links.remove(link.reverse(worldPosition))) {
                other.sync();
            }
        }
        links.clear();
    }

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        var spans = new ListTag();
        for (Link link : links) {
            var entry = new CompoundTag();
            entry.putLong("Other", link.other().asLong());
            entry.putByte("Arm", (byte) link.arm().ordinal());
            entry.putByte("Remote", (byte) link.remote().ordinal());
            spans.add(entry);
        }
        tag.put("Spans", spans);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        links.clear();
        var spans = tag.getList("Spans", Tag.TAG_COMPOUND);
        var arms = Arm.values();
        for (int i = 0; i < spans.size(); i++) {
            var entry = spans.getCompound(i);
            int arm = entry.getByte("Arm");
            int remote = entry.getByte("Remote");
            var other = BlockPos.of(entry.getLong("Other"));
            if (arm >= 0 && arm < arms.length && remote >= 0 && remote < arms.length
                    && arms[arm].supportedBy(getBlockState()) && !other.equals(worldPosition)
                    && worldPosition.distSqr(other) <= MAX_SPAN * MAX_SPAN) {
                links.add(new Link(arms[arm], other, arms[remote]));
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
