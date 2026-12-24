package com.fiskmods.heroes.client.gui;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.block.alloy.AlloyRecipes;
import com.fiskmods.heroes.common.bullet.Bullet;
import com.fiskmods.heroes.common.bullet.BulletItem;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.fiskmods.heroes.common.projectile.TrickArrowType;
import com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry;
import com.fiskmods.heroes.common.recipe.SuitFabricatorRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Every way to make anything of the mod, to search and to walk through ingredient by ingredient. */
public class RecipeGuideScreen extends Screen {
    private static final int COLUMNS = 8, CELL = 18, LIST_W = COLUMNS * CELL, PANEL_W = 190, TOP = 36;

    /** One ingredient in its place; several stacks take turns. */
    private record Part(int x, int y, List<ItemStack> stacks) {}

    private record Page(String type, List<Part> parts, ItemStack result, List<Component> notes) {}

    private static final class Entry {
        final ItemStack icon;
        final boolean suit;
        final List<Page> pages = new ArrayList<>();

        Entry(ItemStack icon, boolean suit) {
            this.icon = icon;
            this.suit = suit;
        }

        String name() {
            return icon.getHoverName().getString();
        }
    }

    private static String lastSearch = "";
    private static boolean lastSuits;

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final List<Entry> shown = new ArrayList<>();
    private final List<Entry> history = new ArrayList<>();
    private Entry chosen;
    /** Non-null while showing what an item goes into rather than how it is made. */
    private List<Page> uses;
    private int page;
    private int scroll;
    private boolean suits = lastSuits;
    private EditBox search;
    private Button previous, next, back;

