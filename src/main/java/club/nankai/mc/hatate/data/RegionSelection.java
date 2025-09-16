package club.nankai.mc.hatate.data;

import net.minecraft.core.BlockPos;

/**
 * Temporary per-player selection (two corners).
 */
public class RegionSelection {
    private BlockPos pos1;
    private BlockPos pos2;

    public BlockPos getPos1() {
        return pos1;
    }

    public void setPos1(BlockPos p) {
        this.pos1 = p;
    }

    public BlockPos getPos2() {
        return pos2;
    }

    public void setPos2(BlockPos p) {
        this.pos2 = p;
    }

    public boolean isComplete() {
        return pos1 != null && pos2 != null;
    }
}