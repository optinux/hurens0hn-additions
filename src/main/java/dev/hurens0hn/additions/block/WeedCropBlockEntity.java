package dev.hurens0hn.additions.block;

import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.registry.ModBlockEntities;
import eu.pb4.polymer.virtualentity.api.attachment.BlockBoundAttachment;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.math.BlockPos;

/**
 * Persists a planted crop's StrainDataComponent (strain ID, inherited traits, generation) across unloads/restarts.
 */
public class WeedCropBlockEntity extends BlockEntity {
    private static final String KEY_STRAIN = "strain_data";

    private StrainDataComponent strainData = StrainDataComponent.DEFAULT;
    private boolean suppressAutoDrop = false;

    public WeedCropBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WEED_CROP, pos, state);
    }

    public StrainDataComponent getStrainData() {
        return strainData;
    }

    public void setStrainData(StrainDataComponent strainData) {
        this.strainData = strainData != null ? strainData : StrainDataComponent.DEFAULT;
        this.markDirty();
        refreshElementHolder();
    }

    public void markSuppressAutoDrop() {
        this.suppressAutoDrop = true;
    }

    public void refreshElementHolder() {
        if (this.world instanceof ServerWorld sw) {
            BlockBoundAttachment attachment = BlockBoundAttachment.get(sw, this.pos);
            if (attachment != null && attachment.holder() instanceof WeedCropElementHolder holder) {
                holder.updateDisplay(this.getCachedState(), this.strainData);
                holder.tick();
            }
        }
    }

    @Override
    protected void writeData(WriteView view) {
        super.writeData(view);
        view.put(KEY_STRAIN, StrainDataComponent.CODEC, this.strainData);
    }

    @Override
    protected void readData(ReadView view) {
        super.readData(view);
        this.strainData = view.read(KEY_STRAIN, StrainDataComponent.CODEC).orElse(StrainDataComponent.DEFAULT);
        refreshElementHolder();
    }

    @Override
    public void onBlockReplaced(BlockPos pos, BlockState oldState) {
        super.onBlockReplaced(pos, oldState);
        if (!this.suppressAutoDrop && this.world instanceof ServerWorld sw) {
            if (!sw.getBlockState(pos).isOf(oldState.getBlock())) {
                WeedCropBlock.dropHarvestOrSeed(sw, pos, oldState, this.strainData, null);
            }
        }
    }
}
