package ro.cfrsignals.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

final class CFRCrossingSettingsTest {
    @Test
    void oldCrossingsKeepTheirOriginalSideAndFacing() {
        assertEquals(CFRCrossingSettings.DEFAULT, CFRCrossingSettings.read(new CompoundTag()));
    }

    @Test
    void savesMaximumLengthAndIndependentSideAndAngle() {
        var settings = new CFRCrossingSettings(10, true, SignalFacing.LEFT_45);
        var tag = new CompoundTag();
        settings.write(tag);
        assertEquals(settings, CFRCrossingSettings.read(tag));
        assertEquals(45F, settings.angle(-45F));
        assertEquals(-45F, new CFRCrossingSettings(10, true, SignalFacing.AUTO).angle(-45F));
        assertThrows(IllegalArgumentException.class, () -> new CFRCrossingSettings(11, true, SignalFacing.AUTO));
        tag.putInt("BarrierLength", 11);
        assertEquals(10, CFRCrossingSettings.read(tag).length());
    }
}
