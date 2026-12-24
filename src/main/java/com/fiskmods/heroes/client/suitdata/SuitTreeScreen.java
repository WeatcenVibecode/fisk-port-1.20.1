package com.fiskmods.heroes.client.suitdata;

import com.fiskmods.heroes.client.suitdata.tree.NodeTree;
import com.fiskmods.heroes.client.suitdata.tree.Shapes;
import com.fiskmods.heroes.client.suitdata.tree.Sidebar;
import com.fiskmods.heroes.common.container.FabricatorActionPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.recipe.FabricatorCriteria;
import com.fiskmods.heroes.common.recipe.FabricatorNodeInfo;
import com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry;
import com.fiskmods.heroes.common.recipe.FabricatorUnlockManager;
import com.fiskmods.heroes.common.recipe.SuitFabricatorRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Set;

/**
 * The suit database (original {@code GuiHeroTree}): the tree of hexagons, the four buttons and the search box in the
 * corner, and the sidebar of the picked node.
 */
public class SuitTreeScreen extends Screen {
    public static final ResourceLocation WIDGETS = new ResourceLocation("fiskheroes", "textures/gui/widgets.png");
    private static final int SEARCH_X = 171, SEARCH_Y = 15, SEARCH_W = 160, SEARCH_H = 14;

    /** Where the player left off. */
    private static String lastNode;
    private static String lastSearch = "";
    private static NodeTree.Overview lastOverview;
    private static boolean prune = true;

    public final NodeTree tree = new NodeTree(this);
    public final Sidebar sidebar = new Sidebar(this);
    private final BlockPos pos;
    /** Home, all nodes, all suits, the pruning eye, back. */
    private final int[] buttonX = {15, 33, 51, 81, 111};
    private final float[] hover = new float[5], prevHover = new float[5];
    private String search = lastSearch;
    private boolean searchFocused;
    private boolean started;
    private boolean unlocking;
    private int unlockAmount;
    private float unlockTimer, prevUnlockTimer;
    private float searchHover, prevSearchHover;
    private int ticks;
    private int mouseX, mouseY;

