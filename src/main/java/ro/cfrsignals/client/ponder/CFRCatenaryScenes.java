package ro.cfrsignals.client.ponder;

import com.simibubi.create.AllItems;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import ro.cfrsignals.block.CFRCatenaryBlock;
import ro.cfrsignals.block.CFRCatenarySocket;
import ro.cfrsignals.blockentity.CFRCantileverBlockEntity;
import ro.cfrsignals.blockentity.CFRCantileverBlockEntity.Arm;
import ro.cfrsignals.registry.CFRBlocks;
import ro.cfrsignals.registry.CFRItems;

final class CFRCatenaryScenes {
    private CFRCatenaryScenes() {
    }

    static void cantilever(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("catenary_cantilever", "Build and Adjust a Cantilever");
        CFRPonderPlugin.showBase(scene, 11, 0.50F);
        var narration = new CFRPonderNarration(scene);
        var select = util.select();
        var base = util.grid().at(5, 1, 4);
        var arm = base.above(4);
        var doubleBase = util.grid().at(5, 1, 5);
        var doubleArm = doubleBase.above(4);
        var trackCentre = util.grid().at(5, 1, 8);

        narration.idle(12);
        scene.world().showSection(select.fromTo(0, 1, 8, 10, 1, 8), Direction.DOWN);
        narration.step(82, "Face the rails to place the Catenary Base. Stack mast sections on top.");
        scene.world().showSection(select.position(base), Direction.DOWN);
        for (int height = 1; height <= 3; height++) {
            narration.idle(13);
            scene.world().showSection(select.position(base.above(height)), Direction.DOWN);
        }

        narration.step(84, "Cap the mast with a Cantilever. Leave two blocks clear above its placement block.");
        click(narration, util.vector().topOf(arm.below()), CFRItems.CATENARY_CANTILEVER.get().getDefaultInstance());
        narration.idle(23);
        scene.world().showSection(select.position(arm), Direction.DOWN);

        narration.step(106, "Right-click with an empty hand to extend by half a block. Aim the tip over the track centre.");
        scene.overlay().showOutline(PonderPalette.BLUE, "track_centre", select.position(trackCentre), 106);
        click(narration, util.vector().centerOf(arm), ItemStack.EMPTY);
        narration.idle(23);
        scene.world().modifyBlock(arm, state -> state.setValue(CFRCatenaryBlock.REACH, 7), false);
        narration.idle(24);
        scene.world().modifyBlock(arm, state -> state.setValue(CFRCatenaryBlock.REACH, 8), false);
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().centerOf(trackCentre),
                Vec3.atBottomCenterOf(arm.offset(0, 1, 4)), 48);

        narration.step(105, "Sneak-right-click with an empty hand to shorten. Wrench the mast to turn the whole column 45°.");
        narration.controls(util.vector().centerOf(arm), Pointing.LEFT, 38).rightClick().whileSneaking();
        narration.idle(24);
        scene.world().modifyBlock(arm, state -> state.setValue(CFRCatenaryBlock.REACH, 7), false);
        narration.idle(22);
        click(narration, util.vector().centerOf(base.above(2)), AllItems.WRENCH.asStack());
        narration.idle(19);
        scene.world().modifyBlocks(select.fromTo(base, arm), state -> state.setValue(CFRCatenaryBlock.ROTATION, 3), false);

        narration.step(96, "For two tracks, put a Double Cantilever between them. Adjust each long arm separately.");
        scene.world().hideSection(select.fromTo(base, arm), Direction.DOWN);
        narration.idle(14);
        scene.world().showSection(select.fromTo(0, 1, 1, 10, 1, 1), Direction.DOWN);
        scene.world().showSection(select.fromTo(doubleBase, doubleArm), Direction.DOWN);
        var railEnds = select.position(util.grid().at(5, 1, 1)).add(select.position(trackCentre));
        scene.overlay().showOutline(PonderPalette.BLUE, "double_track_centres", railEnds, 68);

