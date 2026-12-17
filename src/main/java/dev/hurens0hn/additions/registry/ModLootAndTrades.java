package dev.hurens0hn.additions.registry;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import dev.hurens0hn.additions.util.ItemStackUtil;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradedItem;

import java.util.Optional;
import java.util.Set;

/**
 * Injects wild seed drops into grass/fern loot tables and adds Wandering Trader seed offers.
 */
public final class ModLootAndTrades {
    private static final Set<Optional<RegistryKey<LootTable>>> GRASS_TABLES = Set.of(
            Blocks.SHORT_GRASS.getLootTableKey(),
            Blocks.TALL_GRASS.getLootTableKey(),
            Blocks.FERN.getLootTableKey(),
            Blocks.LARGE_FERN.getLootTableKey()
    );

    private ModLootAndTrades() {
    }

    public static void init() {
        LootTableEvents.MODIFY_DROPS.register((entry, context, drops) -> {
            Optional<RegistryKey<LootTable>> key = entry.getKey();
            if (key.isEmpty() || !GRASS_TABLES.contains(key)) {
                return;
            }
            if (context.hasParameter(LootContextParameters.TOOL)) {
                ItemStack tool = context.get(LootContextParameters.TOOL);
                if (tool != null && tool.isOf(Items.SHEARS)) {
                    return;
                }
            }
            double chance = ConfigManager.get().grassSeedDropChance;
            if (context.getRandom().nextDouble() < chance) {
                StrainDefinition wild = StrainManager.pickRandomWildStrain(context.getRandom());
                drops.add(ItemStackUtil.createStrainStack(ModItems.WEED_SEED, wild.id, 1));
            }
        });

        TradeOfferHelper.registerWanderingTraderOffers(builder -> builder.pool(
                AssetPathsRegistry.id("wandering_seeds"),
                1,
                (entity, random) -> {
                    StrainDefinition strain = StrainManager.pickRandomWildStrain(random);
                    ItemStack sell = ItemStackUtil.createStrainStack(ModItems.WEED_SEED, strain.id, 2);
                    int emeraldCost = switch (strain.tierEnum()) {
                        case COMMON -> 3;
                        case UNCOMMON -> 6;
                        case RARE -> 12;
                        case LEGENDARY -> 20;
                    };
                    return new TradeOffer(new TradedItem(Items.EMERALD, emeraldCost), sell, 3, 2, 0.05f);
                }
        ));
    }
}
