package dev.hurens0hn.additions.breeding;

import dev.hurens0hn.additions.block.WeedCropBlock;
import dev.hurens0hn.additions.block.WeedCropBlockEntity;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.data.PlayerJournalState;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.registry.ModBlocks;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Performs lightweight on-harvest neighbor scans for in-world crop cross-pollination.
 * Zero per-tick world scans are ever used.
 */
public final class CrossPollinationHelper {
    private CrossPollinationHelper() {
    }

    public static StrainDataComponent mutateHarvestedSeed(
            ServerWorld world,
            BlockPos pos,
            StrainDataComponent base,
            @Nullable ServerPlayerEntity harvester
    ) {
        if (harvester != null) {
            PlayerJournalState.discover(harvester, base.strainId());
        }

        double chance = ConfigManager.get().inWorldCrossPollinationChance;
        if (chance <= 0.0 || world.getRandom().nextDouble() >= chance) {
            return base;
        }

        int radius = ConfigManager.get().crossPollinationRadius;
        List<StrainDataComponent> neighbors = new ArrayList<>();
        BlockPos.Mutable cursor = new BlockPos.Mutable();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    cursor.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (!world.isPosLoaded(cursor)) {
                        continue;
                    }
                    BlockState neighborState = world.getBlockState(cursor);
                    if (neighborState.isOf(ModBlocks.WEED_CROP)
                            && neighborState.get(WeedCropBlock.AGE) >= WeedCropBlock.MAX_AGE - 1
                            && world.getBlockEntity(cursor) instanceof WeedCropBlockEntity neighborBe) {
                        StrainDataComponent nData = neighborBe.getStrainData();
                        if (!nData.strainId().equals(base.strainId())) {
                            neighbors.add(nData);
                        }
                    }
                }
            }
        }

        if (neighbors.isEmpty()) {
            return base;
        }

        StrainDataComponent partner = neighbors.get(world.getRandom().nextInt(neighbors.size()));
        StrainDataComponent child = BreedingManager.breed(base, partner, ItemStack.EMPTY, world.getRandom());
        if (harvester != null) {
            PlayerJournalState.discover(harvester, child.strainId());
        }
        return child;
    }
}
