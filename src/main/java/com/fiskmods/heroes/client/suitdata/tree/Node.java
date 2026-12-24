package com.fiskmods.heroes.client.suitdata.tree;

import com.fiskmods.heroes.client.suitdata.SuitTreeScreen;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.fiskmods.heroes.common.recipe.FabricatorNodeInfo;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One hexagon of the tree (original {@code Node}); {@link #clipped} makes it the "+n more" stub. */
public class Node {
    public static final Comparator<Node> ORDER = Comparator
            .comparing((Node n) -> n.info != null && n.info.isSuitNode() ? 1 : 0)
            .thenComparing(n -> n.info != null && n.info.isSuitNode() ? n.info.getSuitId().toString() : n.name());
    private static final float[] SCALES = {1.0f, 0.9f, 0.8f};

    /** Null for the stub. */
    @Nullable
    public final FabricatorNodeInfo info;
    @Nullable
    public final List<Node> clipped;
    public final List<Node> parents = new ArrayList<>();
    public final List<Node> children = new ArrayList<>();
    /** It may be drawn more than once: a requirement shared by two branches. */
    public final List<float[]> positions = new ArrayList<>();
    public final List<Particle> particles = new ArrayList<>();
    public Node highlightedBy;
    public int hoverIndex = -1;
    private float hover, prevHover;
    private boolean hovering;

    public Node(FabricatorNodeInfo info) {
        this.info = info;
        this.clipped = null;
    }

    Node(List<Node> clipped) {
        this.info = null;
        this.clipped = clipped;
    }

    /** The original {@code GuiParticle}. */
    public static final class Particle {
        public final int index;
        private final int length;
        private int age;

        public Particle(int index, int length) {
            this.index = index;
            this.length = length;
        }

        public boolean update() {
            return ++age > length;
        }

        public float time(float partialTick) {
            return (age + partialTick - 1) / length;
        }
    }

    public String name() {
        return info == null ? Component.translatable("gui.suit_database.branch", clipped.size()).getString()
                : Component.translatable(info.getDisplayNameKey()).getString();
    }

    public void addChild(Node child) {
        child.parents.add(this);
        child.parents.sort(ORDER);
        children.add(child);
        children.sort(ORDER);
    }

    int parentTreeWidth() {
        return parents.isEmpty() ? 1 : parents.stream().mapToInt(Node::parentTreeWidth).sum();
    }

    int parentTreeWidth(Map<Node, Map.Entry<Integer, List<Node>>> width, List<Node> cut) {
        if (width.containsKey(this)) {
            cut.add(this);
            return 0;
        }
        if (parents.isEmpty()) {
            width.put(this, Map.entry(1, new ArrayList<>()));
            return 1;
        }
        List<Node> own = new ArrayList<>();
        int sum = parents.stream().mapToInt(t -> t.parentTreeWidth(width, own)).sum();
        int result = own.isEmpty() ? sum : sum + 1;
        width.put(this, Map.entry(result, own));
        return result;
    }

    void forEachGrandparent(java.util.function.Consumer<Node> action) {
        for (Node parent : parents) {
            action.accept(parent);
            parent.forEachGrandparent(action);
        }
    }

    public void update() {
        prevHover = hover;
        hover += ((hovering ? 1 : 0) - hover) / 2.5f;
        particles.removeIf(Particle::update);
    }

    public float hoverTime(float partialTick) {
        return Mth.lerp(partialTick, prevHover, hover);
    }

    public boolean under(float x, float y) {
        hoverIndex = -1;
        for (int i = 0; i < positions.size(); i++) {
            float[] p = positions.get(i);
            if (x >= p[0] - 12 && x < p[0] + 12 && y >= p[1] - 13.856406f && y < p[1] + 13.856406f) {
                hoverIndex = i;
                return true;
            }
        }
        return false;
    }

    /** 2 open, 1 can be opened right now, 0 locked. */
    int[] colours(int status, float ticks, float partialTick) {
        float t = hoverTime(partialTick);
        int[] colours = new int[3];
        if (status == 2) {
            colours[1] = 11400191;
            colours[2] = Shapes.blend(4615027, 7054253, t);
        } else if (status == 1) {
            colours[1] = Shapes.blend(10606234, 4683585, Mth.sin(ticks / 20 * Mth.PI) / 2 + 0.5f);
            colours[2] = Shapes.blend(3358513, 7440748, t);
        } else {
            colours[1] = 3556423;
            colours[2] = Shapes.blend(2107434, 5334120, t);
        }
        return colours;
    }

    void draw(GuiGraphics graphics, SuitTreeScreen screen, NodeTree tree, float nav, float ticks, float partialTick) {
        hovering = this == tree.hovered();
        boolean open, ready;
        if (info != null) {
            open = screen.isUnlocked(info);
            ready = screen.canUnlock(info);
        } else {
            open = clipped.stream().allMatch(n -> screen.isUnlocked(n.info));
            ready = !open && clipped.stream().anyMatch(n -> screen.canUnlock(n.info));
            if (hovering) {
                clipped.forEach(n -> n.highlightedBy = this);
            }
        }
        int status = ready ? 1 : open ? 2 : 0;
        int[] colours = colours(status, ticks, partialTick);
        boolean selected = info != null && this == screen.sidebar.selected();
        colours[0] = selected ? Shapes.blend(0xFFFFFF, 9539985, Mth.sin(ticks / 10 * Mth.PI) / 2 + 0.5f) : 0;
        float t = hoverTime(partialTick);
        if (highlightedBy != null) {
            float f = highlightedBy.hoverTime(partialTick);
            colours[1] = Shapes.blend(colours[1], 16179847, f);
            colours[2] = Shapes.blend(colours[2], 6511678, f);
            t = Math.max(t, f);
        }
        float scale = 1 + 0.15f * t;
        for (float[] p : positions) {
            float grow = 0, fade = 0, s = scale;
            int[] after = null;
            if (ready && selected && (grow = screen.unlockTime(partialTick)) > 0) {
                after = colours(2, ticks, partialTick);
                s -= Mth.sin(Mth.PI * grow) * 0.1f;
                fade = Shapes.curve(Math.max(grow - 0.333f, 0) * 1.5f);
                grow = Shapes.curve(Math.min(grow * 2, 1));
            }
            graphics.pose().pushPose();
            graphics.pose().translate(p[0] * nav, p[1] * nav,
                    (this == tree.focused() ? 20 : 0) + (s > 1 ? (hovering ? 40 : 20) : 0));
            graphics.pose().scale(s, s, 1);
            background(graphics, colours, after, grow, fade);
            for (Particle particle : particles) {
                float f = particle.time(partialTick);
                Shapes.hexagon(graphics, f * 1.5f, 11400191, 11400191, Math.round(127 * Mth.sin(Mth.PI * f)), 0);
            }
            icon(graphics, screen, ready || open);
            if (!open) {
                graphics.pose().translate(0, 0, 200);
                if (grow > 0) {
                    // The padlock falls apart
                    graphics.setColor(1, 1, 1, 1 - grow * grow);
                    graphics.pose().pushPose();
                    graphics.pose().translate(5 + grow * 8, 4 - grow * 4, 0);
                    graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(65 * grow));
                    graphics.blit(SuitTreeScreen.WIDGETS, 0, 0, 36, 42, 7, 3);
                    graphics.pose().popPose();
                    graphics.pose().pushPose();
                    graphics.pose().translate(5 + grow * 2, 7 + grow * 4, 0);
                    graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-20 * grow));
                    graphics.blit(SuitTreeScreen.WIDGETS, 0, 0, 36, 45, 7, 4);
                    graphics.pose().popPose();
                    graphics.setColor(1, 1, 1, 1);
                } else {
                    graphics.blit(SuitTreeScreen.WIDGETS, 5, 4, 36, 42, 7, 7);
                }
            }
            graphics.pose().popPose();
        }
    }

    private static void background(GuiGraphics graphics, int[] colours, @Nullable int[] after, float grow, float fade) {
        for (int i = 0; i < colours.length; i++) {
            float scale = SCALES[i];
            for (int j = 0; j < (i != 0 && after != null ? 2 : 1); j++) {
                int colour = (j == 0 ? colours : after)[i];
                int alpha = 255;
                if (j > 0) {
                    alpha = (int) (255 * fade);
                    scale *= grow;
                }
                if (i == 0 && colour == 0) {
                    continue;
                }
                Shapes.hexagon(graphics, scale, colour, Shapes.blend(colour, 0, 0.33f), alpha, 255);
            }
        }
    }

    private void icon(GuiGraphics graphics, SuitTreeScreen screen, boolean bright) {
        float shade = bright ? 1 : 0.5f;
        graphics.setColor(shade, shade, shade, 1);
        String text = info == null ? "..." : info.getIconText();
        ItemStack stack = info == null ? ItemStack.EMPTY : stack(info);
        ResourceLocation texture = info == null || info.getIconTexture() == null ? null
                : ResourceLocation.tryParse(info.getIconTexture());
        if (!stack.isEmpty()) {
            graphics.renderFakeItem(stack, -8, -8);
        } else if (texture != null) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 100);
            graphics.blit(texture, -8, -8, 0, 0, 16, 16, 16, 16);
            graphics.pose().popPose();
        } else if (text != null) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 100);
            graphics.drawCenteredString(screen.font(), text, 0, -4, bright ? 0xFFFFFF : 0x808080);
            graphics.pose().popPose();
        }
        graphics.setColor(1, 1, 1, 1);
    }

    private static final Map<FabricatorNodeInfo, ItemStack> STACKS = new HashMap<>();

    public static ItemStack stack(FabricatorNodeInfo info) {
        return STACKS.computeIfAbsent(info, node -> {
            if (node.getSuitId() != null) {
                Hero hero = HeroRegistry.get(node.getSuitId());
                if (hero != null && !hero.getRequiredSlots().isEmpty()) {
                    return SuperheroArmorItem.createSuitPiece(hero, hero.getRequiredSlots().contains(EquipmentSlot.HEAD)
                            ? EquipmentSlot.HEAD : hero.getRequiredSlots().get(0));
                }
            }
            return node.getIconItem() == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(node.getIconItem()));
        });
    }
}
