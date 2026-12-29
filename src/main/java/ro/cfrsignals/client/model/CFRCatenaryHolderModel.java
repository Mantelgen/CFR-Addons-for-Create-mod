package ro.cfrsignals.client.model;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import ro.cfrsignals.block.CFRCatenarySocket;

public final class CFRCatenaryHolderModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Vec3> OFFSET = new ModelProperty<>();
    private final Map<Vec3, List<BakedQuad>> shifted = new ConcurrentHashMap<>();

    private CFRCatenaryHolderModel(BakedModel original) {
        super(original);
    }

    public static void register(ModelEvent.ModifyBakingResult event) {
        var id = ResourceLocation.fromNamespaceAndPath("electroenergetics", "catenary_holder");
        BuiltInRegistries.BLOCK.getOptional(id).ifPresent(holder -> {
            for (BlockState state : holder.getStateDefinition().getPossibleStates()) {
                var location = BlockModelShaper.stateToModelLocation(state);
                event.getModels().computeIfPresent(location, (key, model) -> new CFRCatenaryHolderModel(model));
            }
        });
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        var original = super.getModelData(level, pos, state, data);
        Vec3 offset = CFRCatenarySocket.offsetAt(level, pos);
        return offset.equals(Vec3.ZERO) ? original : original.derive().with(OFFSET, offset).build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data,
            RenderType type) {
        Vec3 offset = data.get(OFFSET);
        if (offset == null || side != null) {
            return super.getQuads(state, side, random, data, type);
        }
        return shifted.computeIfAbsent(offset, delta -> super.getQuads(state, null, random, data, type)
                .stream().map(quad -> translate(quad, delta)).toList());
    }

    private static BakedQuad translate(BakedQuad quad, Vec3 offset) {
        int[] vertices = quad.getVertices().clone();
        int stride = vertices.length / 4;
        for (int i = 0; i < vertices.length; i += stride) {
            vertices[i] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[i]) + (float) offset.x);
            vertices[i + 1] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[i + 1]) + (float) offset.y);
            vertices[i + 2] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[i + 2]) + (float) offset.z);
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(),
                quad.hasAmbientOcclusion());
    }
}
