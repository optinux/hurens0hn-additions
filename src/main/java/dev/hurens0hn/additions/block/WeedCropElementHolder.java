package dev.hurens0hn.additions.block;

import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.BlockBoundAttachment;
import eu.pb4.polymer.virtualentity.api.attachment.HolderAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.joml.Vector3f;

import java.util.List;

/**
 * Virtual entity display for WeedCropBlock: 1 ItemDisplayElement showing the bridged stage model
 * tinted to the crop's strain color. Uses zero per-tick updates.
 */
public class WeedCropElementHolder extends ElementHolder {
    private final ItemDisplayElement plantElement;
    private boolean syncedFromBlockEntity = false;

    public WeedCropElementHolder(BlockState initialState) {
        this.plantElement = new ItemDisplayElement();
        this.plantElement.setItemDisplayContext(ItemDisplayContext.FIXED);
        this.plantElement.setScale(new Vector3f(1.0f, 1.0f, 1.0f));
        this.plantElement.setTranslation(new Vector3f(0.0f, 0.0f, 0.0f));
        this.plantElement.setViewRange(0.85f);
        updateDisplay(initialState, StrainDataComponent.DEFAULT);
        this.addElement(this.plantElement);
    }

    public void updateDisplay(BlockState state, StrainDataComponent strainData) {
        int age = state.contains(WeedCropBlock.AGE) ? state.get(WeedCropBlock.AGE) : 0;
        StrainDefinition strain = StrainManager.get(strainData != null ? strainData.strainId() : null);

        ItemStack stack = new ItemStack(ModItems.CROP_DISPLAY);
        stack.set(DataComponentTypes.ITEM_MODEL, AssetPathsRegistry.cropStageModel(age));
        stack.set(
                DataComponentTypes.CUSTOM_MODEL_DATA,
                new CustomModelDataComponent(List.of(), List.of(), List.of(), List.of(strain.rgbColor()))
        );
        this.plantElement.setItem(stack);
        if (strainData != null) {
            this.syncedFromBlockEntity = true;
        }
    }

    public void syncFromWorld() {
        if (this.getAttachment() instanceof BlockBoundAttachment attachment) {
            if (attachment.getWorld().getBlockEntity(attachment.getBlockPos()) instanceof WeedCropBlockEntity be) {
                updateDisplay(attachment.getBlockState(), be.getStrainData());
            } else {
                updateDisplay(attachment.getBlockState(), StrainDataComponent.DEFAULT);
            }
        }
    }

    @Override
    public boolean startWatching(ServerPlayNetworkHandler player) {
        if (!this.syncedFromBlockEntity) {
            syncFromWorld();
        }
        return super.startWatching(player);
    }

    @Override
    public void notifyUpdate(HolderAttachment.UpdateType updateType) {
        if (updateType == BlockBoundAttachment.BLOCK_STATE_UPDATE) {
            syncFromWorld();
            this.tick();
        }
        super.notifyUpdate(updateType);
    }
}
