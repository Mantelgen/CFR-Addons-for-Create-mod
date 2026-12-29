package ro.cfrsignals.client.ponder;

import com.simibubi.create.AllBlocks;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import ro.cfrsignals.blockentity.CFRTracksideSignBlockEntity;
import ro.cfrsignals.config.TracksideInscription;
import ro.cfrsignals.registry.CFRItems;

final class CFRStationSpeakerScenes {
    private CFRStationSpeakerScenes() {}

    static void announce(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("station_speaker", "Station Speakers and Platform Boards");
        CFRPonderPlugin.showBase(scene, 13, 0.47F);
        var narration = new CFRPonderNarration(scene);
        var select = util.select();
        var first = util.grid().at(2, 2, 10);
        var second = util.grid().at(10, 2, 10);
        var board = util.grid().at(5, 2, 10);
        var railing = select.fromTo(4, 2, 11, 6, 2, 11);
        var station = util.grid().at(7, 2, 10);
        var lever = util.grid().at(2, 2, 11);
        var clipboard = AllBlocks.CLIPBOARD.asStack();

        narration.idle(12);
        scene.world().showSection(select.fromTo(0, 1, 7, 12, 1, 7)
                .add(select.fromTo(0, 1, 10, 12, 1, 12)), Direction.DOWN);
        scene.world().showSection(select.position(station), Direction.DOWN);
        narration.step(82, "Place a speaker on the platform. Right-click it with an empty hand to choose a chime.");
        scene.world().showSection(select.position(first), Direction.DOWN);
        narration.controls(util.vector().topOf(first), Pointing.DOWN, 34).rightClick();

        narration.step(96, "Sneak-right-click with an empty hand to preview the chime. A redstone pulse plays it once.");
        narration.controls(util.vector().topOf(first), Pointing.DOWN, 34).rightClick().whileSneaking();
        narration.idle(18);
        scene.effects().indicateSuccess(first);
        narration.idle(28);
        scene.world().showSection(select.position(lever), Direction.DOWN);
        narration.idle(12);
        narration.controls(util.vector().topOf(lever), Pointing.DOWN, 32).rightClick();
        narration.idle(14);
        scene.world().modifyBlocks(select.position(lever).add(select.position(first)),
                state -> state.setValue(BlockStateProperties.POWERED, true), false);
        scene.effects().indicateRedstone(first);
        narration.idle(25);
        scene.world().modifyBlocks(select.position(lever).add(select.position(first)),
                state -> state.setValue(BlockStateProperties.POWERED, false), false);

        narration.step(104, "Open the speaker with a Create Clipboard. Pick a station and choose arrivals, departures, or both.");
        scene.overlay().showOutline(PonderPalette.BLUE, "speaker_station", select.position(station), 104);
        narration.controls(util.vector().topOf(first), Pointing.DOWN, 38).withItem(clipboard).rightClick();

        narration.step(104, "Choose Link speakers for wider coverage. Right-click the next speaker with the same clipboard.");
        scene.world().showSection(select.position(second), Direction.DOWN);
        narration.controls(util.vector().topOf(first), Pointing.DOWN, 34).withItem(clipboard).rightClick();
        narration.controls(util.vector().topOf(second), Pointing.DOWN, 34).withItem(clipboard).rightClick();
        narration.idle(18);
        scene.overlay().showOutline(PonderPalette.GREEN, "speaker_group",
                select.position(first).add(select.position(second)), 28);

        narration.step(112, "Linked speakers play one chime at a time. Each player hears it from their nearest speaker.");
        scene.world().showSection(select.fromTo(0, 1, 3, 12, 1, 3), Direction.DOWN);
        var nearTrain = scene.world().showIndependentSection(select.fromTo(0, 2, 7, 2, 3, 7), Direction.WEST);
        var farTrain = scene.world().showIndependentSection(select.fromTo(0, 2, 3, 2, 3, 3), Direction.WEST);
        scene.world().moveSection(nearTrain, new Vec3(6, 0, 0), 39);
        scene.world().moveSection(farTrain, new Vec3(6, 0, 0), 39);
        narration.idle(48);
        scene.effects().indicateSuccess(first);
        scene.effects().indicateSuccess(second);
        narration.idle(39);
        scene.effects().indicateSuccess(first);
        scene.effects().indicateSuccess(second);

        var boardFace = util.vector().centerOf(board).add(0, 0.25, 0.375);
        narration.step(84, "Mount the Platform Board on the side of a fence, wall, or solid block.");
        scene.world().showSection(railing, Direction.DOWN);
        narration.controls(boardFace, Pointing.DOWN, 36)
                .withItem(CFRItems.PLATFORM_BOARD.get().getDefaultInstance()).rightClick();
        narration.idle(23);
        scene.world().showSection(select.position(board), Direction.DOWN);

        narration.step(96, "Right-click with an empty hand to edit PERON and LINIA. Set Track to 0 to hide LINIA.");
        narration.controls(boardFace, Pointing.DOWN, 36).rightClick();
        narration.idle(23);
        scene.world().modifyBlockEntity(board, CFRTracksideSignBlockEntity.class,
                sign -> sign.setInscription(new TracksideInscription("2", "0")));
        narration.idle(35);
        narration.finish();
    }
}
