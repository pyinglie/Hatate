package club.nankai.mc.hatate.data;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Axis-aligned cuboid region.
 */
public class Region {
    private String name;
    private String dimension; // namespace:path
    private int minX, minY, minZ;
    private int maxX, maxY, maxZ;
    private long createdTime;
    private String createdBy;
    private String question; // bound question (player-settable)

    public Region() {
    }

    public Region(String name, ResourceKey<Level> dim, BlockPos a, BlockPos b, String createdBy) {
        this.name = name;
        this.dimension = dim.location().toString();
        this.minX = Math.min(a.getX(), b.getX());
        this.minY = Math.min(a.getY(), b.getY());
        this.minZ = Math.min(a.getZ(), b.getZ());
        this.maxX = Math.max(a.getX(), b.getX());
        this.maxY = Math.max(a.getY(), b.getY());
        this.maxZ = Math.max(a.getZ(), b.getZ());
        this.createdBy = createdBy;
        this.createdTime = System.currentTimeMillis();
        this.question = "";
    }

    public boolean contains(ResourceKey<Level> dim, BlockPos p) {
        if (!dimension.equals(dim.location().toString())) return false;
        int x = p.getX(), y = p.getY(), z = p.getZ();
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    public long volume() {
        return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
    }

    public String getName() {
        return name;
    }

    public String getDimension() {
        return dimension;
    }

    public int getMinX() {
        return minX;
    }

    public int getMinY() {
        return minY;
    }

    public int getMinZ() {
        return minZ;
    }

    public int getMaxX() {
        return maxX;
    }

    public int getMaxY() {
        return maxY;
    }

    public int getMaxZ() {
        return maxZ;
    }

    public long getCreatedTime() {
        return createdTime;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getQuestion() {
        return question == null ? "" : question;
    }

    public void setQuestion(String q) {
        this.question = q == null ? "" : q;
    }
}