package dev.hurens0hn.additions.registry;

import dev.hurens0hn.additions.block.BreedingTableBlock;
import dev.hurens0hn.additions.block.DryingRackBlock;
import dev.hurens0hn.additions.block.TelefonanschlussBlock;
import dev.hurens0hn.additions.block.WeedCropBlock;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

import java.util.function.Function;

/**
 * Registers all hurens0hn-additions server-side Polymer blocks.
 */
public final class ModBlocks {
    private ModBlocks() {
    }

    public static final WeedCropBlock WEED_CROP = register(
            "weed_crop",
            WeedCropBlock::new,
            AbstractBlock.Settings.create()
                    .noCollision()
                    .ticksRandomly()
                    .breakInstantly()
                    .sounds(BlockSoundGroup.CROP)
    );

    public static final DryingRackBlock DRYING_RACK = register(
            "drying_rack",
            DryingRackBlock::new,
            AbstractBlock.Settings.create()
                    .nonOpaque()
                    .strength(1.5f, 2.0f)
                    .sounds(BlockSoundGroup.WOOD)
    );

    public static final BreedingTableBlock BREEDING_TABLE = register(
            "breeding_table",
            BreedingTableBlock::new,
            AbstractBlock.Settings.create()
                    .strength(2.0f, 3.0f)
                    .sounds(BlockSoundGroup.WOOD)
    );

    public static final TelefonanschlussBlock TELEFONANSCHLUSS = register(
            "telefonanschluss",
            TelefonanschlussBlock::new,
            AbstractBlock.Settings.create()
                    .noCollision()
                    .strength(1.0f, 1.5f)
                    .sounds(BlockSoundGroup.STONE)
    );

    static <T extends Block> T register(String name, Function<AbstractBlock.Settings, T> factory, AbstractBlock.Settings settings) {
        Identifier id = AssetPathsRegistry.id(name);
        RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, id);
        T block = factory.apply(settings.registryKey(key));
        return Registry.register(Registries.BLOCK, key, block);
    }

    public static void init() {
        WeedCropBlock.initPolymerState();
        BreedingTableBlock.initPolymerState();
    }
}
