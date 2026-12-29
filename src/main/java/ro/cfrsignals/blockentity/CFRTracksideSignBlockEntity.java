package ro.cfrsignals.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import ro.cfrsignals.block.CFRTracksideSignBlock;
import ro.cfrsignals.block.CFRTracksideSignBlock.Kind;
import ro.cfrsignals.config.TracksideInscription;
import ro.cfrsignals.railway.CFRRailMapIndex;
import ro.cfrsignals.registry.CFRBlockEntities;

public final class CFRTracksideSignBlockEntity extends BlockEntity {
    private TracksideInscription inscription;

    public CFRTracksideSignBlockEntity(BlockPos pos, BlockState state) {
        super(CFRBlockEntities.TRACKSIDE_SIGN.get(), pos, state);
        inscription = TracksideInscription.defaults(kind());
    }

    public Kind kind() {
        return ((CFRTracksideSignBlock) getBlockState().getBlock()).kind();
    }

    public TracksideInscription inscription() {
        return inscription;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (kind().board()) {
            CFRRailMapIndex.record(this);
        }
    }

    public void setInscription(TracksideInscription inscription) {
        if (inscription.equals(this.inscription)) {
            return;
        }
        this.inscription = inscription;
        setChanged();
        if (kind().board()) {
            CFRRailMapIndex.record(this);
        }
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("First", inscription.first());
        tag.putString("Second", inscription.second());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        var defaults = TracksideInscription.defaults(kind());
        inscription = TracksideInscription.parse(kind(),
                tag.contains("First", Tag.TAG_STRING) ? tag.getString("First") : defaults.first(),
                tag.contains("Second", Tag.TAG_STRING) ? tag.getString("Second") : defaults.second())
                .orElse(defaults);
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
