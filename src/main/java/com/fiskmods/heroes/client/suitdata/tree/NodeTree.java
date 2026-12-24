package com.fiskmods.heroes.client.suitdata.tree;

import com.fiskmods.heroes.client.suitdata.SuitTreeScreen;
import com.fiskmods.heroes.common.recipe.FabricatorNodeInfo;
import com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

/**
 * The original {@code NodeTree}: the upgrades in a ring; all nodes or all suits in a honeycomb; or one node in the
 * middle with what it needs below and what it leads to above.
 */
public class NodeTree {
    public enum Overview { NODES, SUITS }

    private record Line(Node parent, Node child, float[] from, float[] to) {}

    private record Step(@Nullable Node focused, @Nullable Overview overview) {}

    private final SuitTreeScreen screen;
    private final List<Node> all = new ArrayList<>();
    private final List<Node> nodes = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private final LinkedList<Step> history = new LinkedList<>();
    private Node focused;
    private Node hovered;
    private Overview overview;
    private float[] bounds;
    private float panX, prevPanX, panY, prevPanY, targetX, targetY;
    private float zoom = 1, prevZoom = 1;
    private int zoomStep;
    private boolean navigating;
    private float navTime = 1, prevNavTime = 1;

    public NodeTree(SuitTreeScreen screen) {
        this.screen = screen;
    }

    public Node hovered() {
        return hovered;
    }

    public Node focused() {
        return focused;
    }

    public Overview overview() {
        return overview;
    }

    public Node find(ResourceLocation id) {
        return all.stream().filter(n -> n.info.getId().equals(id)).findFirst().orElse(null);
    }

    public boolean canGoBack() {
        return !history.isEmpty();
    }

    public void init() {
        FabricatorRecipeRegistry.ensureLoaded();
        String focusedId = focused == null ? null : focused.info.getId().toString();
        nodes.clear();
        lines.clear();
        all.clear();
        Map<ResourceLocation, Node> byId = new HashMap<>();
        for (FabricatorNodeInfo info : FabricatorRecipeRegistry.getAllNodes()) {
            if (!info.isHideUntilAvailable() || screen.isUnlocked(info) || screen.canUnlock(info)) {
                Node node = new Node(info);
                all.add(node);
                byId.put(info.getId(), node);
            }
        }
        all.sort(Node.ORDER);
        for (Node node : all) {
            for (ResourceLocation key : node.info.getRequirements()) {
                Node parent = byId.get(key);
                if (parent != null) {
                    parent.addChild(node);
                }
            }
        }
        focused = focusedId == null ? null : byId.get(ResourceLocation.tryParse(focusedId));
        float minX = 0, minY = 13.856406f, maxX = 0, maxY = 0;
        if (focused != null && overview == null) {
            float[] centre = new float[2];
            nodes.add(focused);
            focused.positions.add(centre);
            below(focused, centre);
            above(focused);
            for (Node node : nodes) {
                for (float[] p : node.positions) {
                    minX = Math.min(minX, p[0] + 12);
                    minY = Math.min(minY, p[1] + 13.856406f);
                    maxX = Math.max(maxX, p[0] - 12);
                    maxY = Math.max(maxY, p[1] - 13.856406f);
                }
            }
        } else if (overview != null) {
            String wanted = screen.search().toLowerCase(java.util.Locale.ROOT);
            all.stream().filter(n -> n.info.isSuitNode() == (overview == Overview.SUITS)
                    && n.name().toLowerCase(java.util.Locale.ROOT).contains(wanted)).forEach(nodes::add);
            float size = nodes.size();
            int columns = 1;
            while (columns < 15 && Math.min(size / columns * 3, size) > columns) {
                columns++;
            }
            float half = columns * 24 / 2f + 6;
            float y = 0;
            boolean shifted = false;
            int i = 0;
            for (Node node : nodes) {
                node.positions.add(new float[]{(i + (shifted ? 1 : 0.5f)) * 24 - half, y});
                if (++i >= columns) {
                    i = 0;
                    y += 20.784609f;
                    shifted = !shifted;
                }
            }
            minX = -half + 12;
            minY = 13.856406f;
            maxX = half - 12;
            maxY = y - 13.856406f;
        } else {
            all.stream().filter(n -> n.info.isLevelable()).forEach(nodes::add);
            float radius = Math.max((float) (30 * nodes.size() / 2f / Math.PI), 30);
            int i = 0;
            for (Node node : nodes) {
                float angle = (float) Math.toRadians(i++ * 360f / nodes.size() - 90);
                float x = Mth.cos(angle) * radius, y = Mth.sin(angle) * radius;
                node.positions.add(new float[]{x, y});
                minX = Math.min(minX, x + 12);
                minY = Math.min(minY, y + 13.856406f);
                maxX = Math.max(maxX, x - 12);
                maxY = Math.max(maxY, y - 13.856406f);
            }
        }
        bounds = new float[]{minX, minY, maxX - minX, maxY - minY};
        targetX = 0;
        targetY = Mth.clamp(-bounds[1] - bounds[3] / 2, -screen.height / 3f, screen.height / 3f);
        resized();
    }