        narration.step(95, "Sneak-right-click a mast section with an empty hand to hang the counterweights at that height.");
        var anchor = doubleBase.above();
        narration.controls(util.vector().centerOf(anchor), Pointing.DOWN, 46).rightClick().whileSneaking();
        narration.idle(23);
        scene.world().modifyBlocks(select.fromTo(anchor, doubleArm),
                state -> state.setValue(CFRCatenaryBlock.COUNTERWEIGHTED, true), false);
        scene.world().modifyBlock(anchor, state -> state.setValue(CFRCatenaryBlock.WEIGHT_STACK, true), false);
        narration.finish();
    }

    static void gantry(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("catenary_gantry", "Span Several Tracks with a Gantry");
        CFRPonderPlugin.showBase(scene, 13, 0.43F);
        var narration = new CFRPonderNarration(scene);
        var select = util.select();
        var nearFoot = util.grid().at(6, 1, 0);
        var farFoot = util.grid().at(6, 1, 12);
        var nearCap = nearFoot.above(5);
        var farCap = farFoot.above(5);
        var middleHanger = nearCap.south(6);
        var hangers = select.position(nearCap.south(3)).add(select.position(middleHanger))
                .add(select.position(nearCap.south(9)));

        narration.idle(12);
        scene.world().showSection(select.fromTo(0, 1, 3, 12, 1, 9), Direction.DOWN);
        narration.step(94, "Build two equal masts. Leave two clear blocks between each mast and the outer rail block.");
        scene.world().showSection(select.fromTo(nearFoot, nearCap.below()).add(select.fromTo(farFoot, farCap.below())),
                Direction.DOWN);

        narration.step(87, "Join the tops with Gantry Beams. Leave a space above each track for a hanger.");
        click(narration, util.vector().topOf(nearCap.below()), CFRItems.CATENARY_GANTRY_BEAM.get().getDefaultInstance());
        narration.idle(24);
        scene.world().showSection(select.fromTo(nearCap, farCap).substract(hangers), Direction.DOWN);

        narration.step(80, "Place one Gantry Hanger directly over the centre of each track.");
        click(narration, util.vector().centerOf(middleHanger), CFRItems.CATENARY_GANTRY_HANGER.get().getDefaultInstance());
        narration.idle(21);
        scene.world().showSection(hangers, Direction.DOWN);
        for (BlockPos hanger : hangers) {
            scene.overlay().showLine(PonderPalette.BLUE, Vec3.atBottomCenterOf(hanger.below()),
                    util.vector().centerOf(hanger.atY(1)), 52);
        }

        narration.step(114, "Fit an Electro Energetics Catenary Holder to each hanger. Wire to the next gantry along the same track.");
        var holder = optionalItem("catenary_holder");
        clickOptional(narration, util.vector().centerOf(middleHanger), holder);
        narration.idle(24);
        for (BlockPos hanger : hangers) {
            showHolder(scene, util, hanger.below(), holder);
            scene.overlay().showOutline(PonderPalette.BLUE, hanger, select.position(hanger.below()), 76);
        }
        narration.finish();
    }

    static void wiring(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("catenary_wiring", "Connect Overhead Wires");
        CFRPonderPlugin.showBase(scene, 11, 0.46F);
        var narration = new CFRPonderNarration(scene);
        var select = util.select();
        var first = util.grid().at(2, 5, 4);
        var next = util.grid().at(5, 5, 4);
        var last = util.grid().at(8, 5, 4);
        var firstSocket = Vec3.atBottomCenterOf(first.offset(0, 1, 4));
        var nextSocket = Vec3.atBottomCenterOf(next.offset(0, 1, 4));
        var lastSocket = Vec3.atBottomCenterOf(last.offset(0, 1, 4));
        var firstUpper = CFRCatenarySocket.forAuxiliaryArm(first, CFRBlocks.CATENARY_CANTILEVER
                .get().defaultBlockState().setValue(CFRCatenaryBlock.ROTATION, 2));
        Vec3 firstShortTip = firstUpper.pos().getBottomCenter().add(firstUpper.offset());
        Vec3 nextShortTip = firstShortTip.add(next.getX() - first.getX(), 0, 0);
        var decorative = CFRItems.WIRE_SPOOL.get().getDefaultInstance();
        var holder = optionalItem("catenary_holder");
        var copper = optionalItem("copper_wire_spool");

        narration.idle(12);
        scene.world().showSection(select.fromTo(0, 1, 8, 10, 1, 8), Direction.DOWN);
        scene.world().showSection(select.fromTo(first.below(4), first).add(select.fromTo(next.below(4), next))
                .add(select.fromTo(last.below(4), last)), Direction.DOWN);
        narration.step(88, "Right-click two long arms with the CFR Decorative Wire Spool to connect a span.");
        click(narration, firstSocket, decorative);
        click(narration, nextSocket, decorative);
        narration.idle(18);
        toggleSpan(scene, first, next, Arm.MAIN);

        narration.step(84, "The CFR spool remembers the last arm. Click the third pole to continue the line.");
        click(narration, lastSocket, decorative);
        narration.idle(19);
        toggleSpan(scene, next, last, Arm.MAIN);

        narration.step(91, "To finish a line, click a block away from the arms. Click two short arms to run a single wire.");
        click(narration, util.vector().topOf(util.grid().at(4, 0, 6)), decorative);
        click(narration, firstShortTip, decorative);
        click(narration, nextShortTip, decorative);
        narration.idle(18);
        toggleSpan(scene, first, next, Arm.UPPER);

        narration.step(105, "For powered catenary, use Create: Electro Energetics. Fit a Catenary Holder on each arm.");
        toggleSpan(scene, first, next, Arm.MAIN);
        toggleSpan(scene, next, last, Arm.MAIN);
        toggleSpan(scene, first, next, Arm.UPPER);
        clickOptional(narration, firstSocket, holder);
        narration.idle(24);
        for (Vec3 point : new Vec3[]{firstSocket, nextSocket, lastSocket}) {
            showHolder(scene, util, BlockPos.containing(point), holder);
        }
        var sockets = select.position(BlockPos.containing(firstSocket)).add(select.position(BlockPos.containing(nextSocket)))
                .add(select.position(BlockPos.containing(lastSocket)));
        scene.overlay().showOutline(PonderPalette.BLUE, "wire_sockets", sockets, 36);
        narration.idle(36);

        narration.step(99, "Use the Copper Wire Spool on two holders. Select the middle holder again before clicking the third.");
        clickOptional(narration, firstSocket, copper);
        clickOptional(narration, nextSocket, copper);
        narration.idle(18);
        showCopperSpan(scene, firstSocket, nextSocket, 104);
        clickOptional(narration, nextSocket, copper);
        clickOptional(narration, lastSocket, copper);
        narration.idle(18);
        showCopperSpan(scene, nextSocket, lastSocket, 28);
        narration.idle(28);

        narration.step(117, "For a powered auxiliary wire, fit holders to the short upper arms, then connect them with the copper spool.");
        clickOptional(narration, firstShortTip, holder);
        clickOptional(narration, nextShortTip, holder);
        clickOptional(narration, firstShortTip, copper);
        clickOptional(narration, nextShortTip, copper);
        narration.idle(18);
        scene.overlay().showLine(PonderPalette.OUTPUT, firstShortTip, nextShortTip, 47);
        narration.idle(47);
        narration.finish();
    }

    private static void toggleSpan(SceneBuilder scene, BlockPos first, BlockPos last, Arm arm) {
        scene.addInstruction(ponder -> {
            if (ponder.getWorld().getBlockEntity(first) instanceof CFRCantileverBlockEntity start
                    && ponder.getWorld().getBlockEntity(last) instanceof CFRCantileverBlockEntity end) {
                start.toggle(arm, end, arm);
            }
        });
    }

    private static ItemStack optionalItem(String name) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("electroenergetics", name))
                .map(item -> item.getDefaultInstance()).orElse(ItemStack.EMPTY);
    }

    private static void showHolder(SceneBuilder scene, SceneBuildingUtil util, BlockPos pos, ItemStack holder) {
        if (holder.getItem() instanceof BlockItem blockItem) {
            scene.world().setBlock(pos, blockItem.getBlock().defaultBlockState(), false);
            scene.world().showSection(util.select().position(pos), Direction.DOWN);
        }
    }

    private static void showCopperSpan(SceneBuilder scene, Vec3 first, Vec3 last, int duration) {
        var top = new Vec3(0, 1.5, 0);
        var middle = first.lerp(last, 0.5);
        var messenger = middle.add(0, 1.24, 0);
        scene.overlay().showLine(PonderPalette.OUTPUT, first, last, duration);
        scene.overlay().showLine(PonderPalette.OUTPUT, first.add(top), messenger, duration);
        scene.overlay().showLine(PonderPalette.OUTPUT, messenger, last.add(top), duration);
        scene.overlay().showLine(PonderPalette.OUTPUT, middle, messenger, duration);
    }

    private static void click(CFRPonderNarration narration, Vec3 point, ItemStack item) {
        narration.controls(point, Pointing.DOWN, 26).withItem(item).rightClick();
    }

    private static void clickOptional(CFRPonderNarration narration, Vec3 point, ItemStack item) {
        if (!item.isEmpty()) {
            click(narration, point, item);
        }
    }
}