    public RecipeGuideScreen() {
        super(Component.translatable("gui.recipes.title"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new RecipeGuideScreen());
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.recipes." + key, args);
    }

    // ---- gathering

    private static String key(ItemStack stack) {
        Hero hero = stack.getItem() instanceof SuperheroArmorItem ? SuperheroArmorItem.getHero(stack) : null;
        if (hero != null) {
            return "suit:" + hero.getId();
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        // Arrows and bullets are told apart by item and tip; everything else by item
        return stack.getItem() instanceof BulletItem ? id + ":" + Bullet.get(stack).tip() : id;
    }

    private Entry entry(ItemStack stack) {
        return entries.computeIfAbsent(key(stack), k -> new Entry(stack.copyWithCount(1),
                k.startsWith("suit:")));
    }

    private static boolean ours(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(FiskHeroesMod.MOD_ID);
    }

    private static List<ItemStack> of(Ingredient ingredient) {
        return List.of(ingredient.getItems());
    }

    private static Part part(int index, List<ItemStack> stacks) {
        return new Part(index % 3 * CELL, index / 3 * CELL, stacks);
    }

    private static List<ItemStack> one(Item item, int count) {
        return List.of(new ItemStack(item, count));
    }

    private static Item mod(String id) {
        return BuiltInRegistries.ITEM.get(new ResourceLocation(FiskHeroesMod.MOD_ID, id));
    }

    private void add(String type, ItemStack result, List<Part> parts, Component... notes) {
        entry(result).pages.add(new Page(type, parts, result, List.of(notes)));
    }

    private void gather() {
        entries.clear();
        var level = minecraft.level;
        var manager = level.getRecipeManager();
        // Every item of the mod is listed, recipe or not
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (ours(stack) && !(item instanceof SuperheroArmorItem) && !(item instanceof BulletItem)) {
                entry(stack);
            }
        }
        for (CraftingRecipe recipe : manager.getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack result = recipe.getResultItem(level.registryAccess());
            if (result.isEmpty() || !ours(result)) {
                continue;
            }
            List<Part> parts = new ArrayList<>();
            var ingredients = recipe.getIngredients();
            int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
            for (int i = 0; i < ingredients.size(); i++) {
                if (!ingredients.get(i).isEmpty()) {
                    parts.add(part(i % width + i / width * 3, of(ingredients.get(i))));
                }
            }
            add(recipe instanceof ShapedRecipe ? "crafting" : "shapeless", result, parts);
        }
        for (var type : List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
            for (var recipe : manager.getAllRecipesFor(type)) {
                AbstractCookingRecipe cooking = (AbstractCookingRecipe) recipe;
                ItemStack result = cooking.getResultItem(level.registryAccess());
                if (ours(result) || cooking.getIngredients().stream().anyMatch(i -> {
                    ItemStack[] items = i.getItems();
                    return items.length > 0 && ours(items[0]);
                })) {
                    add(type == RecipeType.SMELTING ? "smelting" : "blasting", result,
                            List.of(part(4, of(cooking.getIngredients().get(0)))));
                }
            }
        }
        for (AlloyRecipes.Alloy alloy : AlloyRecipes.all()) {
            add("alloy", alloy.output(), List.of(part(3, one(alloy.first().get(), alloy.firstCount())),
                    part(5, one(alloy.second().get(), alloy.secondCount()))), text("alloy_note"));
        }
        for (Bullet.Tip tip : Bullet.Tip.values()) {
            Bullet bullet = Bullet.of(tip, Bullet.Casing.IRON, Bullet.Propellant.GUNPOWDER);
            if (!bullet.isStable()) {
                continue;
            }
            ItemStack result = bullet.create(mod("bullet"), 1);
            add("press", result, List.of(part(3, one(item(tip.item), 1)),
                    part(4, one(item(Bullet.Casing.IRON.item), 1)),
                    part(5, one(item(Bullet.Propellant.GUNPOWDER.item), 1))), text("press_note"));
        }
        special();
        FabricatorRecipeRegistry.ensureLoaded();
        for (Hero hero : HeroRegistry.getAll()) {
            SuitFabricatorRecipe recipe = FabricatorRecipeRegistry.getRecipeForSuit(hero.getId());
            if (recipe == null || hero.getRequiredSlots().isEmpty()) {
                continue;
            }
            EquipmentSlot slot = hero.getRequiredSlots().contains(EquipmentSlot.CHEST) ? EquipmentSlot.CHEST
                    : hero.getRequiredSlots().get(0);
            List<Part> parts = new ArrayList<>();
            int i = 0;
            for (var cost : recipe.getItemCosts().entrySet()) {
                parts.add(part(i++, one(BuiltInRegistries.ITEM.get(cost.getKey()), cost.getValue())));
            }
            parts.add(part(i, one(BlocksItemsModule.SUIT_CORE.get(), 1)));
            add("fabricator", SuperheroArmorItem.createSuitPiece(hero, slot), parts,
                    text(recipe.isCosmic() ? "cosmic_note" : "fabricator_note"));
        }
        for (Entry entry : entries.values()) {
            if (entry.pages.isEmpty()) {
                String id = BuiltInRegistries.ITEM.getKey(entry.icon.getItem()).getPath();
                entry.pages.add(new Page("source", List.of(), entry.icon, List.of(source(id))));
            }
        }
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(new ResourceLocation(id));
    }

    /** The crafting that keeps something of what went in, which has no fixed result to read. */
    private void special() {
        Item plain = BlocksItemsModule.arrow(TrickArrowType.NORMAL);
        Item vial = BlocksItemsModule.arrow(TrickArrowType.VIAL);
        Item rocket = BlocksItemsModule.arrow(TrickArrowType.FIREWORK);
        if (plain != null && vial != null && rocket != null) {
            add("shapeless", new ItemStack(vial), List.of(part(0, one(plain, 1)), part(1, one(Items.POTION, 1))),
                    text("vial_note"));
            add("shapeless", new ItemStack(rocket), List.of(part(0, one(plain, 1)),
                    part(1, one(Items.FIREWORK_ROCKET, 1))), text("rocket_note"));
        }
        List<Part> box = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            box.add(part(i, one(i == 4 ? BlocksItemsModule.PIZZA_ITEM.get() : Items.PAPER, 1)));
        }
        add("crafting", new ItemStack(BlocksItemsModule.BOXED_PIZZA_ITEM.get()), box);
        add("shapeless", new ItemStack(BlocksItemsModule.TACHYON_DEVICE.get()), List.of(
                        part(0, one(BlocksItemsModule.TACHYON_DEVICE.get(), 1)),
                        part(1, one(BlocksItemsModule.UNSTABLE_QUANTUM_MATTER.get().asItem(), 1))), text("recharge_note"));
        add("shapeless", new ItemStack(mod("compound_bow")), List.of(part(0, one(mod("compound_bow"), 1)),
                part(1, one(Items.STRING, 1))), text("repair_note"));
    }

    /** Where to get what is not crafted. */
    private static Component source(String id) {
        String key;
        if (id.endsWith("_ore") && !id.startsWith("lunar_")) {
            key = "ore." + id.replace("deepslate_", "").replace("_ore", "");
        } else if (id.startsWith("lunar_") || id.startsWith("moonshroom")) {
            key = "moon";
        } else if (id.startsWith("raw_")) {
            key = "raw";
        } else if (id.startsWith("arrow_") || id.startsWith("suit_data_drive")) {
            key = "none";
        } else {
            key = switch (id) {
                case "creetle_shell" -> "creetle";
                case "tomato", "rotten_tomato" -> "tomato";
                case "heart_shaped_herb", "heart_shaped_herb_root" -> "herb";
                case "quantum_matter", "unstable_quantum_matter", "tachyonic_particle_core" -> "quantum";
                case "gameboii_cartridge" -> "cartridge";
                case "tutridium_gem", "tutridium_stone" -> "ore.tutridium";
                case "eternium_shard", "eternium_stone" -> "ore.eternium";
                case "olivine" -> "ore.olivine";
                case "weapon_crate", "nexus_soil" -> "world";
                default -> "none";
            };
        }
        return text("source." + key);
    }

