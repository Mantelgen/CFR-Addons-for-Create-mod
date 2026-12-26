package ro.cfrsignals.railway;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/** The shared arm and warning timeline uses world ticks, including on the client. */
public record CFRCrossingCycle(boolean warning, long start, float initialProgress) {
    public static final CFRCrossingCycle CLEAR = new CFRCrossingCycle(false, 0, 0);
    public static final int WARNING_DELAY = 20;
    public static final int ARM_TRAVEL_TICKS = 30;

    public CFRCrossingCycle transition(boolean active, long time) {
        return warning == active ? this : new CFRCrossingCycle(active, time, progress(time, 0));
    }

    public float progress(long time, float partialTick) {
        float elapsed = time - motionStart() + partialTick;
        float movement = Math.max(0, elapsed) / ARM_TRAVEL_TICKS;
        return Mth.clamp(initialProgress + (warning ? movement : -movement), 0, 1);
    }

    public long motionStart() {
        return warning ? start + WARNING_DELAY : start;
    }

    public void write(CompoundTag tag) {
        tag.putBoolean("Warning", warning);
        tag.putLong("Start", start);
        tag.putFloat("ArmProgress", initialProgress);
    }

    public static CFRCrossingCycle read(CompoundTag tag) {
        return new CFRCrossingCycle(tag.getBoolean("Warning"), tag.getLong("Start"),
                Mth.clamp(tag.getFloat("ArmProgress"), 0, 1));
    }
}
