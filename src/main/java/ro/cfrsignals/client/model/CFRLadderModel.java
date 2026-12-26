package ro.cfrsignals.client.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import ro.cfrsignals.block.CFRSignalPoleBlock;
import ro.cfrsignals.block.CFRSignalSupportBlock;
import ro.cfrsignals.registry.CFRBlocks;
import ro.cfrsignals.signal.CFRSignalAssembly;

/** Bakes each ladder section once per angle and distance from the top of the mast. */
public final class CFRLadderModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Integer> SECTIONS_ABOVE = new ModelProperty<>();
    private static final float SLOPE = 1.5F / 16;
    private final Map<Integer, List<BakedQuad>> sections = new ConcurrentHashMap<>();
    private final List<BakedQuad> ladder;
    private final boolean standalone;
    private final int rotation;

    private CFRLadderModel(BakedModel support, BakedModel ladder, int rotation) {
        super(support);
        standalone = support == ladder;
        this.ladder = ladder.getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null);
        this.rotation = rotation;
    }

    public static void register(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        BakedModel ladder = models.get(CFRSignalModels.LADDER_SEGMENT);
        for (var location : List.of(CFRSignalModels.LADDER_SEGMENT, CFRSignalModels.MECHANICAL_LADDER_SEGMENT)) {
            BakedModel model = models.get(location);
            models.put(location, new CFRLadderModel(model, model, 0));
        }
        for (var block : List.of(CFRBlocks.SIGNAL_BASE.get(), CFRBlocks.SIGNAL_POLE.get())) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                var location = BlockModelShaper.stateToModelLocation(state);
                int rotation = state.getValue(CFRSignalSupportBlock.FACING).getOpposite().get2DDataValue() * 2
                        + state.getValue(CFRSignalSupportBlock.ROTATION);
                models.put(location, new CFRLadderModel(models.get(location), ladder, rotation % 8));
            }
        }
    }

    private static int sectionsAbove(BlockGetter level, BlockPos position) {
        int count = 0;
        while (count < CFRSignalAssembly.MAX_POLES) {
            BlockPos above = position.above(count + 1);
            if (!(level.getBlockState(above).getBlock() instanceof CFRSignalPoleBlock)
                    && !CFRSignalAssembly.isInlineHead(level, above)) {
                break;
            }
            count++;
        }
        return count;
    }

    public static ModelData sectionData(BlockGetter level, BlockPos position) {
        return ModelData.builder().with(SECTIONS_ABOVE, sectionsAbove(level, position)).build();
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return data.derive().with(SECTIONS_ABOVE, sectionsAbove(level, pos)).build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random,
            ModelData data, RenderType type) {
        if (side != null) {
            return super.getQuads(state, side, random, data, type);
        }
        Integer above = data.get(SECTIONS_ABOVE);
        var section = sections.computeIfAbsent(above == null ? 0 : above, this::buildSection);
        if (standalone) {
            return section;
        }
        var result = new ArrayList<>(super.getQuads(state, side, random, data, type));
        result.addAll(section);
        return result;
    }

    private List<BakedQuad> buildSection(int above) {
        double radians = rotation * Math.PI / 4;
        float sin = (float) Math.sin(radians);
        float cos = (float) Math.cos(radians);
        List<BakedQuad> quads = new ArrayList<>(ladder.size());
        for (BakedQuad quad : ladder) {
            int[] vertices = quad.getVertices().clone();
            int stride = vertices.length / 4;
            for (int i = 0; i < vertices.length; i += stride) {
                float x = Float.intBitsToFloat(vertices[i]) - 0.5F;
                float y = Float.intBitsToFloat(vertices[i + 1]);
                float z = Float.intBitsToFloat(vertices[i + 2]);
                // Keep the inner ends of the supports on the mast. All other vertices lean together.
                z += ladderOffset(above, y, z);
                z -= 0.5F;
                vertices[i] = Float.floatToRawIntBits(0.5F + x * cos - z * sin);
                vertices[i + 2] = Float.floatToRawIntBits(0.5F + x * sin + z * cos);
            }
            Direction normal = quad.getDirection();
            if (normal.getAxis().isHorizontal()) {
                normal = Direction.fromYRot(normal.toYRot() + rotation * 45);
            }
            quads.add(new BakedQuad(vertices, quad.getTintIndex(), normal, quad.getSprite(), quad.isShade(), false));
        }
        return List.copyOf(quads);
    }

    static float ladderOffset(int above, float y, float z) {
        return z <= 9.25F / 16 ? 0 : (above + 1 - y) * SLOPE;
    }
}
