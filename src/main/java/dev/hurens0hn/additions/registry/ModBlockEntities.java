package dev.hurens0hn.additions.registry;

import dev.hurens0hn.additions.block.DryingRackBlockEntity;
import dev.hurens0hn.additions.block.WeedCropBlockEntity;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.core.api.block.PolymerBlockUtils;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/**
 * Registers all hurens0hn-additions server-only block entity types with Polymer.
 */
public final class ModBlockEntities {
    private ModBlockEntities() {
    }

    public static final BlockEntityType<WeedCropBlockEntity> WEED_CROP = register(
            "weed_crop",
            FabricBlockEntityTypeBuilder.create(WeedCropBlockEntity::new, ModBlocks.WEED_CROP).build()
    );

    public static final BlockEntityType<DryingRackBlockEntity> DRYING_RACK = register(
            "drying_rack",
            FabricBlockEntityTypeBuilder.create(DryingRackBlockEntity::new, ModBlocks.DRYING_RACK).build()
    );

    static <T extends BlockEntity> BlockEntityType<T> register(String name, BlockEntityType<T> type) {
        BlockEntityType<T> registered = Registry.register(Registries.BLOCK_ENTITY_TYPE, AssetPathsRegistry.id(name), type);
        PolymerBlockUtils.registerBlockEntity(registered);
        return registered;
    }

    public static void init() {
    }
}