    public void resized() {
        if (bounds != null) {
            targetY = Math.max(Mth.clamp(targetY, -screen.height / 3f, screen.height / 3f), -screen.height / 2f + 54);
        }
    }

    /** What the node needs, each under its own. */
    private void below(Node node, float[] at) {
        Map<Node, Map.Entry<Integer, List<Node>>> widths = null;
        List<Node> cut = null;
        if (screen.pruning()) {
            node.parentTreeWidth(widths = new HashMap<>(), cut = new ArrayList<>());
        }
        below(node, at, widths, cut);
    }

    private void below(Node node, float[] at, @Nullable Map<Node, Map.Entry<Integer, List<Node>>> widths,
                       @Nullable List<Node> cut) {
        if (node.parents.isEmpty()) {
            return;
        }
        float step = 30, drop = 43, total = 0;
        boolean prune = widths != null;
        List<Node> parents = node.parents;
        if (prune) {
            var copy = new HashMap<>(widths);
            parents = new ArrayList<>();
            for (Node parent : node.parents) {
                var entry = copy.remove(parent);
                if (entry != null) {
                    parents.add(parent);
                    parent.forEachGrandparent(copy::remove);
                    total += entry.getKey() * step;
                }
            }
            if (cut != null && !cut.isEmpty()) {
                total += step;
            }
        } else {
            for (Node parent : node.parents) {
                total += parent.parentTreeWidth() * step;
            }
        }
        float x = -total / 2;
        for (Node parent : parents) {
            var entry = prune ? widths.remove(parent) : null;
            if (prune && entry == null) {
                continue;
            }
            float half = (prune ? entry.getKey() : parent.parentTreeWidth()) * step / 2;
            x += half;
            float[] p = {at[0] + x, at[1] + drop};
            lines.add(new Line(parent, node, at, p));
            nodes.add(parent);
            parent.positions.add(p);
            below(parent, p, widths, entry != null ? entry.getValue() : new ArrayList<>());
            x += half;
        }
        if (cut != null && !cut.isEmpty()) {
            Node stub = new Node(cut);
            float[] p = {at[0] + x + step / 2, at[1] + drop};
            lines.add(new Line(stub, node, at, p));
            nodes.add(stub);
            stub.positions.add(p);
        }
    }

    /** What the node leads to: a fan, or a honeycomb when there are many. */
    private void above(Node node) {
        int count = node.children.size();
        if (count == 0) {
            return;
        }
        if (count > (node.parents.isEmpty() ? 16 : 8)) {
            float half = Mth.floor(Mth.sqrt(count)) * 24 / 2f;
            float left = -half - 6, x = left, y = -43;
            boolean shifted = false;
            for (Node child : node.children) {
                float[] p = {x + (shifted ? 12 : 0), y};
                child.positions.add(p);
                lines.add(new Line(node, child, p, new float[2]));
                nodes.add(child);
                x += 24;
                if (x > half) {
                    x = left;
                    y -= 20.784609f;
                    shifted = !shifted;
                }
            }
            return;
        }
        float step = 30;
        float spread = node.parents.isEmpty() && count > 4 ? 360 : 112.5f * Math.min(count, 4) / 3;
        float offset = 90 + spread / 2;
        float radius = Math.max((float) (step * count / Math.PI * 180 / spread), step);
        for (int i = 0; i < count; i++) {
            Node child = node.children.get(i);
            float angle = (float) Math.toRadians((i + 0.5f) * spread / count - offset);
            float[] p = {Mth.cos(angle) * radius, Mth.sin(angle) * radius};
            child.positions.add(p);
            lines.add(new Line(node, child, p, new float[2]));
            nodes.add(child);
        }
    }

    public void update() {
        prevNavTime = navTime;
        prevPanX = panX;
        prevPanY = panY;
        prevZoom = zoom;
        float speed = 1 / 6f;
        if (navigating) {
            if (navTime >= 1) {
                navigating = false;
                init();
            }
            if (navTime < 1) {
                navTime += speed;
            }
        } else if (navTime > 0) {
            navTime -= speed;
        }
        zoom += (1 + zoomStep * 0.25f - zoom) / 4;
        panX += (targetX - panX) / 3;
        panY += (targetY - panY) / 3;
        nodes.forEach(Node::update);
    }

    public void show(@Nullable Overview type) {
        if (!navigating && (overview != type || type == null && focused != null)) {
            focus(null, true);
            overview = type;
            screen.sidebar.select(null);
        }
    }

    public boolean navigate(Node node) {
        if (navigating || node == focused) {
            return false;
        }
        focus(node, true);
        overview = null;
        return true;
    }

    public void back() {
        Step step = history.pollLast();
        if (step != null) {
            focus(step.focused, false);
            overview = step.overview;
            if (overview != null) {
                screen.sidebar.select(null);
            }
        }
    }

    private void focus(@Nullable Node node, boolean save) {
        if (save) {
            history.add(new Step(focused, overview));
        }
        focused = node;
        navigating = true;
        zoomStep = 0;
    }

    public float x(float partialTick) {
        return screen.width / 2f + Mth.lerp(partialTick, prevPanX, panX);
    }

