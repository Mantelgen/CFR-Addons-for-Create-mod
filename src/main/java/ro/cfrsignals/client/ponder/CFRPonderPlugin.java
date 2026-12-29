package ro.cfrsignals.client.ponder;

import com.simibubi.create.AllItems;
import java.util.List;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.block.CFRCrossbuckBlock;
import ro.cfrsignals.block.CFRLevelCrossingBlock;
import ro.cfrsignals.block.CFRRoadSignBlock;
import ro.cfrsignals.block.CFRTracksideSignBlock;
import ro.cfrsignals.blockentity.CFRLevelCrossingBlockEntity;
import ro.cfrsignals.blockentity.CFRTracksideSignBlockEntity;
import ro.cfrsignals.config.TracksideInscription;
import ro.cfrsignals.railway.CFRCrossingCycle;
import ro.cfrsignals.registry.CFRBlocks;
import ro.cfrsignals.registry.CFRItems;

public final class CFRPonderPlugin implements PonderPlugin {
    @Override
    public String getModId() {
        return CFRSignals.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(List.of(CFRItems.SIGNAL_CONTROLLER.getId(), CFRItems.SIGNAL_BASE.getId(),
                CFRItems.SIGNAL_POLE.getId())).addStoryBoard("build_signal", CFRSignalScenes::buildSignal);
        var mast = helper.forComponents(List.of(CFRItems.CATENARY_BASE.getId(), CFRItems.CATENARY_MAST.getId(),
                CFRItems.CATENARY_CANTILEVER.getId(), CFRItems.CATENARY_DOUBLE_CANTILEVER.getId()));
        mast.addStoryBoard("catenary_cantilever", CFRCatenaryScenes::cantilever);
        mast.addStoryBoard("catenary_wiring", CFRCatenaryScenes::wiring, entry -> entry.orderAfter("catenary_cantilever"));
        helper.addStoryBoard(CFRItems.WIRE_SPOOL.getId(), "catenary_wiring", CFRCatenaryScenes::wiring);
        var gantry = helper.forComponents(List.of(CFRItems.CATENARY_GANTRY_COLUMN.getId(),
                CFRItems.CATENARY_GANTRY_BEAM.getId(), CFRItems.CATENARY_GANTRY_HANGER.getId()));
        gantry.addStoryBoard("catenary_gantry", CFRCatenaryScenes::gantry);
        helper.addStoryBoard(CFRItems.LEVEL_CROSSING.getId(), "level_crossing", CFRPonderPlugin::crossing);
        helper.addStoryBoard(CFRItems.LEVEL_CROSSING.getId(), "level_crossing_groups", CFRPonderPlugin::crossingGroups)
                .orderAfter("level_crossing");
        helper.forComponents(List.of(CFRItems.STATION_SPEAKER.getId(), CFRItems.PLATFORM_BOARD.getId()))
                .addStoryBoard("station_speaker", CFRStationSpeakerScenes::announce);
        helper.forComponents(List.of(CFRItems.KILOMETRE_MARKER.getId(), CFRItems.HECTOMETRE_MARKER.getId(),
                CFRItems.GRADIENT_BOARD.getId(), CFRItems.SPEED_BOARD.getId(), CFRItems.HALT_BOARD.getId(),
                CFRItems.STATION_BOARD.getId(), CFRItems.STATION_BOARD_BLUE.getId()))
                .addStoryBoard("trackside_signs", CFRPonderPlugin::tracksideSigns);
        helper.forComponents(List.of(CFRItems.ROAD_CROSSING_BARRIER.getId(), CFRItems.ROAD_CROSSING_OPEN.getId(),
                CFRItems.ROAD_CROSSING_COUNTDOWN.getId(), CFRItems.CROSSBUCK.getId()))
                .addStoryBoard("crossing_approach_signs", CFRPonderPlugin::roadApproach);
    }

    static void showBase(SceneBuilder scene, int size, float scale) {
        scene.configureBasePlate(0, 0, size);
        scene.scaleSceneView(scale);
        scene.setSceneOffsetY(-1.35F);
        scene.showBasePlate();
    }