    // ---- the screen

    private int listLeft() {
        return Math.max(4, width / 2 - (LIST_W + PANEL_W + 12) / 2);
    }

    private int panelLeft() {
        return listLeft() + LIST_W + 12;
    }

    private int rows() {
        return Math.max(1, (height - TOP - 8) / CELL);
    }

    @Override
    protected void init() {
        if (entries.isEmpty()) {
            gather();
        }
        int left = listLeft();
        addRenderableWidget(Button.builder(text("items"), b -> tab(false)).bounds(left, 4, 56, 14).build());
        addRenderableWidget(Button.builder(text("suits"), b -> tab(true)).bounds(left + 58, 4, 56, 14).build());
        search = addRenderableWidget(new EditBox(font, left, 20, LIST_W, 13, text("search")));
        search.setHint(text("search"));
        search.setValue(lastSearch);
        search.setResponder(value -> {
            lastSearch = value;
            scroll = 0;
            filter();
        });
        int panel = panelLeft();
        previous = addRenderableWidget(Button.builder(Component.literal("<"), b -> turn(-1)).bounds(panel, TOP + 92, 20, 16).build());
        next = addRenderableWidget(Button.builder(Component.literal(">"), b -> turn(1)).bounds(panel + 66, TOP + 92, 20, 16).build());
        back = addRenderableWidget(Button.builder(text("back"), b -> {
            if (!history.isEmpty()) {
                show(history.remove(history.size() - 1), null);
            }
        }).bounds(panel + PANEL_W - 50, 4, 50, 14).build());
        filter();
    }

    private void tab(boolean toSuits) {
        suits = lastSuits = toSuits;
        scroll = 0;
        filter();
    }

    private void filter() {
        String wanted = lastSearch.toLowerCase(Locale.ROOT);
        shown.clear();
        entries.values().stream()
                .filter(e -> e.suit == suits && (e.name().toLowerCase(Locale.ROOT).contains(wanted)
                        || e.icon.getDescriptionId().contains(wanted)))
                .sorted(Comparator.comparing(Entry::name))
                .forEach(shown::add);
    }

    private List<Page> pages() {
        return uses != null ? uses : chosen == null ? List.of() : chosen.pages;
    }

    private void show(Entry entry, List<Page> usedIn) {
        chosen = entry;
        uses = usedIn;
        page = 0;
    }

    private void open(ItemStack stack, boolean usages) {
        Entry entry = entries.get(key(stack));
        if (entry == null && !usages) {
            return;
        }
        List<Page> usedIn = null;
        if (usages) {
            String wanted = key(stack);
            usedIn = entries.values().stream().flatMap(e -> e.pages.stream())
                    .filter(p -> p.parts.stream().anyMatch(part -> part.stacks.stream()
                            .anyMatch(s -> key(s).equals(wanted))))
                    .toList();
            if (usedIn.isEmpty()) {
                return;
            }
            entry = entry != null ? entry : new Entry(stack.copyWithCount(1), false);
        }
        if (chosen != null && uses == null) {
            history.add(chosen);
        }
        show(entry, usedIn);
    }

    private void turn(int by) {
        if (!pages().isEmpty()) {
            page = Math.floorMod(page + by, pages().size());
        }
    }

    private Entry listed(double mouseX, double mouseY) {
        int column = (int) Math.floor((mouseX - listLeft()) / CELL), row = (int) Math.floor((mouseY - TOP) / CELL);
        int index = (row + scroll) * COLUMNS + column;
        return column >= 0 && column < COLUMNS && row >= 0 && row < rows() && index >= 0 && index < shown.size()
                ? shown.get(index) : null;
    }

    private ItemStack current(Part part) {
        return part.stacks.isEmpty() ? ItemStack.EMPTY
                : part.stacks.get((int) (System.currentTimeMillis() / 1000 % part.stacks.size()));
    }

    /** The stack of the recipe under the pointer. */
    private ItemStack inRecipe(double mouseX, double mouseY) {
        if (page >= pages().size()) {
            return ItemStack.EMPTY;
        }
        Page shownPage = pages().get(page);
        int x = panelLeft(), y = TOP + 34;
        for (Part part : shownPage.parts) {
            if (mouseX >= x + part.x && mouseX < x + part.x + 16 && mouseY >= y + part.y && mouseY < y + part.y + 16) {
                return current(part);
            }
        }
        return mouseX >= x + 90 && mouseX < x + 106 && mouseY >= y + CELL && mouseY < y + CELL + 16
                ? shownPage.result : ItemStack.EMPTY;
    }

