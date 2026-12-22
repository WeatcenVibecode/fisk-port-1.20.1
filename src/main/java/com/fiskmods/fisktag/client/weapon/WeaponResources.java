package com.fiskmods.fisktag.client.weapon;

import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import org.mozilla.javascript.Scriptable;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The objects a weapon renderer script builds in {@code init} (original {@code fisktag.client.render.weapon} and the
 * resource holders of the hero pack it shares). Public fields and methods are the script-facing API.
 */
public final class WeaponResources {
    private WeaponResources() {}

    /** A mutable point; scripts assign {@code line.start.x} and call {@code beam.offset.set(...)}. */
    public static final class Point {
        public double x, y, z;

        public void set(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        static void read(Object raw, Point into) {
            if (raw instanceof List<?> list && list.size() >= 3) {
                into.set(number(list.get(0), 0), number(list.get(1), 0), number(list.get(2), 0));
            }
        }
    }

    static double number(Object value, double fallback) {
        return value instanceof Number n ? n.doubleValue() : fallback;
    }

    private static double[] pair(Object raw, double fallback) {
        if (raw instanceof List<?> list && list.size() >= 2) {
            return new double[]{number(list.get(0), fallback), number(list.get(1), fallback)};
        }
        return new double[]{fallback, fallback};
    }

    public static final class Line {
        public final Point start = new Point();
        public final Point end = new Point();
        public final double[] size;
        final long seed;

        Line(Map<?, ?> json) {
            Point.read(json.get("start"), start);
            Point.read(json.get("end"), end);
            size = pair(json.get("size"), 1.0);
            seed = json.get("seed") instanceof Number n ? n.longValue() : (long) (Math.random() * Long.MAX_VALUE);
        }
    }

    public static final class Shape {
        final List<Line> lines = new ArrayList<>();

        public Line bindLine(Object entry) {
            Line line = new Line(entry instanceof Map<?, ?> map ? map : Map.of());
            lines.add(line);
            return line;
        }
    }

    public static final class Beam {
        public final Point offset = new Point();
        public Point firstPerson;
        public final double[] size;
        final long seed;

        Beam(Map<?, ?> json) {
            Point.read(json.get("offset"), offset);
            if (json.get("firstPerson") != null) {
                firstPerson = new Point();
                Point.read(json.get("firstPerson"), firstPerson);
            }
            size = pair(json.get("size"), 1.0);
            seed = json.get("seed") instanceof Number n ? n.longValue() : (long) (Math.random() * Long.MAX_VALUE);
        }

        public Point offsetFor(boolean isFirstPerson) {
            return isFirstPerson && firstPerson != null ? firstPerson : offset;
        }
    }

    public static final class Constellation {
        final List<Beam> beams = new ArrayList<>();

        public Beam bindBeam(Object entry) {
            Beam beam = new Beam(entry instanceof Map<?, ?> map ? map : Map.of());
            beams.add(beam);
            return beam;
        }
    }

    /** {@code renderer.bindBeamProperty()}: the beam a shot of this weapon is drawn with. */
    public static final class BeamProperty {
        public final RenderScriptObjects.ColorRef color = new RenderScriptObjects.ColorRef();
        private final Scriptable scope;
        @Nullable Constellation constellation;
        @Nullable RenderScriptObjects.BeamRendererResource beamRenderer;
        @Nullable private org.mozilla.javascript.Function condition;

        BeamProperty(Scriptable scope) {
            this.scope = scope;
        }

        public boolean isComplete() {
            return constellation != null && !constellation.beams.isEmpty() && beamRenderer != null
                    && beamRenderer.definition != null;
        }

        public BeamProperty setConstellation(Constellation value) {
            constellation = value;
            return this;
        }

        public BeamProperty setRenderer(RenderScriptObjects.BeamRendererResource value) {
            beamRenderer = value;
            return this;
        }

        public BeamProperty setCondition(org.mozilla.javascript.Function fn) {
            condition = fn;
            return this;
        }

        boolean isActive(WeaponEntity entity) {
            return condition == null || RenderScriptObjects.invokeJsBoolean(scope, condition, entity, true);
        }
    }

    /** {@code renderer.createLineEffect()}: beam-shaped lines attached to the weapon (charge effects). */
    public static final class LineEffect {
        public final RenderScriptObjects.ColorRef color = new RenderScriptObjects.ColorRef();
        public double progress = 1.0;
        public double opacity = 1.0;
        final Point offset = new Point();
        final Point rotation = new Point();
        final Point scale = new Point();
        @Nullable Shape shape;
        @Nullable RenderScriptObjects.BeamRendererResource beamRenderer;
        /** Set by {@link #render()}; the lines are drawn after the model and the flag cleared. */
        boolean pending;

        LineEffect() {
            scale.set(1, 1, 1);
        }

        public LineEffect setOffset(double x, double y, double z) {
            offset.set(x, y, z);
            return this;
        }

        public LineEffect setRotation(double x, double y, double z) {
            rotation.set(x, y, z);
            return this;
        }

        public LineEffect setScale(double x, double y, double z) {
            scale.set(x, y, z);
            return this;
        }

        public LineEffect setScale(double value) {
            return setScale(value, value, value);
        }

        public LineEffect setShape(Shape value) {
            shape = value;
            return this;
        }

        public LineEffect setRenderer(RenderScriptObjects.BeamRendererResource value) {
            beamRenderer = value;
            return this;
        }

        public void render() {
            if (opacity > 0 && progress > 0 && shape != null && !shape.lines.isEmpty()) {
                pending = true;
            }
        }
    }

    public static final class Overlay {
        public final RenderScriptObjects.TextureRef texture = new RenderScriptObjects.TextureRef();
        public double opacity = 1.0;
    }

    public static final class Cutout {
        public final double[] pos, size, axis;

        Cutout(Map<?, ?> json) {
            pos = pair(json.get("pos"), 0);
            size = pair(json.get("size"), 0);
            axis = pair(json.get("axis"), 0);
        }
    }

    public static final class Crosshair {
        public final RenderScriptObjects.TextureRef texture = new RenderScriptObjects.TextureRef();
        public double opacity = 1.0;
        public int width = 16;
        public int height = 16;
        public double baseDistance;
        public double dilationDistance;
        public double compressionDistance;
        @Nullable List<Cutout> cutouts;

        public void setCutouts(Object array) {
            List<Cutout> out = new ArrayList<>();
            if (array instanceof Iterable<?> items) {
                for (Object item : items) {
                    if (item instanceof Map<?, ?> map) {
                        out.add(new Cutout(map));
                    }
                }
            }
            cutouts = out.isEmpty() ? null : out;
        }

        public List<Cutout> cutouts() {
            return cutouts == null ? List.of() : cutouts;
        }
    }
}