    private static void roadApproach(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("crossing_approach_signs", "Road Signs at a Level Crossing");
        showBase(scene, 11, 0.53F);
        var narration = new CFRPonderNarration(scene);
        var select = util.select();
        var far = util.grid().at(7, 1, 1);
        var middle = util.grid().at(7, 1, 3);
        var near = util.grid().at(7, 1, 5);
        var post = util.grid().at(7, 1, 6);
        var crossbuck = util.grid().at(3, 1, 6);
        var crossbuckHead = crossbuck.above(2);

        narration.idle(12);
        scene.world().showSection(select.fromTo(0, 1, 9, 10, 1, 9), Direction.DOWN);
        narration.step(82, "Use the barrier triangle on roads approaching a gated crossing.");
        scene.world().showSection(select.position(post), Direction.DOWN);
        scene.world().showSection(select.fromTo(far, far.above()), Direction.DOWN);

        narration.step(93, "Use the locomotive triangle for an open crossing. Leave two clear blocks from the rail block to the crossbuck.");
        var openSign = CFRBlocks.ROAD_CROSSING_OPEN.get().defaultBlockState();
        scene.world().setBlock(far, openSign, false);
        scene.world().setBlock(far.above(), openSign.setValue(CFRRoadSignBlock.HALF, DoubleBlockHalf.UPPER), false);
        scene.world().hideSection(select.position(post), Direction.DOWN);
        narration.idle(14);
        scene.world().showSection(select.fromTo(crossbuck, crossbuckHead), Direction.DOWN);

        narration.step(96, "Right-click a sign with an empty hand to cycle its stripes. Count down 3, 2, 1 toward the rails.");
        narration.controls(util.vector().topOf(far.above()), Pointing.DOWN, 40).rightClick();
        narration.idle(22);
        scene.world().modifyBlock(far.above(), state -> state.setValue(CFRRoadSignBlock.STRIPES, 3), false);
        narration.idle(16);
        scene.world().showSection(select.fromTo(middle, middle.above()).add(select.fromTo(near, near.above())), Direction.DOWN);

        narration.step(74, "Wrench a road sign to turn it 45° toward approaching traffic.");
        narration.controls(util.vector().topOf(near.above()), Pointing.DOWN, 45)
                .withItem(AllItems.WRENCH.asStack()).rightClick();
        narration.idle(24);
        scene.world().modifyBlock(near.above(), state -> state.cycle(CFRRoadSignBlock.ROTATION), false);

        narration.step(82, "Sneak-right-click the crossbuck with an empty hand to add its STOP plate.");
        narration.controls(util.vector().centerOf(crossbuckHead), Pointing.RIGHT, 38).rightClick().whileSneaking();
        narration.idle(23);
        scene.world().modifyBlock(crossbuckHead, state -> state.setValue(CFRCrossbuckBlock.STOP, true), false);
        narration.finish();
    }

