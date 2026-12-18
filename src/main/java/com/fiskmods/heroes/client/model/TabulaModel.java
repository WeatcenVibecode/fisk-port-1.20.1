package com.fiskmods.heroes.client.model;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parsed Tabula ({@code .tbl}) model convertible into a Minecraft 1.20.1 {@link ModelPart} tree.
 */
public final class TabulaModel {
    private final String modelName;
    private final String authorName;
    private final int projVersion;
    private final int textureWidth;
    private final int textureHeight;
    private final float[] scale;
    private final List<TabulaCube> rootCubes;
    @Nullable
    private final byte[] embeddedTexturePng;

    public TabulaModel(
            String modelName,
            String authorName,
            int projVersion,
            int textureWidth,
            int textureHeight,
            float[] scale,
            List<TabulaCube> rootCubes,
            @Nullable byte[] embeddedTexturePng
    ) {
        this.modelName = modelName;
        this.authorName = authorName;
        this.projVersion = projVersion;
        this.textureWidth = Math.max(1, textureWidth);
        this.textureHeight = Math.max(1, textureHeight);
        this.scale = scale;
        this.rootCubes = Collections.unmodifiableList(rootCubes);
        this.embeddedTexturePng = embeddedTexturePng;
    }

    public String getModelName() { return modelName; }
    public String getAuthorName() { return authorName; }
    public int getProjVersion() { return projVersion; }
    public int getTextureWidth() { return textureWidth; }
    public int getTextureHeight() { return textureHeight; }
    public float[] getScale() { return scale; }
    public List<TabulaCube> getRootCubes() { return rootCubes; }
    @Nullable public byte[] getEmbeddedTexturePng() { return embeddedTexturePng; }

    public int getTotalCubeCount() {
        int count = 0;
        for (TabulaCube cube : rootCubes) {
            count += countRecursive(cube);
        }
        return count;
    }

    private static int countRecursive(TabulaCube cube) {
        int count = 1;
        for (TabulaCube child : cube.getChildren()) {
            count += countRecursive(child);
        }
        return count;
    }

