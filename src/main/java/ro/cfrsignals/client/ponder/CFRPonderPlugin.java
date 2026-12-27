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
import net.minecraft.world.phys.Vec3;
import ro.cfrsignals.CFRSignals;
import ro.cfrsignals.block.CFRLevelCrossingBlock;
import ro.cfrsignals.block.CFRRoadSignBlock;
import ro.cfrsignals.block.CFRTracksideSignBlock;
import ro.cfrsignals.blockentity.CFRLevelCrossingBlockEntity;
import ro.cfrsignals.blockentity.CFRTracksideSignBlockEntity;
import ro.cfrsignals.config.TracksideInscription;
import ro.cfrsignals.registry.CFRItems;

public final class CFRPonderPlugin implements PonderPlugin {
    @Override
    public String getModId() {
        return CFRSignals.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.addStoryBoard(CFRItems.LEVEL_CROSSING.getId(), "level_crossing", CFRPonderPlugin::crossing);
        helper.addStoryBoard(CFRItems.LEVEL_CROSSING.getId(), "level_crossing_groups", CFRPonderPlugin::crossingGroups)
                .orderAfter("level_crossing");
        helper.forComponents(List.of(CFRItems.KILOMETRE_MARKER.getId(), CFRItems.HECTOMETRE_MARKER.getId(),
                CFRItems.GRADIENT_BOARD.getId(), CFRItems.SPEED_BOARD.getId(), CFRItems.HALT_BOARD.getId(),
                CFRItems.STATION_BOARD.getId())).addStoryBoard("trackside_signs", CFRPonderPlugin::tracksideSigns);
        helper.forComponents(List.of(CFRItems.ROAD_CROSSING_BARRIER.getId(), CFRItems.ROAD_CROSSING_OPEN.getId(),
                CFRItems.ROAD_CROSSING_COUNTDOWN.getId(), CFRItems.ROAD_RAILWAY_CAUTION.getId()))
                .addStoryBoard("crossing_approach_signs", CFRPonderPlugin::roadApproach);
        helper.addStoryBoard(CFRItems.LEVEL_CROSSING.getId(), "crossing_approach_signs", CFRPonderPlugin::roadApproach)
                .orderAfter("level_crossing_groups");
    }