    private static void tracksideSigns(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("trackside_signs", "CFR Trackside Signs");
        showBase(scene, 11, 0.53F);
        var narration = new CFRPonderNarration(scene);
        var select = util.select();
        var kilometre = util.grid().at(1, 1, 2);
        var gradient = util.grid().at(5, 1, 2);
        var speed = util.grid().at(6, 1, 2);
        var mastPlate = util.grid().at(4, 2, 1);
        var halt = util.grid().at(2, 1, 1);
        var station = util.grid().at(3, 3, 8);
        var blueStation = util.grid().at(6, 3, 8);

        narration.idle(12);
        scene.world().showSection(select.fromTo(0, 1, 5, 10, 1, 5), Direction.DOWN);
        narration.step(78, "Place a Halt Board beside the railway to name a small stop.");
        scene.world().showSection(select.position(halt), Direction.DOWN);
        scene.overlay().showOutline(PonderPalette.BLUE, "halt", select.position(halt), 56);

        narration.step(92, "Fit either station plate to a wall. Right-click it with an empty hand to edit the name.");
        scene.world().showSection(select.fromTo(1, 1, 7, 6, 1, 9).add(select.fromTo(7, 1, 8, 7, 1, 9)),
                Direction.DOWN);
        scene.world().showSection(select.fromTo(2, 2, 9, 7, 4, 9), Direction.DOWN);
        scene.world().showSection(select.position(station).add(select.position(blueStation)), Direction.DOWN);
        narration.idle(18);
        narration.controls(util.vector().topOf(station), Pointing.DOWN, 35).rightClick();
        narration.idle(25);
        scene.world().modifyBlockEntity(station, CFRTracksideSignBlockEntity.class,
                sign -> sign.setInscription(new TracksideInscription("TIMIȘOARA EST", "")));

        narration.step(98, "Leave two clear blocks between the rail block and these signs. Use a wrench to turn a ground sign.");
        scene.world().showSection(select.position(kilometre).add(select.position(gradient))
                .add(select.position(speed)), Direction.DOWN);
        narration.controls(util.vector().topOf(kilometre), Pointing.DOWN, 45)
                .withItem(AllItems.WRENCH.asStack()).rightClick();
        narration.idle(30);
        scene.world().modifyBlocks(select.position(kilometre), state -> state.cycle(CFRTracksideSignBlock.ROTATION), false);

        narration.step(86, "Place a hectometre marker against the side of a mast for a post-free mount.");
        scene.world().showSection(select.fromTo(4, 1, 2, 4, 5, 2), Direction.DOWN);
        narration.idle(20);
        narration.controls(util.vector().topOf(mastPlate), Pointing.DOWN, 45)
                .withItem(CFRItems.HECTOMETRE_MARKER.get().getDefaultInstance()).rightClick();
        scene.world().showSection(select.position(mastPlate), Direction.NORTH);

        narration.step(82, "Right-click a speed board with an empty hand to change its displayed limit.");
        narration.controls(util.vector().topOf(speed), Pointing.LEFT, 45).rightClick();
        narration.idle(24);
        scene.world().modifyBlockEntity(speed, CFRTracksideSignBlockEntity.class,
                sign -> sign.setInscription(new TracksideInscription("60", "")));
        narration.finish();
    }

    private static void crossing(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("level_crossing", "Automatic Level Crossings");
        showBase(scene, 11, 0.48F);
        var narration = new CFRPonderNarration(scene);
        var select = util.select();
        var first = util.grid().at(1, 1, 2);
        var second = util.grid().at(9, 1, 8);
        var track = select.fromTo(0, 1, 5, 10, 1, 5);
        var posts = select.position(first).add(select.position(second));

        narration.idle(12);
        scene.world().showSection(track, Direction.DOWN);
        narration.step(92, "Leave two clear blocks between the rail block and each crossing post. Face the lamps toward incoming traffic.");
        narration.idle(12);
        scene.world().showSection(select.position(first), Direction.DOWN);
        narration.idle(25);
        scene.world().showSection(select.position(second), Direction.DOWN);

        narration.step(88, "Right-click with an empty hand to check track detection. Each post checks up to six blocks behind it.");
        narration.controls(util.vector().centerOf(first), Pointing.DOWN, 36).rightClick();
        narration.idle(18);
        scene.overlay().showOutline(PonderPalette.BLUE, "detected_rail", track, 38);
        narration.idle(38);

        narration.step(95, "Open the first post's wrench menu and select Link post. Wrench the second post to link them.");
        wrench(narration, util, first);
        narration.idle(38);
        wrench(narration, util, second);
        scene.overlay().showOutline(PonderPalette.GREEN, "linked_posts", posts, 55);

        narration.step(90, "Set Approach for the warning distance. Use Arm length to fit the road.");
        scene.overlay().showOutline(PonderPalette.BLUE, "detected_rail", track, 90);
        wrench(narration, util, first);

        narration.step(103, "White flashes when clear. Red lights and the bell warn traffic before the arms lower.");
        narration.idle(24);
        var train = scene.world().showIndependentSection(select.fromTo(0, 2, 5, 2, 3, 5), Direction.WEST);
        scene.world().modifyBlocks(posts, state -> state.setValue(CFRLevelCrossingBlock.POWERED, true), false);
        narration.idle(CFRCrossingCycle.WARNING_DELAY);
        animate(scene, narration, true, first, second);

        narration.step(118, "A stopped train keeps the barriers down. Both arms rise after the last carriage clears.");
        narration.idle(22);
        scene.world().moveSection(train, new Vec3(10, 0, 0), 52);
        narration.idle(52);
        scene.world().hideIndependentSection(train, Direction.EAST);
        narration.idle(12);
        scene.world().modifyBlocks(posts, state -> state.setValue(CFRLevelCrossingBlock.POWERED, false), false);
        animate(scene, narration, false, first, second);
        narration.finish();
    }

