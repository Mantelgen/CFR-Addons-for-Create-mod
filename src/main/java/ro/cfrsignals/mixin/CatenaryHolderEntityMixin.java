package ro.cfrsignals.mixin;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ro.cfrsignals.block.CFRCatenarySocket;

@Pseudo
@Mixin(targets = "com.george_vi.electroenergetics.content.railway_electrification.catenary.CatenaryHolderBlockEntity",
        remap = false)
public abstract class CatenaryHolderEntityMixin implements CFRCatenarySocket.Attachment {
    @Unique private Vec3 cfrsignals$offset = Vec3.ZERO;

    @Override
    public Vec3 cfrsignals$offset() {
        return cfrsignals$offset;
    }

    @Override
    public void cfrsignals$setOffset(Vec3 offset) {
        if (offset.equals(cfrsignals$offset)) {
            return;
        }
        cfrsignals$offset = offset;
        var entity = (SmartBlockEntity) (Object) this;
        entity.setChanged();
        var level = entity.getLevel();
        if (level != null) {
            level.sendBlockUpdated(entity.getBlockPos(), entity.getBlockState(), entity.getBlockState(), 2);
        }
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void cfrsignals$save(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket,
            CallbackInfo ci) {
        if (cfrsignals$offset.y != 0) {
            tag.putDouble("CfrSocketX", cfrsignals$offset.x);
            tag.putDouble("CfrSocketY", cfrsignals$offset.y);
            tag.putDouble("CfrSocketZ", cfrsignals$offset.z);
        } else if (!cfrsignals$offset.equals(Vec3.ZERO)) {
            tag.putByte("CfrHalfX", (byte) (cfrsignals$offset.x * 2));
            tag.putByte("CfrHalfZ", (byte) (cfrsignals$offset.z * 2));
        }
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void cfrsignals$load(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket,
            CallbackInfo ci) {
        Vec3 offset = tag.contains("CfrSocketY")
                ? new Vec3(tag.getDouble("CfrSocketX"), tag.getDouble("CfrSocketY"), tag.getDouble("CfrSocketZ"))
                : new Vec3(tag.getByte("CfrHalfX") * 0.5, 0, tag.getByte("CfrHalfZ") * 0.5);
        if (!offset.equals(cfrsignals$offset)) {
            cfrsignals$offset = offset;
            if (clientPacket) {
                var entity = (SmartBlockEntity) (Object) this;
                entity.requestModelDataUpdate();
                var level = entity.getLevel();
                if (level != null) {
                    var state = entity.getBlockState();
                    level.sendBlockUpdated(entity.getBlockPos(), state, state, 3);
                }
            }
        }
    }
}
