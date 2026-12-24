package com.fiskmods.heroes.common.recipe;

import com.fiskmods.heroes.common.hero.FabricatorNodeDefinition;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Typed representation of a single node in the Suit Fabricator tech/suit tree.
 */
public final class FabricatorNodeInfo {
    private final ResourceLocation id;
    @Nullable
    private final ResourceLocation suitId;
    private final List<ResourceLocation> requirements;
    private final String displayNameKey;
    @Nullable
    private final String descriptionKey;
    @Nullable
    private final ResourceLocation iconItem;
    @Nullable
    private final String iconTexture;
    @Nullable
    private final String iconText;
    private final int tutridiumCost;
    private final int iridGoldCost;
    private final int xpLevelsCost;
    private final boolean hideUntilAvailable;
    private final boolean levelable;
    private final int criteriaCount;
    private final boolean cosmicRequired;
    private boolean autoUnlock;

    private FabricatorNodeInfo(
            ResourceLocation id,
            @Nullable ResourceLocation suitId,
            List<ResourceLocation> requirements,
            String displayNameKey,
            @Nullable String descriptionKey,
            @Nullable ResourceLocation iconItem,
            @Nullable String iconTexture,
            @Nullable String iconText,
            int tutridiumCost,
            int iridGoldCost,
            int xpLevelsCost,
            boolean hideUntilAvailable,
            boolean levelable,
            int criteriaCount,
            boolean cosmicRequired
    ) {
        this.id = id;
        this.suitId = suitId;
        this.requirements = Collections.unmodifiableList(requirements);
        this.displayNameKey = displayNameKey;
        this.descriptionKey = descriptionKey;
        this.iconItem = iconItem;
        this.iconTexture = iconTexture;
        this.iconText = iconText;
        this.tutridiumCost = tutridiumCost;
        this.iridGoldCost = iridGoldCost;
        this.xpLevelsCost = xpLevelsCost;
        this.hideUntilAvailable = hideUntilAvailable;
        this.levelable = levelable;
        this.criteriaCount = criteriaCount;
        this.cosmicRequired = cosmicRequired;
    }

    public static FabricatorNodeInfo fromDefinition(FabricatorNodeDefinition def, boolean recipeCosmic) {
        ResourceLocation id = def.getId();
        ResourceLocation suitId = def.getSuit();
        JsonObject raw = def.getRawJson();

        List<ResourceLocation> reqs = new ArrayList<>();
        boolean requiresCosmic = recipeCosmic || "cosmic".equals(id.getPath());
        for (String req : def.getRequirements()) {
            ResourceLocation rl = parseLocation(req);
            if (rl != null) {
                reqs.add(rl);
                if ("cosmic".equals(rl.getPath())) {
                    requiresCosmic = true;
                }
            }
        }

        String defaultNameKey = suitId != null
                ? "hero." + suitId.getNamespace() + "." + suitId.getPath() + ".name"
                : "node." + id.getNamespace() + "." + id.getPath() + ".name";
        String displayNameKey = defaultNameKey;
        String descriptionKey = null;
        ResourceLocation iconItem = null;
        String iconTexture = null;
        String iconText = null;
        boolean hideUntilAvailable = false;
        boolean levelable = false;

        if (raw.has("display") && raw.get("display").isJsonObject()) {
            JsonObject disp = raw.getAsJsonObject("display");
            if (disp.has("name") && disp.get("name").isJsonObject()) {
                JsonObject nameObj = disp.getAsJsonObject("name");
                if (nameObj.has("translate")) {
                    displayNameKey = nameObj.get("translate").getAsString();
                }
            }
            if (disp.has("description") && disp.get("description").isJsonObject()) {
                JsonObject descObj = disp.getAsJsonObject("description");
                if (descObj.has("translate")) {
                    descriptionKey = descObj.get("translate").getAsString();
                }
            }
            if (disp.has("icon") && disp.get("icon").isJsonObject()) {
                JsonObject iconObj = disp.getAsJsonObject("icon");
                if (iconObj.has("item")) {
                    iconItem = parseLocation(iconObj.get("item").getAsString());
                }
                if (iconObj.has("texture")) {
                    iconTexture = iconObj.get("texture").getAsString();
                }
                if (iconObj.has("text")) {
                    iconText = iconObj.get("text").getAsString();
                }
            }
            if (disp.has("hideUntilAvailable")) {
                hideUntilAvailable = disp.get("hideUntilAvailable").getAsBoolean();
            }
            if (disp.has("isLevelable")) {
                levelable = disp.get("isLevelable").getAsBoolean();
            }
        }

        int tutridium = 0;
        int iridGold = 0;
        int xpLevels = 0;
        if (raw.has("price") && raw.get("price").isJsonObject()) {
            JsonObject price = raw.getAsJsonObject("price");
            tutridium = getIntOrZero(price, "TUTRIDIUM");
            iridGold = getIntOrZero(price, "IRID_GOLD");
            xpLevels = getIntOrZero(price, "XP_LEVELS");
        }

        int criteriaCount = 0;
        if (raw.has("criteria") && raw.get("criteria").isJsonObject()) {
            criteriaCount = raw.getAsJsonObject("criteria").size();
        }

        FabricatorNodeInfo info = new FabricatorNodeInfo(
                id, suitId, reqs, displayNameKey, descriptionKey,
                iconItem, iconTexture, iconText,
                tutridium, iridGold, xpLevels,
                hideUntilAvailable, levelable, criteriaCount, requiresCosmic
        );
        info.autoUnlock = raw != null && raw.has("autoUnlock") && raw.get("autoUnlock").getAsBoolean();
        return info;
    }

    private static int getIntOrZero(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        return el != null && el.isJsonPrimitive() ? el.getAsInt() : 0;
    }

    @Nullable
    private static ResourceLocation parseLocation(@Nullable String raw) {
        if (raw == null || raw.isEmpty()) return null;
        return raw.contains(":") ? ResourceLocation.tryParse(raw) : ResourceLocation.tryBuild("fiskheroes", raw);
    }

    public ResourceLocation getId() { return id; }
    @Nullable public ResourceLocation getSuitId() { return suitId; }
    public boolean isSuitNode() { return suitId != null; }
    public List<ResourceLocation> getRequirements() { return requirements; }
    public String getDisplayNameKey() { return displayNameKey; }
    @Nullable public String getDescriptionKey() { return descriptionKey; }
    @Nullable public ResourceLocation getIconItem() { return iconItem; }
    @Nullable public String getIconTexture() { return iconTexture; }
    @Nullable public String getIconText() { return iconText; }
    public int getTutridiumCost() { return tutridiumCost; }
    public int getIridGoldCost() { return iridGoldCost; }
    public int getXpLevelsCost() { return xpLevelsCost; }
    public boolean isHideUntilAvailable() { return hideUntilAvailable; }
    /** The original opens these by itself (the first tier). */
    public boolean isAutoUnlock() { return autoUnlock; }
    public boolean isLevelable() { return levelable; }
    public int getCriteriaCount() { return criteriaCount; }
    public boolean isCosmicRequired() { return cosmicRequired; }
}
