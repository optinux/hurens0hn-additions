package dev.hurens0hn.additions.util;

import dev.hurens0hn.additions.Hurens0hnAdditionsMod;
import eu.pb4.polymer.resourcepack.extras.api.ResourcePackExtras;
import net.minecraft.util.Identifier;

import java.util.List;

/**
 * Central registry of all resource pack asset, texture, and model identifiers for hurens0hn-additions.
 * Keeping all asset paths here makes replacing placeholder art straightforward.
 */
public final class AssetPathsRegistry {
    private AssetPathsRegistry() {
    }

    public static final Identifier ITEM_WEED_SEED = id("weed_seed");
    public static final Identifier ITEM_FRESH_BUD = id("fresh_bud");
    public static final Identifier ITEM_DRIED_BUD = id("dried_bud");
    public static final Identifier ITEM_GROUND_WEED = id("ground_weed");
    public static final Identifier ITEM_ROLLING_PAPER = id("rolling_paper");
    public static final Identifier ITEM_JOINT = id("joint");
    public static final Identifier ITEM_GRINDER = id("grinder");
    public static final Identifier ITEM_PIPE = id("pipe");
    public static final Identifier ITEM_PIPE_PACKED = id("pipe_packed");
    public static final Identifier ITEM_BONG = id("bong");
    public static final Identifier ITEM_BONG_PACKED = id("bong_packed");
    public static final Identifier ITEM_STRAIN_JOURNAL = id("strain_journal");
    public static final Identifier ITEM_DRYING_RACK = id("drying_rack");
    public static final Identifier ITEM_BREEDING_TABLE = id("breeding_table");

    // Atze Schröder wandering trader assets (easy to swap for custom art/audio)
    public static final Identifier ENTITY_SKIN_ATZE = id("entity/atze_schroeder");
    public static final Identifier ITEM_BRUZZLER = id("bruzzler");
    public static final Identifier ITEM_ATZE_RED_SHIRT = id("atze_red_shirt");
    public static final Identifier ITEM_ATZE_WIG = id("atze_wig");
    public static final Identifier ITEM_ATZE_PANTS = id("atze_pants");
    public static final Identifier ITEM_ATZE_SHOES = id("atze_shoes");
    public static final Identifier EQUIPMENT_ATZE_RED_SHIRT = id("atze_red_shirt");
    public static final Identifier EQUIPMENT_ATZE_WIG = id("atze_wig");
    public static final Identifier EQUIPMENT_ATZE_PANTS = id("atze_pants");
    public static final Identifier EQUIPMENT_ATZE_SHOES = id("atze_shoes");
    public static final Identifier SOUND_ATZE_VOICE_1 = id("entity.atze.voice_1");
    public static final Identifier SOUND_ATZE_VOICE_2 = id("entity.atze.voice_2");
    public static final Identifier SOUND_ATZE_VOICE_3 = id("entity.atze.voice_3");

    // Marcell D'Avis feature assets
    public static final Identifier ENTITY_SKIN_MARCELL = id("entity/marcell_davis");
    public static final Identifier ITEM_TELEFONANSCHLUSS = id("telefonanschluss");
    public static final Identifier ITEM_KUNDENAKQUISE = id("kundenakquise");
    public static final Identifier ITEM_KUNDENAKQUISE_DELUXE = id("kundenakquise_deluxe");
    public static final Identifier MODEL_TELEFONANSCHLUSS = id("block/telefonanschluss");
    public static final Identifier DISPLAY_TELEFONANSCHLUSS = ResourcePackExtras.bridgeModel(id("block/telefonanschluss"));
    public static final Identifier SOUND_MARCELL_DIAL = id("marcell.dial");
    public static final Identifier SOUND_MARCELL_KNOCK = id("marcell.knock");
    public static final Identifier SOUND_MARCELL_HELLO = id("marcell.hello");
    public static final Identifier SOUND_MARCELL_ANRUF = id("marcell.anruf");
    public static final Identifier SOUND_MARCELL_KUNDEN = id("marcell.kunden");

    public static final Identifier BLOCK_MODEL_FOLDER = id("block");
    public static final Identifier MODEL_BREEDING_TABLE = id("block/breeding_table");
    public static final Identifier MODEL_DRYING_RACK = id("block/drying_rack");

    public static final Identifier DISPLAY_DRYING_RACK = ResourcePackExtras.bridgeModel(id("block/drying_rack"));
    public static final List<Identifier> DISPLAY_CROP_STAGES = List.of(
            ResourcePackExtras.bridgeModel(id("block/weed_crop_stage_0")),
            ResourcePackExtras.bridgeModel(id("block/weed_crop_stage_1")),
            ResourcePackExtras.bridgeModel(id("block/weed_crop_stage_2")),
            ResourcePackExtras.bridgeModel(id("block/weed_crop_stage_3")),
            ResourcePackExtras.bridgeModel(id("block/weed_crop_stage_4"))
    );

    public static Identifier cropStageModel(int age) {
        int clamped = Math.max(0, Math.min(DISPLAY_CROP_STAGES.size() - 1, age));
        return DISPLAY_CROP_STAGES.get(clamped);
    }

    public static Identifier id(String path) {
        return Identifier.of(Hurens0hnAdditionsMod.MOD_ID, path);
    }
}
