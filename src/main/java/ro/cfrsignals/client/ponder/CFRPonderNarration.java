package ro.cfrsignals.client.ponder;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.element.InputElementBuilder;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.minecraft.world.phys.Vec3;

final class CFRPonderNarration {
    // Both Ponder windows add ten ticks for fading.
    private static final int WINDOW_TAIL_TICKS = 12;
    private final SceneBuilder scene;
    private int windowTicksLeft;
    private boolean hasCaption;

    CFRPonderNarration(SceneBuilder scene) {
        this.scene = scene;
    }

    void step(int readingTicks, String text) {
        finishWindow();
        if (hasCaption) {
            scene.addKeyframe();
        }
        scene.overlay().showText(readingTicks).text(text).independent(40);
        windowTicksLeft = readingTicks + WINDOW_TAIL_TICKS;
        hasCaption = true;
    }

    InputElementBuilder controls(Vec3 position, Pointing pointing, int ticks) {
        finishWindow();
        windowTicksLeft = ticks + WINDOW_TAIL_TICKS;
        return scene.overlay().showControls(position, pointing, ticks);
    }

    void idle(int ticks) {
        scene.idle(ticks);
        windowTicksLeft = Math.max(0, windowTicksLeft - ticks);
    }

    void finish() {
        finishWindow();
        scene.markAsFinished();
    }

    private void finishWindow() {
        if (windowTicksLeft > 0) {
            idle(windowTicksLeft);
        }
    }
}
