package dev.hurens0hn.additions.registry;

import dev.hurens0hn.additions.item.*;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.function.Function;

/**
 * Registers all hurens0hn-additions server-side Polymer items.
 */
public final class ModItems {
    private ModItems() {
    }

    public static final WeedSeedItem WEED_SEED = register(
            "weed_seed",
            WeedSeedItem::new,
            new Item.Settings().maxCount(64)
    );

    public static final WeedBudItem FRESH_BUD = register(
            "fresh_bud",
            settings -> new WeedBudItem(settings, false),
            new Item.Settings().maxCount(64)
    );

    public static final WeedBudItem DRIED_BUD = register(
            "dried_bud",
            settings -> new WeedBudItem(settings, true),
            new Item.Settings().maxCount(64)
    );

    public static final GroundWeedItem GROUND_WEED = register(
            "ground_weed",
            GroundWeedItem::new,
            new Item.Settings().maxCount(64)
    );

    public static final RollingPaperItem ROLLING_PAPER = register(
            "rolling_paper",
            RollingPaperItem::new,
            new Item.Settings().maxCount(64)
    );

    public static final JointItem JOINT = register(
            "joint",
            JointItem::new,
            new Item.Settings().maxCount(16)
    );

    public static final PipeItem PIPE = register(
            "pipe",
            PipeItem::new,
            new Item.Settings().maxCount(1)
    );

    public static final BongItem BONG = register(
            "bong",
            BongItem::new,
            new Item.Settings().maxCount(1)
    );

    public static final GrinderItem GRINDER = register(
            "grinder",
            GrinderItem::new,
            new Item.Settings().maxCount(1)
    );

    public static final CropDisplayItem CROP_DISPLAY = register(
            "crop_display",
            CropDisplayItem::new,
            new Item.Settings().maxCount(1)
    );

    public static final PackFallbackBlockItem DRYING_RACK = register(
            "drying_rack",
            settings -> new PackFallbackBlockItem(ModBlocks.DRYING_RACK, settings, Items.SCAFFOLDING),
            new Item.Settings().maxCount(64)
    );

    public static final PackFallbackBlockItem BREEDING_TABLE = register(
            "breeding_table",
            settings -> new PackFallbackBlockItem(ModBlocks.BREEDING_TABLE, settings, Items.FLETCHING_TABLE),
            new Item.Settings().maxCount(64)
    );

    public static final StrainJournalItem STRAIN_JOURNAL = register(
            "strain_journal",
            StrainJournalItem::new,
            new Item.Settings().maxCount(1)
    );

    public static final BruzzlerItem BRUZZLER = register(
            "bruzzler",
            BruzzlerItem::new,
            new Item.Settings().maxCount(64)
    );

    public static final AtzeWearableItem ATZE_RED_SHIRT = register(
            "atze_red_shirt",
            settings -> new AtzeWearableItem(
                    settings,
                    EquipmentSlot.CHEST,
                    AssetPathsRegistry.ITEM_ATZE_RED_SHIRT,
                    AssetPathsRegistry.EQUIPMENT_ATZE_RED_SHIRT,
                    Items.LEATHER_CHESTPLATE,
                    AtzeWearableItem.RED_SHIRT_FALLBACK_RGB,
                    "item.hurens0hn-additions.atze_red_shirt",
                    "Atze's Red Shirt",
                    "item.hurens0hn-additions.atze_red_shirt.lore",
                    "Iconic crimson polo shirt. Strictly for style."
            ),
            new Item.Settings().maxCount(1)
    );

    public static final AtzeWearableItem ATZE_WIG = register(
            "atze_wig",
            settings -> new AtzeWearableItem(
                    settings,
                    EquipmentSlot.HEAD,
                    AssetPathsRegistry.ITEM_ATZE_WIG,
                    AssetPathsRegistry.EQUIPMENT_ATZE_WIG,
                    Items.LEATHER_HELMET,
                    AtzeWearableItem.WIG_FALLBACK_RGB,
                    "item.hurens0hn-additions.atze_wig",
                    "Atze's Wig",
                    "item.hurens0hn-additions.atze_wig.lore",
                    "Luxurious curly brown hairpiece of questionable volume."
            ),
            new Item.Settings().maxCount(1)
    );

    public static final AtzeWearableItem ATZE_PANTS = register(
            "atze_pants",
            settings -> new AtzeWearableItem(
                    settings,
                    EquipmentSlot.LEGS,
                    AssetPathsRegistry.ITEM_ATZE_PANTS,
                    AssetPathsRegistry.EQUIPMENT_ATZE_PANTS,
                    Items.LEATHER_LEGGINGS,
                    AtzeWearableItem.PANTS_FALLBACK_RGB,
                    "item.hurens0hn-additions.atze_pants",
                    "Atze's Jeans",
                    "item.hurens0hn-additions.atze_pants.lore",
                    "Classic dark denim with a polished belt buckle."
            ),
            new Item.Settings().maxCount(1)
    );

    public static final AtzeWearableItem ATZE_SHOES = register(
            "atze_shoes",
            settings -> new AtzeWearableItem(
                    settings,
                    EquipmentSlot.FEET,
                    AssetPathsRegistry.ITEM_ATZE_SHOES,
                    AssetPathsRegistry.EQUIPMENT_ATZE_SHOES,
                    Items.LEATHER_BOOTS,
                    AtzeWearableItem.SHOES_FALLBACK_RGB,
                    "item.hurens0hn-additions.atze_shoes",
                    "Atze's Sneakers",
                    "item.hurens0hn-additions.atze_shoes.lore",
                    "Crisp soles for strolling around the neighborhood."
            ),
            new Item.Settings().maxCount(1)
    );

    public static final PackFallbackBlockItem TELEFONANSCHLUSS = register(
            "telefonanschluss",
            settings -> new PackFallbackBlockItem(ModBlocks.TELEFONANSCHLUSS, settings, Items.STONE_BUTTON),
            new Item.Settings()
                    .maxCount(64)
                    .component(DataComponentTypes.ITEM_NAME, Text.translatableWithFallback(
                            "item.hurens0hn-additions.telefonanschluss",
                            "1&1 Telefonanschluss"
                    ))
    );

    public static final KundenakquiseItem KUNDENAKQUISE = register(
            "kundenakquise",
            KundenakquiseItem::new,
            new Item.Settings().maxCount(1)
    );

    public static final KundenakquiseDeluxeItem KUNDENAKQUISE_DELUXE = register(
            "kundenakquise_deluxe",
            KundenakquiseDeluxeItem::new,
            new Item.Settings().maxCount(1)
    );

    private static <T extends Item> T register(String name, Function<Item.Settings, T> factory, Item.Settings settings) {
        Identifier id = AssetPathsRegistry.id(name);
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id);
        T item = factory.apply(settings.registryKey(key));
        return Registry.register(Registries.ITEM, key, item);
    }

    public static void init() {
    }
}
