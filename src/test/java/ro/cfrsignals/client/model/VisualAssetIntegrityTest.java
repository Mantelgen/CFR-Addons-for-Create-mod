package ro.cfrsignals.client.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import ro.cfrsignals.block.CFRTracksideSignBlock.Kind;
import ro.cfrsignals.block.CFRTracksideSignBlock.Mount;
import ro.cfrsignals.config.CFRSignalConfiguration;
import ro.cfrsignals.config.CFRSignalConfiguration.SignalFamily;
import ro.cfrsignals.config.IdentificationPlatePosition;
import ro.cfrsignals.config.SignalMount;

final class VisualAssetIntegrityTest {
    private static final Path ASSET_ROOT = Path.of(
            "src", "main", "resources", "assets", "cfrsignals"
    );
    private static final Path MODEL_ROOT = ASSET_ROOT.resolve("models/block");
    private static final Path TEXTURE_ROOT = ASSET_ROOT.resolve("textures");
    private static final Pattern STANDALONE_MODEL = Pattern.compile("standalone\\(\"([^\"]+)\"\\)");

    @Test
    void tracksideBoardModelsMatchTheirTextPlanes() throws IOException {
        for (Kind kind : List.of(Kind.HALT, Kind.STATION, Kind.STATION_BLUE, Kind.GRADIENT, Kind.SPEED, Kind.PLATFORM)) {
            for (Mount mount : Mount.values()) {
                var plate = kind.plate(mount);
                String model = kind.getSerializedName() + "_board_" + mount.getSerializedName();
                for (String suffix : mount == Mount.POST ? List.of("", "_diagonal") : List.of("")) {
                    var elements = readJson(MODEL_ROOT.resolve("trackside/" + model + suffix + ".json"))
                            .getAsJsonArray("elements");
                    var face = elements.get(elements.size() - 1).getAsJsonObject();
                    var from = face.getAsJsonArray("from");
                    var to = face.getAsJsonArray("to");
                    assertEquals(8 - plate.width() / 2, from.get(0).getAsDouble(), model);
                    assertEquals(8 + plate.width() / 2, to.get(0).getAsDouble(), model);
                    assertEquals(plate.bottom(), from.get(1).getAsDouble(), model);
                    assertEquals(plate.top(), to.get(1).getAsDouble(), model);
                    assertEquals(mount.front, from.get(2).getAsDouble(), model);
                    assertEquals(mount.front + plate.depth(), to.get(2).getAsDouble(), model);
                    if (kind == Kind.HALT && mount == Mount.POST) {
                        var faces = face.getAsJsonObject("faces");
                        assertEquals(faces.get("north"), faces.get("south"), model);
                        for (int i = 0; i < elements.size() - 1; i++) {
                            var support = elements.get(i).getAsJsonObject();
                            assertTrue(support.getAsJsonArray("to").get(1).getAsDouble() <= plate.bottom(), model);
                        }
                    }
                }
            }
        }
    }

