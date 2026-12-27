package ro.cfrsignals.mixin;

import com.google.common.collect.Iterables;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ro.cfrsignals.railway.CFRCrossingBarrier;

@Mixin(CollisionGetter.class)
public interface CollisionGetterMixin {
    @Inject(method = "getBlockCollisions", at = @At("RETURN"), cancellable = true)
    private void cfrsignals$includeLoweredBarriers(Entity entity, AABB area,
            CallbackInfoReturnable<Iterable<VoxelShape>> result) {
        if ((Object) this instanceof Level level) {
            var barriers = CFRCrossingBarrier.collisions(level, area);
            if (!barriers.isEmpty()) {
                result.setReturnValue(Iterables.concat(result.getReturnValue(), barriers));
            }
        }
    }
}
