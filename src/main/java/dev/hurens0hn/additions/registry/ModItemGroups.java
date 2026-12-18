package dev.hurens0hn.additions.registry;

import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.item.AtzeWearableItem;
import dev.hurens0hn.additions.item.BruzzlerItem;
import dev.hurens0hn.additions.item.KundenakquiseDeluxeItem;
import dev.hurens0hn.additions.item.KundenakquiseItem;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import dev.hurens0hn.additions.util.ItemStackUtil;
import eu.pb4.polymer.core.api.item.PolymerItemGroupUtils;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

/**
 * Registers the server-side Polymer Creative Tab showcasing all tools, stations, and strains.
 */
public final class ModItemGroups {
    private ModItemGroups() {
    }

    public static void init() {
        ItemGroup group = PolymerItemGroupUtils.builder()
                .displayName(Text.translatable("itemGroup.hurens0hn-additions.main"))
                .icon(() -> ItemStackUtil.createStrainStack(ModItems.JOINT, "moon_kush", 1))
                .entries((context, entries) -> {
                    entries.add(new ItemStack(ModItems.STRAIN_JOURNAL));
                    entries.add(new ItemStack(ModItems.DRYING_RACK));
                    entries.add(new ItemStack(ModItems.BREEDING_TABLE));
                    entries.add(new ItemStack(ModItems.GRINDER));
                    entries.add(new ItemStack(ModItems.ROLLING_PAPER));
                    entries.add(new ItemStack(ModItems.PIPE));
                    entries.add(new ItemStack(ModItems.BONG));
                    entries.add(BruzzlerItem.createStack(1));
                    entries.add(AtzeWearableItem.createRedShirtStack());
                    entries.add(AtzeWearableItem.createWigStack());
                    entries.add(AtzeWearableItem.createPantsStack());
                    entries.add(AtzeWearableItem.createShoesStack());
                    entries.add(new ItemStack(ModItems.TELEFONANSCHLUSS));
                    entries.add(KundenakquiseItem.createStack());
                    entries.add(KundenakquiseDeluxeItem.createStack());

                    for (StrainDefinition strain : StrainManager.all()) {
                        entries.add(ItemStackUtil.createStrainStack(ModItems.WEED_SEED, strain.id, 1));
                        entries.add(ItemStackUtil.createStrainStack(ModItems.FRESH_BUD, strain.id, 1));
                        entries.add(ItemStackUtil.createStrainStack(ModItems.DRIED_BUD, strain.id, 1));
                        entries.add(ItemStackUtil.createStrainStack(ModItems.GROUND_WEED, strain.id, 1));
                        entries.add(ItemStackUtil.createStrainStack(ModItems.JOINT, strain.id, 1));
                    }
                })
                .build();

        PolymerItemGroupUtils.registerPolymerItemGroup(AssetPathsRegistry.id("main"), group);
    }
}