    private static void crossingGroups(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("level_crossing_groups", "Linking Crossing Groups");
        showBase(scene, 15, 0.36F);
        var narration = new CFRPonderNarration(scene);

        var select = util.select();
        BlockPos nearLeft = util.grid().at(4, 1, 1);
        BlockPos nearRight = util.grid().at(11, 1, 1);
        BlockPos farLeft = util.grid().at(4, 1, 13);
        BlockPos farRight = util.grid().at(11, 1, 13);
        var nearPair = select.position(nearLeft).add(select.position(nearRight));
        var farPair = select.position(farLeft).add(select.position(farRight));
        var posts = nearPair.copy().add(farPair);
        var allTracks = select.fromTo(0, 1, 4, 14, 1, 4).add(select.fromTo(0, 1, 7, 14, 1, 7))
                .add(select.fromTo(0, 1, 10, 14, 1, 10));

        narration.idle(12);
        scene.world().showSection(allTracks, Direction.DOWN);
        narration.step(93, "Place two pairs with two clear blocks from the outer rail blocks. Face their lamps toward the road approaches.");
        scene.world().showSection(nearPair, Direction.DOWN);
        narration.idle(14);
        scene.world().showSection(farPair, Direction.DOWN);
        scene.overlay().showOutline(PonderPalette.BLUE, "first_pair", nearPair, 62);
        scene.overlay().showOutline(PonderPalette.INPUT, "second_pair", farPair, 62);

        narration.step(99, "Choose Link post on one pair. Wrench a post in the other pair to join all four into one group.");
        wrench(narration, util, nearLeft);
        narration.idle(39);
        wrench(narration, util, farRight);
        scene.overlay().showOutline(PonderPalette.GREEN, "linked_posts", posts, 56);

        narration.step(104, "Open Coverage. Green marks linked posts, blue marks watched rails and amber marks warning points.");
        scene.overlay().showOutline(PonderPalette.GREEN, "linked_posts", posts, 104);
        scene.overlay().showOutline(PonderPalette.BLUE, "watched_tracks", allTracks, 104);
        var entries = allTracks.copy().substract(select.fromTo(1, 1, 4, 13, 1, 10));
        scene.overlay().showOutline(PonderPalette.OUTPUT, "warning_entries", entries, 104);
        wrench(narration, util, nearLeft);

        narration.step(126, "A train on any watched rail triggers the whole group. Here, the middle track lowers all four arms.");
        var train = scene.world().showIndependentSection(select.fromTo(0, 2, 7, 2, 3, 7), Direction.WEST);
        scene.world().modifyBlocks(posts, state -> state.setValue(CFRLevelCrossingBlock.POWERED, true), false);
        narration.idle(CFRCrossingCycle.WARNING_DELAY);
        animate(scene, narration, true, nearLeft, nearRight, farLeft, farRight);
        scene.world().moveSection(train, new Vec3(13, 0, 0), 75);
        narration.idle(75);
        scene.world().hideIndependentSection(train, Direction.EAST);

        narration.step(76, "Once every watched track is clear, the four arms rise together.");
        scene.world().modifyBlocks(posts, state -> state.setValue(CFRLevelCrossingBlock.POWERED, false), false);
        animate(scene, narration, false, nearLeft, nearRight, farLeft, farRight);
        narration.finish();
    }

    private static void wrench(CFRPonderNarration narration, SceneBuildingUtil util, BlockPos post) {
        narration.controls(util.vector().centerOf(post), Pointing.DOWN, 36)
                .withItem(AllItems.WRENCH.asStack()).rightClick();
    }

    private static void animate(SceneBuilder scene, CFRPonderNarration narration, boolean lowering, BlockPos... posts) {
        int travel = CFRCrossingCycle.ARM_TRAVEL_TICKS;
        for (int tick = 1; tick <= travel; tick++) {
            float progress = (lowering ? tick : travel - tick) / (float) travel;
            for (BlockPos post : posts) {
                scene.world().modifyBlockEntity(post, CFRLevelCrossingBlockEntity.class,
                        crossing -> crossing.setPreviewArm(progress));
            }
            narration.idle(1);
        }
    }
}
