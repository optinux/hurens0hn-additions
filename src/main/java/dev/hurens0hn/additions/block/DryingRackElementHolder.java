package dev.hurens0hn.additions.block;

import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.BlockBoundAttachment;
import eu.pb4.polymer.virtualentity.api.attachment.HolderAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.util.math.Direction;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Renders the 3D drying rack frame plus up to 4 hanging bud ItemDisplayElements.
 */
public class DryingRackElementHolder extends ElementHolder {
    private static final float[] SLOT_OFFSETS = {-0.225f, -0.075f, 0.075f, 0.225f};

    private final ItemDisplayElement rackElement;
    private final ItemDisplayElement[] budElements = new ItemDisplayElement[DryingRackBlockEntity.SLOTS];
    private boolean syncedFromBe = false;

    public DryingRackElementHolder(BlockState initialState) {
        this.rackElement = new ItemDisplayElement();
        // Use NONE instead of FIXED because drying_rack inherits minecraft:block/block,
        // whose "fixed" display transform scales the model down to 0.5x.
        this.rackElement.setItemDisplayContext(ItemDisplayContext.NONE);
        this.rackElement.setScale(new Vector3f(1.0f, 1.0f, 1.0f));
        this.rackElement.setTranslation(new Vector3f(0.0f, 0.0f, 0.0f));
        this.rackElement.setViewRange(1.0f);
        ItemStack rackStack = new ItemStack(ModItems.CROP_DISPLAY);
        rackStack.set(DataComponentTypes.ITEM_MODEL, AssetPathsRegistry.DISPLAY_DRYING_RACK);
        this.rackElement.setItem(rackStack);
        this.addElement(this.rackElement);

        for (int i = 0; i < DryingRackBlockEntity.SLOTS; i++) {
            ItemDisplayElement bud = new ItemDisplayElement();
            bud.setItemDisplayContext(ItemDisplayContext.FIXED);
            bud.setScale(new Vector3f(0.28f, 0.28f, 0.28f));
            bud.setViewRange(0.9f);
            bud.setItem(ItemStack.EMPTY);
            this.budElements[i] = bud;
            this.addElement(bud);
        }

        applyFacing(initialState);
    }

    public void applyFacing(BlockState state) {
        Direction facing = state.contains(DryingRackBlock.FACING) ? state.get(DryingRackBlock.FACING) : Direction.NORTH;
        float yawRad = switch (facing) {
            case SOUTH -> (float) Math.PI;
            case EAST -> (float) (-Math.PI / 2.0);
            case WEST -> (float) (Math.PI / 2.0);
            default -> 0.0f;
        };

        this.rackElement.setLeftRotation(new Quaternionf().rotateY(yawRad));

        for (int i = 0; i < DryingRackBlockEntity.SLOTS; i++) {
            float localX = SLOT_OFFSETS[i];
            Vector3f pos = new Vector3f(localX, 0.16f, 0.0f).rotateY(yawRad);
            this.budElements[i].setTranslation(pos);
            // Rotate upside down so the stem hangs from the crossbar
            this.budElements[i].setLeftRotation(new Quaternionf().rotateY(yawRad).rotateZ((float) Math.PI));
        }
    }

    public void updateSlots(BlockState state, DryingRackBlockEntity be) {
        applyFacing(state);
        for (int i = 0; i < DryingRackBlockEntity.SLOTS; i++) {
            ItemStack stack = be.getSlotStack(i);
            this.budElements[i].setItem(stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        }
        this.syncedFromBe = true;
    }

    public void syncFromWorld() {
        if (this.getAttachment() instanceof BlockBoundAttachment attachment) {
            BlockState state = attachment.getBlockState();
            if (attachment.getWorld().getBlockEntity(attachment.getBlockPos()) instanceof DryingRackBlockEntity be) {
                updateSlots(state, be);
            } else {
                applyFacing(state);
            }
        }
    }

    @Override
    public boolean startWatching(ServerPlayNetworkHandler player) {
        if (!this.syncedFromBe) {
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