    private SuitTreeScreen(BlockPos pos) {
        super(Component.translatable("block.fiskheroes.suit_database"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new SuitTreeScreen(pos));
    }

    @Override
    protected void init() {
        FabricatorRecipeRegistry.ensureLoaded();
        if (started) {
            tree.resized();
            return;
        }
        started = true;
        tree.init();
        NodeTree.Overview overview = lastOverview;
        if (overview != null) {
            tree.show(overview);
        } else if (lastNode != null) {
            var node = tree.find(ResourceLocation.tryParse(lastNode));
            if (node != null) {
                tree.navigate(node);
            }
        }
    }

    public net.minecraft.client.gui.Font font() {
        return font;
    }

    // ---- what the tree and the sidebar ask about the player

    private Set<ResourceLocation> unlocked() {
        return FabricatorUnlockManager.getUnlockedNodes(minecraft.player);
    }

    public boolean isUnlocked(FabricatorNodeInfo info) {
        return unlocked().contains(info.getId());
    }

    public int count(ResourceLocation item) {
        return minecraft.player.isCreative() ? Integer.MAX_VALUE
                : minecraft.player.getInventory().countItem(BuiltInRegistries.ITEM.get(item));
    }

    public int level() {
        return minecraft.player.isCreative() ? Integer.MAX_VALUE : minecraft.player.experienceLevel;
    }

    public boolean done(FabricatorCriteria.Condition condition) {
        Object done = com.fiskmods.heroes.common.data.HeroDataProvider.get(minecraft.player)
                .map(d -> d.getRaw(FabricatorCriteria.KEY_DONE)).orElse(null);
        return FabricatorCriteria.isDone(condition, done == null ? "" : String.valueOf(done), unlocked());
    }

    public boolean canUnlock(FabricatorNodeInfo info) {
        Set<ResourceLocation> unlocked = unlocked();
        if (unlocked.contains(info.getId()) || !FabricatorUnlockManager.arePrerequisitesMet(info, unlocked)) {
            return false;
        }
        return minecraft.player.isCreative()
                || count(FabricatorUnlockManager.ITEM_TUTRIDIUM_GEM) >= info.getTutridiumCost()
                && count(FabricatorUnlockManager.ITEM_IRIDESCENT_GOLD) >= info.getIridGoldCost()
                && level() >= info.getXpLevelsCost()
                && FabricatorCriteria.conditions(info.getId()).stream().allMatch(this::done);
    }

    public boolean isCosmic(FabricatorNodeInfo info) {
        SuitFabricatorRecipe recipe = info.isSuitNode()
                ? FabricatorRecipeRegistry.getRecipeForSuit(info.getSuitId()) : null;
        return recipe != null && recipe.isCosmic();
    }

    public String search() {
        return search;
    }

    public boolean pruning() {
        return prune;
    }

    public double guiScale() {
        return minecraft.getWindow().getGuiScale();
    }

    public float ticks(float partialTick) {
        return ticks + partialTick;
    }

    public void playSound(String name, float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
                SoundEvent.createVariableRangeEvent(new ResourceLocation("fiskheroes", name)), pitch));
    }

    public void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    // ---- unlocking: the prices fly into the node, then it opens

    public void startUnlock(int amount) {
        unlocking = true;
        unlockAmount = amount;
    }

    public boolean isUnlocking() {
        return unlocking;
    }

    public int unlockAmount() {
        return unlockAmount;
    }

    public float unlockTime(float partialTick) {
        return Mth.lerp(partialTick, prevUnlockTimer, unlockTimer);
    }

    @Override
    public void tick() {
        ticks++;
        prevUnlockTimer = unlockTimer;
        if (unlocking) {
            if (unlockAmount > -6) {
                if (--unlockAmount >= 0) {
                    sidebar.addParticle(unlockAmount, 8);
                }
            } else {
                unlockTimer += 1 / 14f;
                if (prevUnlockTimer <= 0) {
                    playSound("block.suitdatabase.unlock", 0.9f + minecraft.player.getRandom().nextFloat() * 0.2f);
                }
                if (unlockTimer > 1) {
                    var node = sidebar.selected();
                    if (node != null && canUnlock(node.info)) {
                        ModNetwork.sendToServer(new FabricatorActionPacket(FabricatorActionPacket.Action.UNLOCK_NODE,
                                pos, node.info.getId()));
                    }
                    unlockTimer = prevUnlockTimer = 0;
                    unlocking = false;
                }
            }
        }
        tree.update();
        sidebar.update();
        for (int i = 0; i < buttonX.length; i++) {
            prevHover[i] = hover[i];
            float aim = i == 4 && !tree.canGoBack() ? -1 : over(mouseX, mouseY, buttonX[i], 15, 14, 14) ? 1 : 0;
            hover[i] += (aim - hover[i]) / 4;
        }
        prevSearchHover = searchHover;
        float aim = tree.overview() == null ? -1 : over(mouseX, mouseY, SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H) ? 1 : 0;
        searchHover += (aim - searchHover) / 3;
    }

    private static boolean over(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private boolean overBar(double mouseX, double mouseY) {
        return mouseX >= 15 && mouseX < SEARCH_X + SEARCH_W && mouseY >= 15 && mouseY < 29;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        renderBackground(graphics);
        boolean bar = overBar(mouseX, mouseY) || mouseX >= sidebar.left(partialTick);
        tree.draw(graphics, bar ? Integer.MIN_VALUE : mouseX, mouseY, partialTick);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 500);
        searchBox(graphics, partialTick);
        sidebar.draw(graphics, mouseX, mouseY, partialTick);
        buttons(graphics, partialTick);
        List<Component> lines = sidebar.hoverText();
        if (!lines.isEmpty()) {
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
        graphics.pose().popPose();
    }

    private static void tint(GuiGraphics graphics, float hover) {
        int colour = hover < 0 ? Shapes.blend(4615027, 3033164, -hover) : Shapes.blend(4615027, 11400191, hover);
        graphics.setColor((colour >> 16 & 255) / 255f, (colour >> 8 & 255) / 255f, (colour & 255) / 255f, 1);
    }

    private void buttons(GuiGraphics graphics, float partialTick) {
        int[] icons = {0, 1, 2, prune ? 5 : 4, 3};
        for (int i = 0; i < buttonX.length; i++) {
            tint(graphics, Mth.lerp(partialTick, prevHover[i], hover[i]));
            graphics.blit(WIDGETS, buttonX[i], 15, icons[i] * 14, 102, 14, 14);
        }
        graphics.setColor(1, 1, 1, 1);
    }

    private void searchBox(GuiGraphics graphics, float partialTick) {
        float lit = Mth.lerp(partialTick, prevSearchHover, searchHover);
        boolean enabled = tree.overview() != null;
        int left = SEARCH_X + 17, right = SEARCH_X + SEARCH_W;
        if (lit > 0) {
            graphics.fill(left, SEARCH_Y, right, SEARCH_Y + SEARCH_H, 0xD0D0D0 | Math.max(Math.round(lit * 127), 3) << 24);
        }
        int alpha = lit < 0 ? Math.max(Math.round(255 + lit * 127), 3) : 255;
        graphics.fill(left + 1, SEARCH_Y + 1, right - 1, SEARCH_Y + SEARCH_H - 1, alpha << 24);
        int width = font.width(search);
        int shift = Math.max(width - SEARCH_W + 26, 0);
        graphics.enableScissor(left + 2, SEARCH_Y + 1, right - 2, SEARCH_Y + SEARCH_H - 1);
        graphics.drawString(font, search, left + 4 - shift, SEARCH_Y + 3, (enabled ? 14737632 : 7368816) | alpha << 24);
        if (searchFocused && enabled && ticks / 6 % 2 == 0) {
            int cursor = left + 4 - shift + width;
            graphics.fill(cursor, SEARCH_Y + 2, cursor + 1, SEARCH_Y + 3 + font.lineHeight, 0xFFD0D0D0);
        }
        graphics.disableScissor();
        tint(graphics, lit);
        graphics.blit(WIDGETS, SEARCH_X, SEARCH_Y, 84, 102, 14, 14);
        graphics.setColor(1, 1, 1, 1);
    }

    // ---- input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (unlocking) {
            return true;
        }
        searchFocused = tree.overview() != null && over(mouseX, mouseY, SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H);
        if (searchFocused && button == 1 && !search.isEmpty()) {
            search("");
        }
        if (button == 0) {
            for (int i = 0; i < buttonX.length; i++) {
                if (over(mouseX, mouseY, buttonX[i], 15, 14, 14)) {
                    press(i);
                    return true;
                }
            }
        }
        if (overBar(mouseX, mouseY)) {
            return true;
        }
        if (sidebar.click(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 2) {
            tree.resetZoom();
        } else if (button == 0 && tree.hovered() != null && tree.hovered().info != null && tree.navigate(tree.hovered())) {
            click();
        }
        return true;
    }

    private void press(int button) {
        if (button == 4) {
            if (!tree.canGoBack()) {
                return;
            }
            tree.back();
        } else if (button == 3) {
            prune = !prune;
            tree.init();
        } else {
            tree.show(button == 0 ? null : button == 1 ? NodeTree.Overview.NODES : NodeTree.Overview.SUITS);
        }
        click();
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (button == 0 && !unlocking && mouseX < sidebar.left(1)) {
            tree.drag(dx, dy);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mouseX >= sidebar.left(1)) {
            sidebar.scroll(delta);
        } else {
            tree.scroll(delta);
        }
        return true;
    }

    private void search(String value) {
        search = value;
        tree.init();
    }

    @Override
    public boolean charTyped(char typed, int modifiers) {
        if (searchFocused && search.length() < 64 && net.minecraft.SharedConstants.isAllowedChatCharacter(typed)) {
            search(search + typed);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (searchFocused && key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!search.isEmpty()) {
                search(search.substring(0, search.length() - 1));
            }
            return true;
        }
        if (!searchFocused && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void removed() {
        var focused = tree.focused();
        lastNode = focused != null ? focused.info.getId().toString() : null;
        lastOverview = tree.overview();
        lastSearch = search;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
