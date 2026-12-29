package ro.cfrsignals.client.ponder;

import com.simibubi.create.AllItems;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import ro.cfrsignals.blockentity.CFRSignalBlockEntity;
import ro.cfrsignals.config.CFRSignalConfiguration.SignalFamily;
import ro.cfrsignals.registry.CFRItems;
import ro.cfrsignals.signal.CFRSignalAspect;

final class CFRSignalScenes {
    private CFRSignalScenes() {
    }

    static void buildSignal(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("build_signal", "Build and Link a CFR Signal");
        CFRPonderPlugin.showBase(scene, 11, 0.50F);
        var narration = new CFRPonderNarration(scene);
        var select = util.select();
        var base = util.grid().at(8, 1, 5);
        var head = base.above(3);
        var target = util.grid().at(5, 1, 5);
        var track = select.fromTo(5, 1, 0, 5, 1, 10);
        var ahead = select.fromTo(5, 1, 6, 5, 1, 10);
        var headItem = CFRItems.SIGNAL_CONTROLLER.get().getDefaultInstance();

        narration.idle(12);
        scene.world().showSection(track, Direction.DOWN);
        narration.step(88, "Leave two clear blocks between the rail block and the Signal Base. Stack Signal Poles on top.");
        scene.overlay().showOutline(PonderPalette.BLUE, "signal_clearance", select.fromTo(6, 1, 5, 7, 1, 5), 46);
        scene.world().showSection(select.position(base), Direction.DOWN);
        narration.idle(20);
        scene.world().showSection(select.position(base.above()), Direction.DOWN);
        narration.idle(12);
        scene.world().showSection(select.position(base.above(2)), Direction.DOWN);

        narration.step(94, "Face the direction trains will travel. Right-click the rail with the Signal Head.");
        scene.overlay().showOutline(PonderPalette.BLUE, "target_rail", select.position(target), 94);
        narration.controls(util.vector().topOf(target), Pointing.DOWN, 38).withItem(headItem).rightClick();

        narration.step(84, "Place that Signal Head on the top pole to link it to the selected rail.");
        narration.controls(util.vector().topOf(head.below()), Pointing.DOWN, 46)
                .withItem(headItem).rightClick();
        narration.idle(25);
        scene.world().showSection(select.position(head), Direction.DOWN);
        scene.overlay().showOutline(PonderPalette.BLUE, "target_rail", select.position(target), 54);

        narration.step(94, "Wrench the head to choose its style. Open Settings for the mount and nameplate.");
        narration.controls(util.vector().topOf(head), Pointing.DOWN, 52)
                .withItem(AllItems.WRENCH.asStack()).rightClick();
        narration.idle(30);
        scene.world().modifyBlockEntity(head, CFRSignalBlockEntity.class,
                signal -> signal.setConfiguration(signal.getConfiguration().withFamily(SignalFamily.THREE_LIGHT)));

        narration.step(116, "Create sets the aspect. Clear track shows green. An occupied section shows red.");
        scene.overlay().showOutline(PonderPalette.BLUE, "protected_track", ahead, 106);
        scene.world().modifyBlockEntity(head, CFRSignalBlockEntity.class, signal -> signal.setAspect(CFRSignalAspect.GREEN));
        narration.idle(38);
        var train = scene.world().showIndependentSection(select.fromTo(5, 2, 6, 5, 3, 8), Direction.NORTH);
        scene.world().modifyBlockEntity(head, CFRSignalBlockEntity.class, signal -> signal.setAspect(CFRSignalAspect.RED));
        scene.world().moveSection(train, new Vec3(0, 0, 2), 40);
        narration.finish();
    }
}
