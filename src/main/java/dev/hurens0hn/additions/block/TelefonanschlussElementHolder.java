package dev.hurens0hn.additions.block;

import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.BlockBoundAttachment;
import eu.pb4.polymer.virtualentity.api.attachment.HolderAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import net.minecraft.block.BlockState;
import net.minecraft.block.WallMountedBlock;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Direction;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Renders the 3D 1&1 Telefonanschluss faceplate anchored cleanly to the placed floor or wall face.
 */
public class TelefonanschlussElementHolder extends ElementHolder {
    private final ItemDisplayElement socketElement;

    public TelefonanschlussElementHolder(BlockState initialState) {
        this.socketElement = new ItemDisplayElement();
        this.socketElement.setItemDisplayContext(ItemDisplayContext.FIXED);
        this.socketElement.setScale(new Vector3f(1.0f, 1.0f, 1.0f));
        this.socketElement.setTranslation(new Vector3f(0.0f, 0.0f, 0.0f));
        this.socketElement.setViewRange(1.0f);

        ItemStack stack = new ItemStack(ModItems.CROP_DISPLAY);
        stack.set(DataComponentTypes.ITEM_MODEL, AssetPathsRegistry.DISPLAY_TELEFONANSCHLUSS);
        this.socketElement.setItem(stack);
        this.addElement(this.socketElement);

        applyOrientation(initialState);
    }

    public void applyOrientation(BlockState state) {
        BlockFace face = state.contains(WallMountedBlock.FACE) ? state.get(WallMountedBlock.FACE) : BlockFace.FLOOR;
        Direction facing = state.contains(WallMountedBlock.FACING) ? state.get(WallMountedBlock.FACING) : Direction.NORTH;

        float yawRad = switch (facing) {
            case SOUTH -> (float) Math.PI;
            case EAST -> (float) (-Math.PI / 2.0);
            case WEST -> (float) (Math.PI / 2.0);
            default -> 0.0f;
        };

        Quaternionf rot = new Quaternionf().rotateY(yawRad);
        if (face == BlockFace.WALL) {
            // Model base rests at y=0 (floor). Tilting +90deg around local X places the base flush
            // against the supporting wall (-facing) with the faceplate pointing outward (+facing).
            rot.rotateX((float) (Math.PI / 2.0));
        }
        this.socketElement.setLeftRotation(rot);
    }

    @Override
    public void notifyUpdate(HolderAttachment.UpdateType updateType) {
        if (updateType == BlockBoundAttachment.BLOCK_STATE_UPDATE && this.getAttachment() instanceof BlockBoundAttachment att) {
            applyOrientation(att.getBlockState());
            this.tick();
        }
        super.notifyUpdate(updateType);
    }
}
