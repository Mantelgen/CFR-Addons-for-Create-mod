package ro.cfrsignals.config;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public record CFRCrossingSettings(int length, boolean rightSide, SignalFacing facing) {
    public static final int MIN_LENGTH = 2;
    public static final int MAX_LENGTH = 10;
    public static final CFRCrossingSettings DEFAULT = new CFRCrossingSettings(4, false, SignalFacing.STRAIGHT);
    public static final StreamCodec<RegistryFriendlyByteBuf, CFRCrossingSettings> STREAM_CODEC =
            StreamCodec.ofMember(CFRCrossingSettings::encode, CFRCrossingSettings::decode);

    public CFRCrossingSettings {
        if (length < MIN_LENGTH || length > MAX_LENGTH || facing == null) {
            throw new IllegalArgumentException("Invalid crossing settings");
        }
    }

    public static CFRCrossingSettings read(CompoundTag tag) {
        int length = tag.contains("BarrierLength", Tag.TAG_INT) ? tag.getInt("BarrierLength") : DEFAULT.length;
        return new CFRCrossingSettings(Math.clamp(length, MIN_LENGTH, MAX_LENGTH),
                tag.getBoolean("BarrierRight"), SignalFacing.fromSerializedName(tag.getString("Facing")));
    }

    public void write(CompoundTag tag) {
        tag.putInt("BarrierLength", length);
        tag.putBoolean("BarrierRight", rightSide);
        tag.putString("Facing", facing.getSerializedName());
    }

    public float angle(float automatic) {
        return switch (facing) {
            case AUTO -> automatic;
            case STRAIGHT -> 0;
            case LEFT_45 -> 45;
            case RIGHT_45 -> -45;
        };
    }

    private void encode(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(length);
        buffer.writeBoolean(rightSide);
        buffer.writeEnum(facing);
    }

    private static CFRCrossingSettings decode(RegistryFriendlyByteBuf buffer) {
        return new CFRCrossingSettings(buffer.readVarInt(), buffer.readBoolean(), buffer.readEnum(SignalFacing.class));
    }
}
