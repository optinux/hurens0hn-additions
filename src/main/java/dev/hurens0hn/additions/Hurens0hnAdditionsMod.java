package dev.hurens0hn.additions;

import dev.hurens0hn.additions.block.WeedCropBlock;
import dev.hurens0hn.additions.breeding.BreedingManager;
import dev.hurens0hn.additions.breeding.CrossPollinationHelper;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.effect.StrainEffectManager;
import dev.hurens0hn.additions.entity.AtzeSpawnerManager;
import dev.hurens0hn.additions.integration.IntegrationManager;
import dev.hurens0hn.additions.marcell.MarcellAudioManifest;
import dev.hurens0hn.additions.marcell.MarcellVisitManager;
import dev.hurens0hn.additions.registry.ModBlockEntities;
import dev.hurens0hn.additions.registry.ModBlocks;
import dev.hurens0hn.additions.registry.ModCommands;
import dev.hurens0hn.additions.registry.ModComponents;
import dev.hurens0hn.additions.registry.ModEntities;
import dev.hurens0hn.additions.registry.ModItemGroups;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.registry.ModLootAndTrades;
import dev.hurens0hn.additions.registry.ModRecipes;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.resourcepack.extras.api.ResourcePackExtras;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entrypoint for hurens0hn-additions. All gameplay, resource packs, virtual entities, and GUIs run server-side via Polymer.
 */
public class Hurens0hnAdditionsMod implements ModInitializer {
    public static final String MOD_ID = "hurens0hn-additions";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ConfigManager.load();

        PolymerResourcePackUtils.addModAssets(MOD_ID);
        ResourcePackExtras.forDefault().addBridgedModelsFolderWithColor(AssetPathsRegistry.BLOCK_MODEL_FOLDER);
        if (ConfigManager.get().requireResourcePack) {
            PolymerResourcePackUtils.markAsRequired();
        }

        ModComponents.init();
        ModBlocks.init();
        ModBlockEntities.init();
        ModEntities.init();
        ModItems.init();
        ModItemGroups.init();
        ModRecipes.init();
        ModCommands.init();
        StrainManager.init();
        BreedingManager.init();
        StrainEffectManager.init();
        AtzeSpawnerManager.init();
        MarcellAudioManifest.load();
        MarcellVisitManager.init();
        IntegrationManager.init();
        ModLootAndTrades.init();
        WeedCropBlock.setHarvestSeedMutator(CrossPollinationHelper::mutateHarvestedSeed);

        LOGGER.info("hurens0hn-additions initialized (server-side Polymer mod)");
    }
}