    private static void slot(GuiGraphics graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
        graphics.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = listLeft(), panel = panelLeft();
        graphics.fill(left - 4, 2, left + LIST_W + 4, height - 4, 0xC0101418);
        graphics.fill(panel - 4, 2, panel + PANEL_W + 4, height - 4, 0xC0101418);
        ItemStack hovered = ItemStack.EMPTY;
        for (int row = 0; row < rows(); row++) {
            for (int column = 0; column < COLUMNS; column++) {
                int index = (row + scroll) * COLUMNS + column;
                if (index >= shown.size()) {
                    break;
                }
                int x = left + column * CELL, y = TOP + row * CELL;
                if (shown.get(index) == chosen) {
                    graphics.fill(x, y, x + CELL, y + CELL, 0x8033CCFF);
                }
                graphics.renderItem(shown.get(index).icon, x + 1, y + 1);
            }
        }
        Entry under = listed(mouseX, mouseY);
        if (under != null) {
            hovered = under.icon;
        }
        previous.visible = next.visible = pages().size() > 1;
        back.visible = !history.isEmpty();
        if (chosen == null) {
            int y = TOP;
            for (var line : font.split(text("help"), PANEL_W)) {
                graphics.drawString(font, line, panel, y, 0xCCCCCC);
                y += 10;
            }
        } else if (page < pages().size()) {
            Page shownPage = pages().get(page);
            graphics.drawString(font, font.plainSubstrByWidth((uses != null ? text("used").getString() + " " : "")
                    + chosen.name(), PANEL_W), panel, TOP - 14, 0xFFFFFF);
            graphics.drawString(font, text("type." + shownPage.type), panel, TOP + 4, 0x55DDFF);
            int x = panel, y = TOP + 34;
            if (!shownPage.parts.isEmpty()) {
                for (int i = 0; i < 9; i++) {
                    slot(graphics, x + i % 3 * CELL, y + i / 3 * CELL);
                }
                graphics.drawString(font, "\u2192", x + 64, y + CELL + 4, 0xFFFFFF);
            }
            for (Part part : shownPage.parts) {
                ItemStack stack = current(part);
                graphics.renderItem(stack, x + part.x, y + part.y);
                graphics.renderItemDecorations(font, stack, x + part.x, y + part.y);
            }
            slot(graphics, x + 90, y + CELL);
            graphics.renderItem(shownPage.result, x + 90, y + CELL);
            graphics.renderItemDecorations(font, shownPage.result, x + 90, y + CELL);
            if (uses != null) {
                graphics.drawString(font, font.plainSubstrByWidth(shownPage.result.getHoverName().getString(), PANEL_W),
                        x, y - 12, 0xFFD700);
            }
            if (pages().size() > 1) {
                graphics.drawCenteredString(font, (page + 1) + "/" + pages().size(), panel + 43, TOP + 96, 0xFFFFFF);
            }
            int noteY = TOP + 114;
            for (Component note : shownPage.notes) {
                for (var line : font.split(note, PANEL_W)) {
                    graphics.drawString(font, line, panel, noteY, 0xAAAAAA);
                    noteY += 10;
                }
            }
            ItemStack inRecipe = inRecipe(mouseX, mouseY);
            if (!inRecipe.isEmpty()) {
                hovered = inRecipe;
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if (!hovered.isEmpty()) {
            graphics.renderTooltip(font, hovered, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Entry under = listed(mouseX, mouseY);
        if (under != null) {
            if (button == 1) {
                open(under.icon, true);
            } else {
                history.clear();
                show(under, null);
            }
            return true;
        }
        ItemStack stack = inRecipe(mouseX, mouseY);
        if (!stack.isEmpty()) {
            open(stack, button == 1);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mouseX < panelLeft() - 4) {
            int last = Math.max(0, (shown.size() + COLUMNS - 1) / COLUMNS - rows());
            scroll = Math.max(0, Math.min(last, scroll - (int) Math.signum(delta)));
        } else {
            turn(delta > 0 ? -1 : 1);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!search.isFocused() && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** A button beside the inventory and the crafting table. */
    @Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class Opener {
        @SubscribeEvent
        public static void onScreen(ScreenEvent.Init.Post event) {
            Screen screen = event.getScreen();
            if (screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen
                    || screen instanceof net.minecraft.client.gui.screens.inventory.CraftingScreen
                    || screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen) {
                event.addListener(Button.builder(text("button"), b -> open())
                        .bounds(4, screen.height - 22, 84, 18).build());
            }
        }

        @SubscribeEvent
        public static void onKey(net.minecraftforge.client.event.InputEvent.Key event) {
            Minecraft mc = Minecraft.getInstance();
            while (com.fiskmods.heroes.client.ClientKeyBindings.RECIPE_GUIDE.consumeClick()) {
                if (mc.screen == null && mc.player != null) {
                    open();
                }
            }
        }
    }
}
