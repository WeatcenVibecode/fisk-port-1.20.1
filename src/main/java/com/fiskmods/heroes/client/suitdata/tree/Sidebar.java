package com.fiskmods.heroes.client.suitdata.tree;

import com.fiskmods.heroes.client.suitdata.SuitTreeScreen;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.fiskmods.heroes.common.recipe.FabricatorCriteria;
import com.fiskmods.heroes.common.recipe.FabricatorNodeInfo;
import com.fiskmods.heroes.common.recipe.FabricatorUnlockManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/** The original {@code Sidebar}: what a picked node is, what it asks and costs, and the button that unlocks it. */
public class Sidebar {
    private static final int TEXT = 11400191;

    /** A rectangle that eases towards lit while the pointer is on it. */
    private static final class Area {
        float x, y, width, height, hover, prevHover;
        boolean hovering;

        void update() {
            prevHover = hover;
            hover += ((hovering ? 1 : 0) - hover) / 4;
        }

        void check(int mouseX, int mouseY) {
            hovering = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private final SuitTreeScreen screen;
    private final Area preview = new Area();
    private final Area unlock = new Area();
    private final List<Node.Particle> particles = new ArrayList<>();
    private Node selected, next;
    private boolean changing;
    private boolean showPreview;
    private boolean unlockHovered;
    private float open, prevOpen, previewTime, prevPreviewTime;
    private RemotePlayer model;

    public Sidebar(SuitTreeScreen screen) {
        this.screen = screen;
    }

    public void addParticle(int index, int length) {
        particles.add(new Node.Particle(index, length));
    }

    public Node selected() {
        return changing ? next : selected;
    }

    public boolean select(Node node) {
        if (changing || node == selected || node != null && node.info == null) {
            return false;
        }
        next = node;
        changing = true;
        return true;
    }

    public boolean isUnlockHovered() {
        return (unlock.hovering || unlockHovered) && open > 0;
    }

    /** The width it takes up right now, for the wheel. */
    public float left(float partialTick) {
        return screen.width - width() * Shapes.curve(Mth.lerp(partialTick, prevOpen, open));
    }

    private int width() {
        return Math.min(160, screen.width / 2);
    }

    public void update() {
        prevOpen = open;
        prevPreviewTime = previewTime;
        float speed = 1 / 6f;
        if (changing) {
            if (open <= 0) {
                selected = next;
                next = null;
                changing = false;
                if (showPreview && (selected == null || !selected.info.isSuitNode())) {
                    showPreview = false;
                }
            }
            if (open > 0) {
                open -= speed;
            }
        } else if (selected != null && open < 1) {
            open += speed;
        }
        if (showPreview && previewTime < 1) {
            previewTime += speed;
        } else if (!showPreview && previewTime > 0) {
            previewTime -= speed;
        }
        preview.update();
        unlock.update();
        particles.removeIf(particle -> {
            if (!particle.update()) {
                return false;
            }
            if (selected != null) {
                selected.particles.add(new Node.Particle(-1, 10));
            }
            screen.playSound("block.suitaugmentor.invest", 1.0f);
            return true;
        });
    }

    /** @return whether the click was the sidebar's. */
    public boolean click(double mouseX, double mouseY, int button) {
        if (button == 0 && open > 0) {
            if (preview.hovering && selected != null && selected.info.isSuitNode()) {
                showPreview = !showPreview;
                screen.click();
                return true;
            }
            if (unlock.hovering && selected != null) {
                FabricatorNodeInfo info = selected.info;
                if (!screen.isUnlocked(info)) {
                    int sum = (int) FabricatorCriteria.conditions(info.getId()).size() + info.getTutridiumCost()
                            + info.getIridGoldCost() + info.getXpLevelsCost();
                    screen.startUnlock(sum);
                    screen.click();
                }
                return true;
            }
            return open > 0 && selected != null && mouseX >= screen.width - width();
        }
        if (button == 1 && select(screen.tree.hovered()) && screen.tree.hovered() != null) {
            screen.click();
            return true;
        }
        return false;
    }

    public void scroll(double delta) {
        showPreview = delta > 0 && selected != null && selected.info.isSuitNode();
    }

    public List<Component> hoverText() {
        List<Component> list = new ArrayList<>();
        if (!unlockHovered || selected == null || screen.isUnlocked(selected.info)) {
            return list;
        }
        FabricatorNodeInfo info = selected.info;
        long conditions = FabricatorCriteria.conditions(info.getId()).stream()
                .filter(c -> !screen.done(c)).count();
        if (conditions > 0) {
            list.add(missing("objective", (int) conditions));
        }
        missing(list, "irid_gold", info.getIridGoldCost() - screen.count(FabricatorUnlockManager.ITEM_IRIDESCENT_GOLD));
        missing(list, "tutridium", info.getTutridiumCost() - screen.count(FabricatorUnlockManager.ITEM_TUTRIDIUM_GEM));
        missing(list, "xp_levels", info.getXpLevelsCost() - screen.level());
        if (!list.isEmpty()) {
            list.add(0, Component.translatable("gui.suit_database.missing"));
        }
        List<Node> nodes = selected.parents.stream().filter(n -> !screen.isUnlocked(n.info)).toList();
        if (!nodes.isEmpty()) {
            if (!list.isEmpty()) {
                list.add(Component.empty());
            } else {
                list.add(Component.translatable("gui.suit_database.missing"));
            }
            list.add(Component.translatable("gui.suit_database.missing.nodes").withStyle(ChatFormatting.GRAY));
            nodes.forEach(n -> list.add(Component.literal(n.name()).withStyle(ChatFormatting.AQUA)));
        }
        return list;
    }

    private static Component missing(String what, int amount) {
        return Component.translatable("gui.suit_database.missing." + what,
                Component.literal(String.valueOf(amount)).withStyle(ChatFormatting.AQUA)).withStyle(ChatFormatting.GRAY);
    }

    private static void missing(List<Component> list, String what, int amount) {
        if (amount > 0) {
            list.add(missing(what, amount));
        }
    }

    public void draw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        unlockHovered = false;
        if (selected == null) {
            unlock.hovering = preview.hovering = false;
            return;
        }
        float shown = Shapes.curve(Mth.lerp(partialTick, prevOpen, open));
        float turned = Shapes.curve(Mth.lerp(partialTick, prevPreviewTime, previewTime));
        int w = width(), h = screen.height;
        float left = screen.width - w * shown;
        preview.height = 10 + 10 * Shapes.curve(preview.hover);
        preview.width = w;
        preview.x = left;
        preview.y = (h - preview.height) * (1 - turned);
        preview.check(mouseX, mouseY);
        boolean suit = selected.info.isSuitNode();
        graphics.pose().pushPose();
        graphics.pose().translate(left, 0, 0);
        if (turned < 1) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, -h * turned, 0);
            backdrop(graphics, w, h, false);
            unlock.x = left;
            unlock.y = -h * turned;
            describe(graphics, w, mouseX, mouseY, partialTick);
            graphics.pose().popPose();
        } else {
            unlock.hovering = false;
        }
        if (turned > 0 && suit) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, h * (1 - turned), 0);
            backdrop(graphics, w, h, true);
            model(graphics, w / 2, h / 2 + 80, partialTick);
            graphics.pose().popPose();
        }
        if (suit) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 300);
            if (turned < 1) {
                tab(graphics, h - preview.height, preview.height, false, 1 - turned);
            }
            if (turned > 0) {
                tab(graphics, 0, preview.height, true, turned);
            }
            graphics.pose().translate(w / 2f, preview.y + preview.height / 2, 0);
            graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(180 * turned));
            Shapes.triangle(graphics, TEXT, 0, 128, 0, -5, -5, 2.5f, 5, 2.5f);
            graphics.pose().popPose();
        }
        graphics.pose().popPose();
    }

    private static void backdrop(GuiGraphics graphics, int w, int h, boolean flipped) {
        int top = flipped ? 2107434 : 4615027, bottom = flipped ? 4615027 : 2107434;
        int a1 = flipped ? 0 : 128, a2 = flipped ? 128 : 0;
        Shapes.quad(graphics, new float[]{w, 0, 0, w}, new float[]{0, 0, h, h}, new int[]{top, top, bottom, bottom},
                new int[]{a1, a1, a2, a2});
        int b1 = flipped ? 16 : 170, b2 = flipped ? 170 : 16;
        Shapes.quad(graphics, new float[]{0, -2, -2, 0}, new float[]{0, 0, h, h}, new int[]{top, top, bottom, bottom},
                new int[]{b1, b1, b2, b2});
    }

    private void tab(GuiGraphics graphics, float y, float height, boolean top, float time) {
        float w = preview.width;
        float base = top ? y : y + height, tip = top ? y + height : y;
        Shapes.triangle(graphics, TEXT, 0, (int) (128 * time), w / 2, tip, 0, base, w, base);
    }

    private int wrapped(GuiGraphics graphics, Component text, int x, int y, int width, int colour) {
        for (var line : screen.font().split(text, width)) {
            graphics.drawString(screen.font(), line, x, y, colour, false);
            y += screen.font().lineHeight;
        }
        return y;
    }

    private void centred(GuiGraphics graphics, Component text, int w, int y, int colour) {
        graphics.drawString(screen.font(), text, (w - screen.font().width(text)) / 2, y, colour, false);
    }

    private void describe(GuiGraphics graphics, int w, int mouseX, int mouseY, float partialTick) {
        FabricatorNodeInfo info = selected.info;
        Hero hero = info.isSuitNode() ? HeroRegistry.get(info.getSuitId()) : null;
        int line = screen.font().lineHeight;
        int x = 10, y = 15, max = w - 20;
        String name = selected.name();
        String variant = null;
        if (hero != null) {
            name = Component.translatable(hero.getName()).getString();
            int slash = name.indexOf('/');
            if (slash >= 0) {
                variant = name.substring(slash + 1);
                name = name.substring(0, slash);
            }
        }
        centred(graphics, Component.literal(name).withStyle(ChatFormatting.BOLD), w, y, TEXT);
        if (variant != null) {
            centred(graphics, Component.literal(variant), w, y + line, TEXT);
            y += line;
        }
        y += 15;
        boolean empty = true;
        if (info.getDescriptionKey() != null) {
            y = wrapped(graphics, Component.translatable(info.getDescriptionKey()), x, y, max, TEXT);
            empty = false;
        }
        if (hero != null) {
            if (!empty) {
                y += 6;
            }
            graphics.drawString(screen.font(), Component.translatable("tooltip.suit.tier", hero.getTier()), x, y, TEXT, false);
            y += line;
            if (screen.isCosmic(info)) {
                y = wrapped(graphics, Component.translatable("gui.suit_database.cosmic")
                        .withStyle(ChatFormatting.LIGHT_PURPLE), x, y + 4, max, 0xFFFFFF) + 4;
            }
            empty = false;
        }
        var conditions = FabricatorCriteria.conditions(info.getId());
        int filled = 0;
        if (!conditions.isEmpty()) {
            if (!empty) {
                y += 10;
            }
            for (var condition : conditions) {
                boolean done = screen.done(condition);
                filled += done ? 1 : 0;
                int colour = done ? 3270730 : TEXT;
                tint(graphics, colour);
                graphics.blit(SuitTreeScreen.WIDGETS, x - 6, y - 1, 36, done ? 24 : 33, 9, 9);
                graphics.setColor(1, 1, 1, 1);
                y = wrapped(graphics, Component.translatable(condition.text()), x + 7, y, max - 7, colour) + 4;
            }
        }
        y += 6;
        if (screen.isUnlocked(info)) {
            centred(graphics, Component.translatable("gui.suit_database.unlocked"), w, y, 7054253);
            unlock.hovering = false;
            return;
        }
        // What it costs, filled as far as the player can pay
        record Cost(int u, int v, int have, int need) {}
        List<Cost> costs = new ArrayList<>();
        if (!conditions.isEmpty()) {
            costs.add(new Cost(36, 24, filled, conditions.size()));
        }
        if (info.getIridGoldCost() > 0) {
            costs.add(new Cost(0, 116, Math.min(screen.count(FabricatorUnlockManager.ITEM_IRIDESCENT_GOLD),
                    info.getIridGoldCost()), info.getIridGoldCost()));
        }
        if (info.getTutridiumCost() > 0) {
            costs.add(new Cost(9, 116, Math.min(screen.count(FabricatorUnlockManager.ITEM_TUTRIDIUM_GEM),
                    info.getTutridiumCost()), info.getTutridiumCost()));
        }
        if (info.getXpLevelsCost() > 0) {
            costs.add(new Cost(18, 116, Math.min(screen.level(), info.getXpLevelsCost()), info.getXpLevelsCost()));
        }
        int sum = costs.stream().mapToInt(Cost::have).sum();
        int index = 0;
        int cx = x;
        for (Cost cost : costs) {
            if (cost.v < 116) {
                tint(graphics, TEXT);
            }
            icon(graphics, cx, y - 1, cost.u, cost.v, index, cost.have, partialTick);
            graphics.setColor(1, 1, 1, 1);
            int have = cost.have;
            index += have;
            if (screen.isUnlocking()) {
                have = Mth.clamp(have - index + screen.unlockAmount(), 0, cost.need);
            }
            String amount = have + "/" + cost.need;
            graphics.drawString(screen.font(), amount, cx + 12, y, TEXT, false);
            cx += screen.font().width(amount) + 18;
        }
        if (costs.isEmpty()) {
            y -= 12;
        }
        y += line + 2;
        float shift = unlock.y;
        unlock.x += x;
        unlock.y = shift + y;
        unlock.width = w - 20;
        unlock.height = 16;
        unlock.check(mouseX, mouseY);
        int rim = 4615027, fill = 2107434, label = 4615027, fade = 0;
        if (!screen.isUnlocking() && screen.canUnlock(info)) {
            rim = fill = TEXT;
            label = 0xFFFFFF;
            if (unlock.hover > 0) {
                fade = Math.round(200 * unlock.hover);
                rim = Shapes.blend(TEXT, 4615027, unlock.hover);
            }
        } else {
            unlockHovered = unlock.hovering;
            unlock.hovering = false;
        }
        float x1 = x, x2 = x + unlock.width, y1 = y, y2 = y + unlock.height;
        Shapes.quad(graphics, new float[]{x2, x1, x1, x2}, new float[]{y1, y1, y2, y2}, new int[]{rim, rim, rim, rim},
                new int[]{128, 128, 16, 16});
        Shapes.quad(graphics, new float[]{x2 - 1, x1 + 1, x1 + 1, x2 - 1}, new float[]{y1 + 1, y1 + 1, y2 - 1, y2 - 1},
                new int[]{fill, fill, fill, fill}, new int[]{200 - fade, 200 - fade, fade, fade});
        Component text = Component.translatable("gui.suit_database.unlock");
        graphics.drawString(screen.font(), text, x + (int) (unlock.width - screen.font().width(text)) / 2, y + 4, label, false);
    }

    private static void tint(GuiGraphics graphics, int colour) {
        graphics.setColor((colour >> 16 & 255) / 255f, (colour >> 8 & 255) / 255f, (colour & 255) / 255f, 1);
    }

    /** A price icon, and while unlocking the ones flying from it to the node. */
    private void icon(GuiGraphics graphics, int x, int y, int u, int v, int index, int filled, float partialTick) {
        graphics.blit(SuitTreeScreen.WIDGETS, x, y, u, v, 9, 9);
        float treeX = screen.tree.x(partialTick), treeY = screen.tree.y(partialTick), scale = screen.tree.zoom(partialTick);
        float left = screen.width - width() * Shapes.curve(Mth.lerp(partialTick, prevOpen, open));
        for (Node.Particle particle : particles) {
            if (particle.index >= index && particle.index < index + filled) {
                float f = 1 - particle.time(partialTick);
                float tx = Mth.cos(f * Mth.HALF_PI), ty = 1 - Mth.sin(f * Mth.HALF_PI);
                for (float[] p : selected.positions) {
                    graphics.pose().pushPose();
                    graphics.pose().translate((treeX + p[0] * scale - x - 4.5f - left) * tx,
                            (treeY + p[1] * scale - y - 4.5f) * ty, 300);
                    graphics.blit(SuitTreeScreen.WIDGETS, x, y, u, v, 9, 9);
                    graphics.pose().popPose();
                }
            }
        }
    }

    /** The suit, turning, on a figure of the player. */
    private void model(GuiGraphics graphics, int x, int y, float partialTick) {
        Hero hero = HeroRegistry.get(selected.info.getSuitId());
        if (hero == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (model == null) {
            model = new RemotePlayer(mc.level, mc.player.getGameProfile());
            model.setPos(0, -1000, 0);
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET}) {
            model.setItemSlot(slot, hero.getRequiredSlots().contains(slot)
                    ? SuperheroArmorItem.createSuitPiece(hero, slot) : ItemStack.EMPTY);
        }
        float spin = Mth.wrapDegrees(screen.ticks(partialTick) * 2);
        model.yBodyRot = model.yBodyRotO = 180 + spin;
        model.setYRot(180 + spin);
        model.yHeadRot = model.yHeadRotO = 180 + spin;
        model.setXRot(0);
        Quaternionf tilt = new Quaternionf().rotateX(10 * Mth.DEG_TO_RAD);
        Quaternionf upright = new Quaternionf().rotateZ(Mth.PI).mul(tilt);
        InventoryScreen.renderEntityInInventory(graphics, x, y, 70, upright, tilt, model);
    }
}