    /**
     * Builds a 1.20.1 {@link LayerDefinition} from all cubes in this Tabula model.
     */
    public LayerDefinition buildLayerDefinition() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        Map<String, Integer> siblingCounts = new HashMap<>();
        for (TabulaCube cube : rootCubes) {
            addCubeToPart(root, cube, siblingCounts, null);
        }
        return LayerDefinition.create(mesh, textureWidth, textureHeight);
    }

    /**
     * Bakes a {@link ModelPart} tree and indexes all named bones for {@code .fsk} animation lookup.
     */
    public BakedTabulaModel bake() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        Map<String, Integer> siblingCounts = new HashMap<>();
        Map<String, String> uniqueToOriginal = new LinkedHashMap<>();
        for (TabulaCube cube : rootCubes) {
            addCubeToPart(root, cube, siblingCounts, uniqueToOriginal);
        }
        ModelPart rootPart = LayerDefinition.create(mesh, textureWidth, textureHeight).bakeRoot();
        Map<ModelPart, float[]> scales = new LinkedHashMap<>();
        applyCubeScales(rootPart, rootCubes, scales);
        Map<String, ModelPart> namedParts = new LinkedHashMap<>();
        collectParts(rootPart, uniqueToOriginal, namedParts);
        return new BakedTabulaModel(this, rootPart, namedParts, scales);
    }

    private static void addCubeToPart(
            PartDefinition parent,
            TabulaCube cube,
            Map<String, Integer> siblingCounts,
            @Nullable Map<String, String> uniqueToOriginal
    ) {
        String baseName = cube.getName() == null || cube.getName().isEmpty() ? "cube" : cube.getName();
        int idx = siblingCounts.getOrDefault(baseName, 0);
        siblingCounts.put(baseName, idx + 1);
        String uniqueName = idx == 0 ? baseName : baseName + "#" + idx;
        if (uniqueToOriginal != null) {
            uniqueToOriginal.put(uniqueName, baseName);
        }

        CubeListBuilder cubes = CubeListBuilder.create();
        if (!cube.isHidden()) {
            int[] dim = cube.getDimensions();
            float[] off = cube.getOffset();
            int[] tx = cube.getTxOffset();
            cubes.texOffs(tx[0], tx[1])
                    .mirror(cube.isTxMirror())
                    .addBox(off[0], off[1], off[2], dim[0], dim[1], dim[2], new CubeDeformation(cube.getMcScale()));
        }

        float[] pos = cube.getPosition();
        float[] rot = cube.getRotation();
        PartPose pose = PartPose.offsetAndRotation(
                pos[0], pos[1], pos[2],
                (float) Math.toRadians(rot[0]),
                (float) Math.toRadians(rot[1]),
                (float) Math.toRadians(rot[2])
        );

        PartDefinition childDef = parent.addOrReplaceChild(uniqueName, cubes, pose);
        Map<String, Integer> childCounts = new HashMap<>();
        for (TabulaCube child : cube.getChildren()) {
            addCubeToPart(childDef, child, childCounts, uniqueToOriginal);
        }
    }

    /**
     * Tabula cubes carry a per-cube {@code scale} (applied after translation/rotation about the rotation point,
     * inherited by children). {@code PartPose} cannot hold it in 1.20.1, so it is set on the baked
     * {@link ModelPart}s. Without this the Senor Cactus sombrero rings, the MK46 helmet and the scabbards were
     * rendered at 1.0 scale (rings floating apart above the hat).
     */
    static void applyCubeScales(ModelPart parent, List<TabulaCube> cubes, Map<ModelPart, float[]> out) {
        Map<String, Integer> siblingCounts = new HashMap<>();
        for (TabulaCube cube : cubes) {
            String baseName = cube.getName() == null || cube.getName().isEmpty() ? "cube" : cube.getName();
            int idx = siblingCounts.getOrDefault(baseName, 0);
            siblingCounts.put(baseName, idx + 1);
            String uniqueName = idx == 0 ? baseName : baseName + "#" + idx;
            if (!parent.hasChild(uniqueName)) {
                continue;
            }
            ModelPart part = parent.getChild(uniqueName);
            float[] sc = cube.getScale();
            if (sc != null && sc.length >= 3) {
                part.xScale = sc[0];
                part.yScale = sc[1];
                part.zScale = sc[2];
                out.put(part, new float[]{sc[0], sc[1], sc[2]});
            }
            applyCubeScales(part, cube.getChildren(), out);
        }
    }

    private static void collectParts(
            ModelPart part,
            Map<String, String> uniqueToOriginal,
            Map<String, ModelPart> out
    ) {
        // ModelPart stores children internally; resolve via known keys from uniqueToOriginal
        for (Map.Entry<String, String> entry : uniqueToOriginal.entrySet()) {
            if (part.hasChild(entry.getKey())) {
                ModelPart child = part.getChild(entry.getKey());
                out.putIfAbsent(entry.getValue(), child);
                out.put(entry.getKey(), child);
                collectParts(child, uniqueToOriginal, out);
            }
        }
    }

    public static final class BakedTabulaModel {
        private final TabulaModel definition;
        private final ModelPart root;
        private final Map<String, ModelPart> partsByName;
        private final Map<ModelPart, PartPose> defaultPoses = new LinkedHashMap<>();
        private final Map<ModelPart, float[]> defaultScales;

        public BakedTabulaModel(TabulaModel definition, ModelPart root, Map<String, ModelPart> partsByName,
                                Map<ModelPart, float[]> defaultScales) {
            this.defaultScales = defaultScales;
            this.definition = definition;
            this.root = root;
            this.partsByName = Collections.unmodifiableMap(partsByName);
            for (ModelPart part : partsByName.values()) {
                defaultPoses.put(part, part.storePose());
            }
        }

        public TabulaModel getDefinition() { return definition; }
        public ModelPart getRoot() { return root; }
        public Map<String, ModelPart> getPartsByName() { return partsByName; }

        public void resetPoses() {
            for (Map.Entry<ModelPart, PartPose> entry : defaultPoses.entrySet()) {
                entry.getKey().loadPose(entry.getValue());
            }
            // ModelPart.loadPose() resets the part scale to 1.0, so restore the Tabula cube scales.
            for (Map.Entry<ModelPart, float[]> entry : defaultScales.entrySet()) {
                ModelPart part = entry.getKey();
                float[] sc = entry.getValue();
                part.xScale = sc[0];
                part.yScale = sc[1];
                part.zScale = sc[2];
            }
        }
    }
}