    private static void roadApproach(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("crossing_approach_signs", "Road Signs at a Level Crossing");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(0.61F);
        scene.setSceneOffsetY(-1.3F);
        scene.showBasePlate();
        var select = util.select();
        var far = util.grid().at(7, 1, 1);
        var middle = util.grid().at(7, 1, 4);
        var near = util.grid().at(7, 1, 7);
        var caution = util.grid().at(3, 1, 8);

        scene.idle(10);
        scene.world().showSection(select.fromTo(0, 1, 9, 10, 1, 9), Direction.DOWN);
        scene.world().showSection(select.fromTo(7, 1, 8, 7, 1, 8), Direction.DOWN);
        scene.world().showSection(select.fromTo(far, far.above()), Direction.DOWN);
        scene.overlay().showText(90).text("Use the barrier or locomotive triangle to warn drivers approaching the crossing.")
                .pointAt(util.vector().topOf(far.above())).placeNearTarget();
        scene.idle(100);

        scene.addKeyframe();
        scene.overlay().showControls(util.vector().topOf(far.above()), Pointing.DOWN, 40).rightClick();
        scene.world().modifyBlocks(select.position(far.above()), state -> state.setValue(CFRRoadSignBlock.STRIPES, 3), false);
        scene.world().showSection(select.fromTo(middle, middle.above()).add(select.fromTo(near, near.above())), Direction.DOWN);
        scene.overlay().showText(105).text("Right-click with an empty hand to cycle the stripes. Use three, two and one as the road nears the rails.")
                .pointAt(util.vector().centerOf(middle.above())).placeNearTarget();
        scene.idle(115);

        scene.addKeyframe();
        scene.world().showSection(select.fromTo(caution, caution.above()), Direction.DOWN);
        scene.overlay().showText(80).text("Place the railway caution board near the tracks. Use Create's wrench to turn a sign in 45° steps.")
                .pointAt(util.vector().topOf(caution.above())).placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    private static void tracksideSigns(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("trackside_signs", "CFR Trackside Signs");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(0.61F);
        scene.setSceneOffsetY(-1.5F);
        scene.showBasePlate();
        var select = util.select();
        var kilometre = util.grid().at(1, 1, 3);
        var gradient = util.grid().at(5, 1, 3);
        var speed = util.grid().at(6, 1, 3);
        var mastPlate = util.grid().at(4, 2, 2);
        var halt = util.grid().at(2, 2, 8);
        var station = util.grid().at(5, 2, 8);

        scene.idle(10);
        scene.world().showSection(select.fromTo(0, 1, 5, 10, 1, 5), Direction.DOWN);
        scene.world().showSection(select.fromTo(1, 1, 7, 6, 1, 9), Direction.DOWN);
        scene.world().showSection(select.position(halt).add(select.position(station)), Direction.DOWN);
        scene.overlay().showControls(util.vector().topOf(station), Pointing.DOWN, 35).rightClick();
        scene.overlay().showText(90).text("Right-click a nameboard with an empty hand to edit the station or halt name.")
                .pointAt(util.vector().topOf(station)).placeNearTarget();
        scene.idle(33);
        scene.world().modifyBlockEntity(station, CFRTracksideSignBlockEntity.class,
                sign -> sign.setInscription(new TracksideInscription("PREDEAL", "")));
        scene.idle(65);

        scene.addKeyframe();
        scene.world().showSection(select.position(kilometre).add(select.position(gradient))
                .add(select.position(speed)), Direction.DOWN);
        scene.overlay().showControls(util.vector().topOf(kilometre), Pointing.DOWN, 45)
                .withItem(AllItems.WRENCH.asStack()).rightClick();
        scene.overlay().showText(100)
                .text("Place markers, gradient boards and speed boards on the ground. Wrench them to turn in 45° steps.")
                .pointAt(util.vector().topOf(kilometre)).placeNearTarget();
        scene.idle(42);
        scene.world().modifyBlocks(select.position(kilometre), state -> state.cycle(CFRTracksideSignBlock.ROTATION), false);
        scene.idle(68);

        scene.addKeyframe();
        scene.world().showSection(select.fromTo(4, 1, 3, 4, 5, 3), Direction.DOWN);
        scene.world().showSection(select.position(mastPlate), Direction.NORTH);
        scene.overlay().showControls(util.vector().topOf(mastPlate), Pointing.DOWN, 45)
                .withItem(CFRItems.HECTOMETRE_MARKER.get().getDefaultInstance()).rightClick();
        scene.overlay().showText(105)
                .text("Place a sign against a wall or the side of a CFR mast to mount it without its ground post.")
                .pointAt(util.vector().topOf(mastPlate)).placeNearTarget();
        scene.idle(110);

        scene.addKeyframe();
        scene.world().showSection(select.position(7, 1, 7).add(select.position(10, 1, 3)), Direction.DOWN);
        scene.overlay().showText(85).text("Use speed boards to mark the approach to a crossing or another section with a reduced speed.")
                .pointAt(util.vector().topOf(speed)).placeNearTarget();
        scene.idle(95);
        scene.markAsFinished();
    }

    private static void crossing(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("level_crossing", "Automatic Level Crossings");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(0.48F);
        scene.setSceneOffsetY(-1.8F);
        scene.showBasePlate();
        var select = util.select();
        var first = util.grid().at(1, 1, 3);
        var second = util.grid().at(9, 1, 7);
        var track = select.fromTo(0, 1, 5, 10, 1, 5);
        var posts = select.position(first).add(select.position(second));
        scene.idle(10);
        scene.world().showSection(track, Direction.DOWN);
        scene.overlay().showText(75).text("Build a level road across a straight Create track.")
                .pointAt(util.vector().topOf(5, 1, 5)).placeNearTarget();
        scene.idle(85);
        scene.addKeyframe();
        scene.world().showSection(select.position(first), Direction.DOWN);
        scene.overlay().showText(90).text("Face the rails and place a post on the right side of the road.")
                .pointAt(util.vector().topOf(first)).placeNearTarget();
        scene.idle(100);
        scene.world().showSection(select.position(second), Direction.DOWN);
        scene.overlay().showText(80).text("Repeat from the opposite approach to cover the other lane.")
                .pointAt(util.vector().topOf(second)).placeNearTarget();
        scene.idle(90);
        scene.addKeyframe();
        scene.overlay().showOutline(PonderPalette.BLUE, "rail", track, 85);
        scene.overlay().showText(85).text("Each post detects the nearest perpendicular track up to six blocks behind it.")
                .pointAt(util.vector().topOf(1, 1, 5)).placeNearTarget();
        scene.idle(95);
        scene.overlay().showText(70).colored(PonderPalette.GREEN).text("A flashing white lamp means the crossing is clear.")
                .pointAt(util.vector().centerOf(first).add(0, 2.8, 0)).placeNearTarget();
        scene.idle(80);
        scene.addKeyframe();
        scene.world().modifyBlocks(posts, state -> state.setValue(CFRLevelCrossingBlock.POWERED, true), false);
        scene.overlay().showText(90).colored(PonderPalette.RED)
                .text("Trains trigger the lights, bell and redstone.")
                .pointAt(util.vector().centerOf(first).add(0, 3.2, 0)).placeNearTarget();
        scene.idle(20);
        animate(scene, true, first, second);
        scene.idle(50);
        var train = scene.world().showIndependentSection(select.fromTo(0, 2, 5, 2, 3, 5), Direction.WEST);
        scene.world().moveSection(train, new Vec3(8, 0, 0), 70);
        scene.idle(70);
        scene.world().hideIndependentSection(train, Direction.EAST);
        scene.idle(20);
        scene.addKeyframe();
        scene.world().modifyBlocks(posts, state -> state.setValue(CFRLevelCrossingBlock.POWERED, false), false);
        scene.overlay().showText(75).text("The barriers rise once the last carriage clears the crossing.")
                .pointAt(util.vector().topOf(first)).placeNearTarget();
        animate(scene, false, first, second);
        scene.idle(55);
        scene.addKeyframe();
        scene.overlay().showControls(util.vector().topOf(first), Pointing.DOWN, 45)
                .withItem(AllItems.WRENCH.asStack()).rightClick();
        scene.overlay().showText(95).text("Use a wrench to set the mode, barrier length, side and facing.")
                .pointAt(util.vector().centerOf(first)).placeNearTarget();
        scene.idle(45);
        scene.world().modifyBlocks(posts, state -> state.cycle(CFRLevelCrossingBlock.BARRIER), false);
        scene.idle(65);
        scene.addKeyframe();
        scene.world().modifyBlocks(posts, state -> state.cycle(CFRLevelCrossingBlock.BARRIER), false);
        scene.overlay().showControls(util.vector().topOf(second), Pointing.DOWN, 65)
                .withItem(AllItems.WRENCH.asStack()).rightClick();
        scene.overlay().showText(110)
                .text("Choose Link post in the wrench menu, then wrench another post. Linked posts share a warning and approach range.")
                .pointAt(util.vector().topOf(second)).placeNearTarget();
        scene.idle(120);
        scene.markAsFinished();
    }

    private static void crossingGroups(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("level_crossing_groups", "Linking Crossing Groups");
        scene.configureBasePlate(0, 0, 15);
        scene.scaleSceneView(0.39F);
        scene.setSceneOffsetY(-1.9F);
        scene.showBasePlate();

        var select = util.select();
        BlockPos nearLeft = util.grid().at(4, 1, 2);
        BlockPos nearRight = util.grid().at(11, 1, 2);
        BlockPos farLeft = util.grid().at(4, 1, 12);
        BlockPos farRight = util.grid().at(11, 1, 12);
        var nearPair = select.position(nearLeft).add(select.position(nearRight));
        var farPair = select.position(farLeft).add(select.position(farRight));
        var posts = nearPair.copy().add(farPair);
        var middleTrack = select.fromTo(0, 1, 7, 14, 1, 7);
        var allTracks = select.fromTo(0, 1, 4, 14, 1, 10);

        scene.idle(10);
        scene.world().showSection(allTracks, Direction.DOWN);
        scene.world().showSection(nearPair, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(farPair, Direction.DOWN);
        scene.overlay().showOutline(PonderPalette.BLUE, "first_pair", nearPair, 98);
        scene.overlay().showOutline(PonderPalette.INPUT, "second_pair", farPair, 98);
        scene.overlay().showText(98).text("Place one linked pair at each road approach, outside all three tracks.")
                .pointAt(util.vector().topOf(7, 1, 7)).placeNearTarget();
        scene.idle(110);

        scene.addKeyframe();
        scene.overlay().showControls(util.vector().topOf(nearLeft), Pointing.DOWN, 40)
                .withItem(AllItems.WRENCH.asStack()).rightClick();
        scene.overlay().showText(92).text("Open a post in the first pair with the wrench and choose Link post.")
                .pointAt(util.vector().centerOf(nearLeft).add(0, 2.4, 0)).placeNearTarget();
        scene.idle(104);

        scene.addKeyframe();
        scene.overlay().showControls(util.vector().topOf(farRight), Pointing.DOWN, 45)
                .withItem(AllItems.WRENCH.asStack()).rightClick();
        scene.overlay().showText(94).text("Right-click a post in the other pair with the wrench to merge the groups.")
                .pointAt(util.vector().centerOf(farRight)).placeNearTarget();
        scene.idle(105);
        scene.overlay().showOutline(PonderPalette.GREEN, "merged_posts", posts, 95);
        scene.overlay().showText(95).colored(PonderPalette.GREEN)
                .text("The menu shows 4 posts linked. The group uses the first pair's approach range.")
                .pointAt(util.vector().topOf(nearRight)).placeNearTarget();
        scene.idle(110);

        scene.addKeyframe();
        var train = scene.world().showIndependentSection(select.fromTo(0, 2, 7, 2, 3, 7), Direction.WEST);
        scene.overlay().showOutline(PonderPalette.BLUE, "middle_track", middleTrack, 95);
        scene.overlay().showText(125).text("A train approaching on the middle track lowers all four barriers.")
                .pointAt(util.vector().topOf(7, 1, 7)).placeNearTarget();
        scene.world().modifyBlocks(posts, state -> state.setValue(CFRLevelCrossingBlock.POWERED, true), false);
        scene.world().moveSection(train, new Vec3(3, 0, 0), 52);
        scene.idle(20);
        animate(scene, true, nearLeft, nearRight, farLeft, farRight);
        scene.idle(2);
        scene.world().moveSection(train, new Vec3(9, 0, 0), 85);
        scene.idle(85);
        scene.world().hideIndependentSection(train, Direction.EAST);
        scene.idle(20);

        scene.addKeyframe();
        scene.world().modifyBlocks(posts, state -> state.setValue(CFRLevelCrossingBlock.POWERED, false), false);
        scene.overlay().showText(90).text("All four barriers rise together after the train clears the crossing.")
                .pointAt(util.vector().centerOf(nearRight)).placeNearTarget();
        animate(scene, false, nearLeft, nearRight, farLeft, farRight);
        scene.idle(65);
        scene.markAsFinished();
    }

    private static void animate(SceneBuilder scene, boolean lowering, BlockPos... posts) {
        for (int tick = 1; tick <= 30; tick++) {
            float progress = (lowering ? tick : 30 - tick) / 30F;
            for (BlockPos post : posts) {
                scene.world().modifyBlockEntity(post, CFRLevelCrossingBlockEntity.class,
                        crossing -> crossing.setPreviewArm(progress));
            }
            scene.idle(1);
        }
    }
}
