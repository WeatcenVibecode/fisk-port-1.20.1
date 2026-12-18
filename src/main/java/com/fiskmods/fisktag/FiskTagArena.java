package com.fiskmods.fisktag;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Spatial definition of a FiskTag laser-tag arena: bounding box, team spawns, and control points.
 */
public final class FiskTagArena {
    public record ArenaBounds(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        public static ArenaBounds fromCorners(double x1, double y1, double z1, double x2, double y2, double z2) {
            return new ArenaBounds(
                    Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
                    Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2)
            );
        }

        public boolean contains(double x, double y, double z) {
            return x >= minX && x <= maxX
                    && y >= minY && y <= maxY
                    && z >= minZ && z <= maxZ;
        }

        public double[] clamp(double x, double y, double z) {
            return new double[]{
                    Math.max(minX + 0.5, Math.min(maxX - 0.5, x)),
                    Math.max(minY + 0.1, Math.min(maxY - 0.1, y)),
                    Math.max(minZ + 0.5, Math.min(maxZ - 0.5, z))
            };
        }
    }

    public record SpawnPoint(FiskTagTeam team, double x, double y, double z, float yaw) {}

    public static final class ControlPoint {
        private final String id;
        private final double x;
        private final double y;
        private final double z;
        private final double radius;
        private FiskTagTeam owner = FiskTagTeam.NONE;
        private FiskTagTeam capturingTeam = FiskTagTeam.NONE;
        private int captureProgress = 0;

        public ControlPoint(String id, double x, double y, double z, double radius) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.z = z;
            this.radius = Math.max(1.5, radius);
        }

        public String getId() { return id; }
        public double getX() { return x; }
        public double getY() { return y; }
        public double getZ() { return z; }
        public double getRadius() { return radius; }
        public FiskTagTeam getOwner() { return owner; }
        public FiskTagTeam getCapturingTeam() { return capturingTeam; }
        public int getCaptureProgress() { return captureProgress; }

        public boolean isInside(double px, double py, double pz) {
            double dx = px - x;
            double dy = py - y;
            double dz = pz - z;
            return (dx * dx + dz * dz) <= (radius * radius) && Math.abs(dy) <= 4.0;
        }

        /**
         * Advances capture progress by 1 tick based on players currently inside this point.
         * @return the team that newly captured the point this tick, or {@code null} if unchanged.
         */
        @Nullable
        public FiskTagTeam tickCapture(int redCount, int blueCount, int captureTicksRequired) {
            if (redCount > 0 && blueCount > 0) {
                // Contested
                return null;
            }
            if (redCount == 0 && blueCount == 0) {
                return null;
            }
            FiskTagTeam present = redCount > 0 ? FiskTagTeam.RED : FiskTagTeam.BLUE;
            if (present == owner) {
                return null;
            }
            if (capturingTeam != present) {
                capturingTeam = present;
                captureProgress = Math.max(0, captureProgress - 2);
                if (captureProgress == 0) {
                    captureProgress = 1;
                }
                return null;
            }
            captureProgress++;
            if (captureProgress >= Math.max(1, captureTicksRequired)) {
                owner = present;
                captureProgress = 0;
                capturingTeam = FiskTagTeam.NONE;
                return owner;
            }
            return null;
        }

        public void reset() {
            owner = FiskTagTeam.NONE;
            capturingTeam = FiskTagTeam.NONE;
            captureProgress = 0;
        }
    }

    private boolean enabled = true;
    @Nullable
    private ArenaBounds bounds;
    private final Map<FiskTagTeam, List<SpawnPoint>> spawns = new EnumMap<>(FiskTagTeam.class);
    private final Map<String, ControlPoint> controlPoints = new LinkedHashMap<>();

    public FiskTagArena() {
        for (FiskTagTeam t : FiskTagTeam.values()) {
            spawns.put(t, new ArrayList<>());
        }
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    @Nullable
    public ArenaBounds getBounds() { return bounds; }
    public void setBounds(@Nullable ArenaBounds bounds) { this.bounds = bounds; }

    public boolean isInsideBounds(double x, double y, double z) {
        return bounds == null || bounds.contains(x, y, z);
    }

    public void addSpawn(FiskTagTeam team, double x, double y, double z, float yaw) {
        spawns.get(team).add(new SpawnPoint(team, x, y, z, yaw));
    }

    public void setSingleSpawn(FiskTagTeam team, double x, double y, double z, float yaw) {
        List<SpawnPoint> list = spawns.get(team);
        list.clear();
        list.add(new SpawnPoint(team, x, y, z, yaw));
    }

    public List<SpawnPoint> getSpawns(FiskTagTeam team) {
        return Collections.unmodifiableList(spawns.get(team));
    }

    @Nullable
    public SpawnPoint getSpawnFor(FiskTagTeam team, int index) {
        List<SpawnPoint> list = spawns.get(team);
        if (list.isEmpty()) return null;
        return list.get(Math.floorMod(index, list.size()));
    }

    public void addControlPoint(String id, double x, double y, double z, double radius) {
        controlPoints.put(id, new ControlPoint(id, x, y, z, radius));
    }

    public Map<String, ControlPoint> getControlPoints() {
        return Collections.unmodifiableMap(controlPoints);
    }

    public void resetControlPoints() {
        for (ControlPoint cp : controlPoints.values()) {
            cp.reset();
        }
    }
}