    public float y(float partialTick) {
        return screen.height / 2f + Mth.lerp(partialTick, prevPanY, panY);
    }

    public float zoom(float partialTick) {
        return Mth.lerp(partialTick, prevZoom, zoom);
    }

    public void resetZoom() {
        zoomStep = 0;
    }

    public void scroll(double delta) {
        zoomStep = Mth.clamp(zoomStep + (int) Math.signum(delta), -2, 2);
        limit(1 + zoomStep * 0.25f);
    }

    public void drag(double dx, double dy) {
        targetX += dx;
        targetY += dy;
        limit(zoom);
    }

    private void limit(float scale) {
        if (bounds != null) {
            targetX = Mth.clamp(targetX, -(bounds[0] + bounds[2]) * scale - screen.width / 2f,
                    screen.width / 2f - bounds[0] * scale);
            targetY = Mth.clamp(targetY, -(bounds[1] + bounds[3]) * scale - screen.height / 2f,
                    screen.height / 2f - bounds[1] * scale);
        }
    }

    public void draw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float ticks = screen.ticks(partialTick);
        float nav = 1 - Shapes.curve(Mth.lerp(partialTick, prevNavTime, navTime));
        float x = x(partialTick), y = y(partialTick), scale = zoom(partialTick);
        hovered = screen.sidebar.isUnlockHovered() || mouseX == Integer.MIN_VALUE ? null
                : nodes.stream().filter(n -> n.under((mouseX - x) / scale, (mouseY - y) / scale)).findFirst().orElse(null);
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1);
        double guiScale = screen.guiScale();
        for (Line line : lines) {
            draw(graphics, line, nav, ticks, (float) (3 / guiScale));
        }
        for (Node node : nodes) {
            node.draw(graphics, screen, this, nav, ticks, partialTick);
        }
        label(graphics, x, nav, scale, partialTick);
        graphics.pose().popPose();
    }

    private void draw(GuiGraphics graphics, Line line, float nav, float ticks, float width) {
        int colour = 3556423;
        if (line.child.info != null && screen.isUnlocked(line.child.info)) {
            colour = 7581884;
        } else if (line.child.info != null && screen.canUnlock(line.child.info)) {
            colour = Shapes.blend(10606234, 4683585, Mth.sin((ticks + 7) / 20 * Mth.PI) / 2 + 0.5f);
        }
        float[] p1 = line.from, p2 = line.to;
        float angle = (float) Math.atan2(p2[0] - p1[0], p2[1] - p1[1]);
        float sa = Mth.sin(angle), ca = Mth.cos(angle);
        float sa2 = Mth.sin(angle + Mth.HALF_PI) * 0.5f, ca2 = Mth.cos(angle + Mth.HALF_PI) * 0.5f;
        Shapes.line(graphics, p1[0] * nav, p1[1] * nav, p2[0] * nav, p2[1] * nav, width, colour);
        float length = 5;
        float tipX = p1[0] + sa * 27.712812f * 0.5f, tipY = p1[1] + ca * 27.712812f * 0.5f;
        Shapes.triangle(graphics, colour, 255, 255, tipX * nav, tipY * nav,
                (tipX + (sa + sa2) * length) * nav, (tipY + (ca + ca2) * length) * nav,
                (tipX + (sa - sa2) * length) * nav, (tipY + (ca - ca2) * length) * nav);
    }

    /** The name of the hovered node, typed out beside it. */
    private void label(GuiGraphics graphics, float x, float nav, float scale, float partialTick) {
        if (hovered == null || nav != 1 || hovered.hoverIndex < 0 || hovered.hoverIndex >= hovered.positions.size()) {
            return;
        }
        float[] p = hovered.positions.get(hovered.hoverIndex);
        float time = Math.min(1, hovered.hoverTime(partialTick));
        String name = hovered.name();
        String typed = name.substring(0, Mth.clamp(Math.round(name.length() * time), 0, name.length()));
        if (typed.isEmpty()) {
            return;
        }
        int textWidth = screen.font().width(name);
        float offset = 12;
        boolean left = x + (offset * 1.15f + p[0] * nav + textWidth + 1) * scale >= screen.width;
        offset *= 1 + 0.15f * time;
        float height = screen.font().lineHeight + 4;
        float width = 4 + textWidth * time;
        float min = left ? -width : 0, max = left ? 0 : width;
        int near = left ? 0 : 128, far = left ? 128 : 0;
        if (left) {
            offset = -offset;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(p[0] * nav + offset, p[1] * nav - screen.font().lineHeight / 2 - 2, 400);
        Shapes.quad(graphics, new float[]{max, min, min, max}, new float[]{0, 0, height, height},
                new int[]{11400191, 11400191, 11400191, 11400191},
                new int[]{left ? far : near, left ? near / 2 : far / 2, left ? near / 2 : far / 2, left ? far : near});
        graphics.pose().translate(left ? -2 - textWidth * time : 2, 0, 1);
        graphics.drawString(screen.font(), typed, 1, 3, 4615027, false);
        graphics.drawString(screen.font(), typed, 0, 2, 0xFFFFFF, false);
        graphics.pose().popPose();
    }
}