    @Test
    void roadWarningSymbolsStayInsideTheTriangle() throws IOException {
        for (String sign : List.of("barrier", "open")) {
            BufferedImage image = ImageIO.read(TEXTURE_ROOT.resolve("block/road_sign/" + sign + ".png").toFile());
            assertEquals(64, image.getWidth());
            assertEquals(64, image.getHeight());
            int symbolPixels = 0;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int pixel = image.getRGB(x, y);
                    if ((pixel >>> 24) == 0 || (pixel & 0xFFFFFF) >= 0x404040) {
                        continue;
                    }
                    symbolPixels++;
                    // The ivory face runs from (32, 13) to the base at y=53, leaving a margin for the symbol.
                    double halfWidth = (y - 13) * 23.0 / 40 - 2;
                    assertTrue(y <= 51 && Math.abs(x - 32) <= halfWidth, sign + " symbol at " + x + ", " + y);
                }
            }
            assertTrue(symbolPixels > 50, sign + " symbol is missing");
        }
    }

    @Test
    void signalHousingsAndVisorsHaveNoIntersectingCuboids() throws IOException {
        for (String part : List.of("two_light_backplate", "three_light_backplate", "tmv_backplate",
                "two_light_hoods", "three_light_hoods", "auxiliary_indicator_panel")) {
            JsonObject model = readJson(MODEL_ROOT.resolve("head/" + part + ".json"));
            JsonArray boxes = model.getAsJsonArray("elements");
            for (int first = 0; first < boxes.size(); first++) {
                for (int second = first + 1; second < boxes.size(); second++) {
                    boolean overlap = true;
                    for (int axis = 0; axis < 3; axis++) {
                        double start = Math.max(coordinate(model, first, "from", axis),
                                coordinate(model, second, "from", axis));
                        double end = Math.min(coordinate(model, first, "to", axis),
                                coordinate(model, second, "to", axis));
                        overlap &= end > start;
                    }
                    assertFalse(overlap, part + " elements " + first + " and " + second);
                }
            }
        }
    }

    @Test
    void signalLensesFollowCfrOrderInLitAndDarkModels() throws IOException {
        Map<String, Double> centers = Map.of(
                "three_light_lamp_yellow", 14.0,
                "three_light_lamp_green", 9.0,
                "three_light_lamp_red", 4.0,
                "lamp_green", 11.0,
                "lamp_red", 5.0,
                "shunting_lunar", 11.0,
                "shunting_blue", 5.0
        );
        for (var entry : centers.entrySet()) {
            for (String suffix : List.of("_lit", "_dark")) {
                Path path = MODEL_ROOT.resolve("head/" + entry.getKey() + suffix + ".json");
                var model = resolveModel(path, new HashSet<>());
                double lower = Double.POSITIVE_INFINITY;
                double upper = Double.NEGATIVE_INFINITY;
                for (JsonElement element : model.elements()) {
                    JsonObject part = element.getAsJsonObject();
                    lower = Math.min(lower, part.getAsJsonArray("from").get(1).getAsDouble());
                    upper = Math.max(upper, part.getAsJsonArray("to").get(1).getAsDouble());
                }
                assertEquals(entry.getValue(), (lower + upper) / 2, 0.001, path.toString());
            }
        }
    }

    @Test
    void everyRegisteredModelResolvesItsParentAndEveryFaceTexture() throws IOException {
        Path registrySource = Path.of(
                "src", "main", "java", "ro", "cfrsignals", "client", "model", "CFRSignalModels.java"
        );
        var matcher = STANDALONE_MODEL.matcher(Files.readString(registrySource, StandardCharsets.UTF_8));
        while (matcher.find()) {
            String modelId = matcher.group(1);
            Path modelPath = ASSET_ROOT.resolve("models").resolve(modelId + ".json");
            assertTrue(Files.isRegularFile(modelPath), () -> "Missing registered model " + modelPath);
            ResolvedModel model = resolveModel(modelPath, new HashSet<>());
            assertNotNull(model.elements(), () -> modelPath + " has no inherited or local elements");
            for (JsonElement value : model.elements()) {
                JsonObject faces = value.getAsJsonObject().getAsJsonObject("faces");
                for (var face : faces.entrySet()) {
                    String reference = face.getValue().getAsJsonObject().get("texture").getAsString();
                    String resolved = resolveTextureReference(model.textures(), reference, new HashSet<>());
                    assertFalse(resolved.startsWith("#"), () -> modelPath + " has unresolved " + reference);
                    if (resolved.startsWith("cfrsignals:")) {
                        Path texturePath = TEXTURE_ROOT.resolve(
                                resolved.substring("cfrsignals:".length()) + ".png"
                        );
                        assertTrue(Files.isRegularFile(texturePath), () -> modelPath + " misses " + texturePath);
                    }
                }
            }
        }
    }

    @Test
    void modelElementsStayWithinMinecraftBoundsAndReferenceExistingTextures() throws IOException {
        for (Path modelPath : filesWithExtension(MODEL_ROOT, ".json")) {
            JsonObject model = readJson(modelPath);
            JsonObject textures = model.getAsJsonObject("textures");
            if (textures != null) {
                for (var texture : textures.entrySet()) {
                    String reference = texture.getValue().getAsString();
                    if (!reference.startsWith("cfrsignals:")) {
                        continue;
                    }
                    String relativePath = reference.substring("cfrsignals:".length()) + ".png";
                    assertTrue(
                            Files.isRegularFile(TEXTURE_ROOT.resolve(relativePath)),
                            () -> modelPath + " references missing texture " + reference
                    );
                }
            }

            JsonArray elements = model.getAsJsonArray("elements");
            if (elements == null) {
                continue;
            }
            for (JsonElement value : elements) {
                JsonObject element = value.getAsJsonObject();
                JsonArray from = element.getAsJsonArray("from");
                JsonArray to = element.getAsJsonArray("to");
                assertEquals(3, from.size(), modelPath.toString());
                assertEquals(3, to.size(), modelPath.toString());
                for (int axis = 0; axis < 3; axis++) {
                    double minimum = from.get(axis).getAsDouble();
                    double maximum = to.get(axis).getAsDouble();
                    assertTrue(minimum >= -16.0D, () -> modelPath + " extends below -16");
                    assertTrue(maximum <= 32.0D, () -> modelPath + " extends above 32");
                    assertTrue(maximum > minimum, () -> modelPath + " has a zero-size element");
                }
            }
        }
    }

    @Test
    void standaloneGeometryCannotBeDirectionallyCulled() throws IOException {
        for (Path modelPath : filesWithExtension(MODEL_ROOT, ".json")) {
            String json = Files.readString(modelPath, StandardCharsets.UTF_8);
            assertFalse(json.contains("\"cullface\""), () -> modelPath + " declares cullface");
        }
    }

    @Test
    void texturesDecodeAndContainNoMissingTextureMagenta() throws IOException {
        for (Path texturePath : filesWithExtension(TEXTURE_ROOT.resolve("block"), ".png")) {
            BufferedImage image = ImageIO.read(texturePath.toFile());
            assertNotNull(image, () -> "Could not decode " + texturePath);
            assertTrue(isPowerOfTwo(image.getWidth()), () -> texturePath + " width is not power-of-two");
            assertTrue(isPowerOfTwo(image.getHeight()), () -> texturePath + " height is not power-of-two");
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int argb = image.getRGB(x, y);
                    int alpha = argb >>> 24;
                    int red = argb >>> 16 & 0xFF;
                    int green = argb >>> 8 & 0xFF;
                    int blue = argb & 0xFF;
                    boolean magentaFamily = alpha > 0
                            && red > green + 24
                            && blue > green + 24
                            && Math.abs(red - blue) < 64;
                    assertFalse(magentaFamily, () -> texturePath + " contains purple/magenta pixels");
                }
            }
        }
    }

    @Test
    void blackSignalSurfacesAreStrictlyNeutralGrayscale() throws IOException {
        List<Path> blackTextures = List.of(
                TEXTURE_ROOT.resolve("block/signal/backplate.png"),
                TEXTURE_ROOT.resolve("block/signal/hood.png"),
                TEXTURE_ROOT.resolve("block/mechanical/blackened_housing.png")
        );
        for (Path texturePath : blackTextures) {
            BufferedImage image = ImageIO.read(texturePath.toFile());
            assertNotNull(image, () -> "Could not decode " + texturePath);
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int argb = image.getRGB(x, y);
                    int red = argb >>> 16 & 0xFF;
                    int green = argb >>> 8 & 0xFF;
                    int blue = argb & 0xFF;
                    assertTrue(
                            red == green && green == blue,
                            () -> texturePath + " contains a colored undertone"
                    );
                }
            }
        }
    }

    @Test
    void mechanicalModelsUseDedicatedMechanicalMaterials() throws IOException {
        List<Path> mechanicalModels = filesWithExtension(MODEL_ROOT.resolve("mechanical"), ".json");
        mechanicalModels = Stream.concat(
                mechanicalModels.stream(),
                Stream.of(
                        MODEL_ROOT.resolve("mast/mechanical_red_segment.json"),
                        MODEL_ROOT.resolve("mast/mechanical_white_segment.json")
                )
        ).toList();

        for (Path modelPath : mechanicalModels) {
            JsonObject textures = readJson(modelPath).getAsJsonObject("textures");
            assertNotNull(textures, () -> modelPath + " has no explicit mechanical textures");
            for (var texture : textures.entrySet()) {
                assertTrue(
                        texture.getValue().getAsString().startsWith("cfrsignals:block/mechanical/"),
                        () -> modelPath + " uses generic material " + texture.getValue()
                );
            }
        }
    }

    @Test
    void outOfBoundsSignalComponentsCannotSampleOutsideTheirTextureSprites() throws IOException {
        List<Path> modelPaths = List.of(
                MODEL_ROOT.resolve("head/three_light_backplate.json"),
                MODEL_ROOT.resolve("head/auxiliary_indicator_panel.json"),
                MODEL_ROOT.resolve("mechanical/semaphore_arm.json"),
                MODEL_ROOT.resolve("mechanical/semaphore_arm_extension.json"),
                MODEL_ROOT.resolve("mechanical/semaphore_arm_end.json"),
                MODEL_ROOT.resolve("mechanical/semaphore_mechanism_housing.json"),
                MODEL_ROOT.resolve("mount/overhead_hanger.json"),
                MODEL_ROOT.resolve("mount/mechanical_bridge_pedestal.json")
        );
        for (Path modelPath : modelPaths) {
            JsonObject model = readJson(modelPath);
            for (JsonElement value : model.getAsJsonArray("elements")) {
                JsonObject element = value.getAsJsonObject();
                JsonArray from = element.getAsJsonArray("from");
                JsonArray to = element.getAsJsonArray("to");
                boolean outsideVanillaBounds = false;
                for (int axis = 0; axis < 3; axis++) {
                    outsideVanillaBounds |= from.get(axis).getAsDouble() < 0.0D;
                    outsideVanillaBounds |= to.get(axis).getAsDouble() > 16.0D;
                }
                if (!outsideVanillaBounds) {
                    continue;
                }
                JsonObject faces = element.getAsJsonObject("faces");
                for (var face : faces.entrySet()) {
                    assertTrue(
                            face.getValue().getAsJsonObject().has("uv"),
                            () -> modelPath + " has out-of-bounds geometry with implicit UVs"
                    );
                    for (JsonElement component : face.getValue().getAsJsonObject().getAsJsonArray("uv")) {
                        double uv = component.getAsDouble();
                        assertTrue(uv >= 0 && uv <= 16, () -> modelPath + " samples outside its sprite");
                    }
                }
            }
        }
    }

    @Test
    void signalHousingsKeepEnoughDepthForVeryCloseObliqueViews() throws IOException {
        List<Path> housingModels = List.of(
                MODEL_ROOT.resolve("head/two_light_backplate.json"),
                MODEL_ROOT.resolve("head/three_light_backplate.json"),
                MODEL_ROOT.resolve("head/tmv_backplate.json"),
                MODEL_ROOT.resolve("mechanical/semaphore_mechanism_housing.json")
        );
        for (Path modelPath : housingModels) {
            JsonObject model = readJson(modelPath);
            double front = minimumCoordinate(model, "from", 2);
            double rear = maximumCoordinate(model, "to", 2);
            assertTrue(
                    rear - front >= 4.0D,
                    () -> modelPath + " is too thin for stable close-angle rendering"
            );
        }
    }

    @Test
    void modularSemaphoreArmHasNoSegmentGap() throws IOException {
        JsonObject root = readJson(MODEL_ROOT.resolve("mechanical/semaphore_arm.json"));
        JsonObject extension = readJson(MODEL_ROOT.resolve("mechanical/semaphore_arm_extension.json"));
        JsonObject end = readJson(MODEL_ROOT.resolve("mechanical/semaphore_arm_end.json"));

        double rootBodyEnd = coordinate(root, 0, "to", 0);
        double extensionBodyStart = coordinate(extension, 0, "from", 0) + 8.0D;
        double extensionBodyEnd = coordinate(extension, 0, "to", 0) + 8.0D;
        double roundEndStart = minimumCoordinate(end, "from", 0) + 8.0D;

        assertEquals(rootBodyEnd, extensionBodyStart, 0.000001D);
        assertEquals(extensionBodyEnd, roundEndStart, 0.000001D);

        assertEquals(coordinate(root, 1, "to", 0), coordinate(extension, 1, "from", 0) + 8.0D);
        for (String boundary : List.of("from", "to")) {
            assertEquals(coordinate(root, 1, boundary, 1), coordinate(extension, 1, boundary, 1));
            assertEquals(coordinate(root, 1, boundary, 2), coordinate(extension, 1, boundary, 2));
        }
        for (JsonObject paint : List.of(
                root.getAsJsonArray("elements").get(1).getAsJsonObject(),
                extension.getAsJsonArray("elements").get(1).getAsJsonObject(),
                end.getAsJsonArray("elements").get(6).getAsJsonObject()
        )) {
            for (String side : List.of("north", "south")) {
                assertEquals("#white", paint.getAsJsonObject("faces").getAsJsonObject(side)
                        .get("texture").getAsString());
            }
        }
    }

    @Test
    void identificationPlateFaceIsForwardOfBodyAndMountReachesMast() throws IOException {
        JsonObject plate = readJson(MODEL_ROOT.resolve("attachments/identification_plate.json"));
        double bodyFront = coordinate(plate, 0, "from", 2);
        double faceFront = coordinate(plate, 1, "from", 2);
        double mountRear = maximumCoordinate(plate, "to", 2);

        assertTrue(faceFront < bodyFront, "Painted plate face must sit in front of its body");
        assertTrue(CFRSignalVisualLayout.identificationTextOffsetZ() < faceFront / 16.0D);
        assertTrue(mountRear >= 9.25D, "Plate bracket must reach the mast depth");
    }

    @Test
    void wallBracketTouchesWallAndReachesSignalHead() throws IOException {
        JsonObject bracket = readJson(MODEL_ROOT.resolve("mount/wall_bracket.json"));

        assertEquals(16.0D, maximumCoordinate(bracket, "to", 2));
        double shiftedHeadSpineRear = 11.25D
                + CFRSignalVisualLayout.headForwardOffsetZ() * 16.0D;
        assertTrue(minimumCoordinate(bracket, "from", 2) <= shiftedHeadSpineRear);
    }

    @Test
    void cantileverHangerOverlapsScaledTwoLightHeadAndBeam() throws IOException {
        JsonObject hanger = readJson(MODEL_ROOT.resolve("mount/overhead_hanger.json"));
        JsonObject head = readJson(MODEL_ROOT.resolve("head/two_light_backplate.json"));
        JsonObject beam = readJson(MODEL_ROOT.resolve("mount/overhead_beam_segment.json"));

        double collarBottom = coordinate(hanger, 1, "from", 1);
        var layout = CFRSignalVisualLayout.headLayout(CFRSignalConfiguration.defaults().withMount(SignalMount.CANTILEVER));
        double scaledHeadTop = layout.originY() * 16 + maximumCoordinate(head, "to", 1) * layout.scale();
        assertTrue(collarBottom <= scaledHeadTop, "Hanger collar must overlap the scaled head");

        double hangerTop = maximumCoordinate(hanger, "to", 1);
        double beamBottomInHeadCoordinates = minimumCoordinate(beam, "from", 1) + 16.0D;
        assertTrue(hangerTop >= beamBottomInHeadCoordinates, "Hanger must reach the overhead beam");
    }

    @Test
    void mechanicalBridgePedestalConnectsBeamAndSemaphoreAboveIt() throws IOException {
        JsonObject pedestal = readJson(MODEL_ROOT.resolve("mount/mechanical_bridge_pedestal.json"));
        JsonObject housing = readJson(MODEL_ROOT.resolve("mechanical/semaphore_mechanism_housing.json"));
        JsonObject beam = readJson(MODEL_ROOT.resolve("mount/overhead_beam_segment.json"));

        double housingPivotY = 12.0D;
        double scaledHousingBottom = housingPivotY
                + (minimumCoordinate(housing, "from", 1) - housingPivotY)
                * CFRSignalVisualLayout.mechanicalSemaphoreScale();
        assertTrue(maximumCoordinate(pedestal, "to", 1) >= scaledHousingBottom,
                "Mechanical pedestal must overlap the semaphore housing");

        double beamTopInHeadCoordinates = maximumCoordinate(beam, "to", 1) - 16.0D;
        assertTrue(minimumCoordinate(pedestal, "from", 1) <= beamTopInHeadCoordinates,
                "Mechanical pedestal must meet the bridge beam below the signal");
    }

    @Test
    void cantileverIdentificationPlateMountReachesTheSignalHousing() throws IOException {
        JsonObject plate = readJson(MODEL_ROOT.resolve("attachments/identification_plate.json"));
        for (var family : List.of(SignalFamily.TWO_LIGHT, SignalFamily.THREE_LIGHT, SignalFamily.TMV)) {
            var config = CFRSignalConfiguration.defaults().withFamily(family).withMount(SignalMount.CANTILEVER)
                    .withIdentificationPlatePosition(IdentificationPlatePosition.LOW);
            double lowPlateTop = CFRSignalVisualLayout.plateOffset(config)
                    + maximumCoordinate(plate, "to", 1) * CFRSignalVisualLayout.plateScale(config.mount()) / 16;
            assertTrue(lowPlateTop >= CFRSignalVisualLayout.headLayout(config).bottom(),
                    "Even the low bridge plate position must remain attached to the signal");
        }
    }

    @Test
    void crossingAttachmentsResolveAllPaintAndMetalTextures() throws IOException {
        for (Path path : filesWithExtension(MODEL_ROOT.resolve("crossing"), ".json")) {
            var model = resolveModel(path, new HashSet<>());
            for (JsonElement element : model.elements()) {
                for (var face : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                    var texture = face.getValue().getAsJsonObject().get("texture").getAsString();
                    assertFalse(resolveTextureReference(model.textures(), texture, new HashSet<>()).startsWith("#"),
                            () -> path + " has an unresolved texture " + texture);
                }
            }
        }
    }

    @Test
    void creativeInventoryItemsUseFittedThreeDimensionalModels() throws IOException {
        for (String id : List.of("signal_base", "signal_pole", "signal_bridge_beam", "signal_controller",
                "level_crossing", "crossbuck", "catenary_base", "catenary_mast", "catenary_cantilever",
                "catenary_double_cantilever", "catenary_gantry_beam", "catenary_gantry_hanger")) {
            JsonObject item = readJson(ASSET_ROOT.resolve("models/item/" + id + ".json"));
            assertNotNull(item.getAsJsonObject("display").getAsJsonObject("gui"), id);
            assertTrue(hasInventoryGeometry(item, new HashSet<>()), id + " lacks 3D geometry");
        }
    }

    private static boolean hasInventoryGeometry(JsonObject model, Set<String> parents) throws IOException {
        JsonArray elements = model.getAsJsonArray("elements");
        if (elements != null) {
            return !elements.isEmpty();
        }
        JsonObject children = model.getAsJsonObject("children");
        if (children != null) {
            for (JsonElement child : children.asMap().values()) {
                if (!hasInventoryGeometry(child.getAsJsonObject(), parents)) {
                    return false;
                }
            }
            return !children.isEmpty();
        }
        if (!model.has("parent")) {
            return false;
        }
        String parent = model.get("parent").getAsString();
        if (!parent.startsWith("cfrsignals:") || !parents.add(parent)) {
            return false;
        }
        Path path = ASSET_ROOT.resolve("models").resolve(parent.substring("cfrsignals:".length()) + ".json");
        boolean hasGeometry = hasInventoryGeometry(readJson(path), parents);
        parents.remove(parent);
        return hasGeometry;
    }

    @Test
    void legacySignalWrenchInheritsCreateWrenchModel() throws IOException {
        JsonObject wrench = readJson(ASSET_ROOT.resolve("models/item/signal_wrench.json"));
        assertEquals("create:item/wrench", wrench.get("parent").getAsString());
    }

    @Test
    void inlineSemaphoreProjectsForwardButStillTouchesPole() throws IOException {
        JsonObject housing = readJson(MODEL_ROOT.resolve("mechanical/semaphore_mechanism_housing.json"));
        JsonObject mast = readJson(MODEL_ROOT.resolve("mast/segment.json"));

        double offset = CFRSignalVisualLayout.mechanicalInlineForwardOffsetZ() * 16.0D;
        double projectedHousingRear = maximumCoordinate(housing, "to", 2) + offset;
        double mastFront = minimumCoordinate(mast, "from", 2);
        double mastRear = maximumCoordinate(mast, "to", 2);

        assertTrue(minimumCoordinate(housing, "from", 2) + offset < mastFront,
                "The semaphore housing must project in front of the inline pole");
        assertTrue(projectedHousingRear >= mastFront && projectedHousingRear <= mastRear,
                "The housing rear edge must remain attached to the inline pole");
    }

    @Test
    void wallIdentificationPlateHasContinuousSupport() throws IOException {
        JsonObject plate = readJson(MODEL_ROOT.resolve("attachments/identification_plate.json"));
        JsonObject support = readJson(MODEL_ROOT.resolve("mount/wall_plate_bracket.json"));

        double scaledPlateRear = 8.0D + (maximumCoordinate(plate, "to", 2) - 8.0D) * 0.85D;
        assertTrue(minimumCoordinate(support, "from", 2) <= scaledPlateRear);
        assertEquals(16.0D, maximumCoordinate(support, "to", 2));
        assertTrue(
                maximumCoordinate(support, "to", 1) >= 4.5D,
                "Wall support must reach the scaled identification-plate mount"
        );
    }

    private static List<Path> filesWithExtension(Path root, String extension) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(extension))
                    .sorted()
                    .toList();
        }
    }

    private static JsonObject readJson(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static ResolvedModel resolveModel(Path modelPath, Set<Path> resolving) throws IOException {
        Path normalized = modelPath.normalize();
        assertTrue(resolving.add(normalized), () -> "Model parent cycle at " + normalized);
        JsonObject model = readJson(normalized);
        Map<String, String> textures = new HashMap<>();
        JsonArray elements = null;
        if (model.has("parent")) {
            String parent = model.get("parent").getAsString();
            if (parent.startsWith("cfrsignals:")) {
                Path parentPath = ASSET_ROOT.resolve("models").resolve(
                        parent.substring("cfrsignals:".length()) + ".json"
                );
                assertTrue(Files.isRegularFile(parentPath), () -> normalized + " misses parent " + parentPath);
                ResolvedModel inherited = resolveModel(parentPath, resolving);
                textures.putAll(inherited.textures());
                elements = inherited.elements();
            }
        }
        JsonObject localTextures = model.getAsJsonObject("textures");
        if (localTextures != null) {
            for (var texture : localTextures.entrySet()) {
                textures.put(texture.getKey(), texture.getValue().getAsString());
            }
        }
        if (model.has("elements")) {
            elements = model.getAsJsonArray("elements");
        }
        resolving.remove(normalized);
        return new ResolvedModel(Map.copyOf(textures), elements);
    }

    private static String resolveTextureReference(
            Map<String, String> textures,
            String reference,
            Set<String> resolving
    ) {
        String resolved = reference;
        while (resolved.startsWith("#")) {
            String key = resolved.substring(1);
            assertTrue(resolving.add(key), () -> "Texture variable cycle at #" + key);
            String next = textures.get(key);
            assertNotNull(next, () -> "Missing texture variable #" + key);
            resolved = next;
        }
        return resolved;
    }

    private record ResolvedModel(Map<String, String> textures, JsonArray elements) {
    }

    private static double coordinate(JsonObject model, int element, String endpoint, int axis) {
        return model.getAsJsonArray("elements")
                .get(element)
                .getAsJsonObject()
                .getAsJsonArray(endpoint)
                .get(axis)
                .getAsDouble();
    }

    private static double minimumCoordinate(JsonObject model, String endpoint, int axis) {
        double minimum = Double.POSITIVE_INFINITY;
        for (JsonElement element : model.getAsJsonArray("elements")) {
            minimum = Math.min(
                    minimum,
                    element.getAsJsonObject().getAsJsonArray(endpoint).get(axis).getAsDouble()
            );
        }
        return minimum;
    }

    private static double maximumCoordinate(JsonObject model, String endpoint, int axis) {
        double maximum = Double.NEGATIVE_INFINITY;
        for (JsonElement element : model.getAsJsonArray("elements")) {
            maximum = Math.max(
                    maximum,
                    element.getAsJsonObject().getAsJsonArray(endpoint).get(axis).getAsDouble()
            );
        }
        return maximum;
    }

    private static boolean isPowerOfTwo(int value) {
        return value > 0 && (value & value - 1) == 0;
    }
}
