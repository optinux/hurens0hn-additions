package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.core.api.item.PolymerItem;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.equipment.EquipmentAssetKeys;
import net.minecraft.sound.SoundEvents;
import net.minecraft.registry.RegistryKey;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

import java.util.List;

/**
 * Wearable cosmetic/configurable clothing items for Atze's Red Shirt and Curly Wig.
 * Uses 1.21.10 EquippableComponent with custom equipment assets when the resource pack is active
 * and falls back cleanly to dyed leather armor for packless vanilla clients.
 */
public class AtzeWearableItem extends Item implements PolymerItem {
    public static final int RED_SHIRT_FALLBACK_RGB = 0xC82020;
    public static final int WIG_FALLBACK_RGB = 0x6B4423;
    public static final int PANTS_FALLBACK_RGB = 0x323A48;
    public static final int SHOES_FALLBACK_RGB = 0x202228;

    private final EquipmentSlot slot;
    private final Identifier itemModelId;
    private final Identifier equipmentAssetId;
    private final Item vanillaFallback;
    private final int fallbackColorRgb;
    private final String loreKey;
    private final String fallbackLore;

    public AtzeWearableItem(
            Settings settings,
            EquipmentSlot slot,
            Identifier itemModelId,
            Identifier equipmentAssetId,
            Item vanillaFallback,
            int fallbackColorRgb,
            String nameKey,
            String fallbackName,
            String loreKey,
            String fallbackLore
    ) {
        super(settings
                .maxCount(1)
                .component(DataComponentTypes.ITEM_NAME, Text.translatableWithFallback(nameKey, fallbackName))
                .component(DataComponentTypes.EQUIPPABLE, buildCustomEquippable(slot, equipmentAssetId))
                .component(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT));
        this.slot = slot;
        this.itemModelId = itemModelId;
        this.equipmentAssetId = equipmentAssetId;
        this.vanillaFallback = vanillaFallback;
        this.fallbackColorRgb = fallbackColorRgb;
        this.loreKey = loreKey;
        this.fallbackLore = fallbackLore;
    }

    private static EquippableComponent buildCustomEquippable(EquipmentSlot slot, Identifier assetId) {
        return EquippableComponent.builder(slot)
                .equipSound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER)
                .model(RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, assetId))
                .swappable(true)
                .damageOnHurt(false)
                .build();
    }

    private static EquippableComponent buildPacklessEquippable(EquipmentSlot slot) {
        return EquippableComponent.builder(slot)
                .equipSound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER)
                .model(EquipmentAssetKeys.LEATHER)
                .swappable(true)
                .damageOnHurt(false)
                .build();
    }

    private static AttributeModifiersComponent buildAttributes(EquipmentSlot slot, double armor, double toughness, String modifierPrefix) {
        if (armor <= 0.0 && toughness <= 0.0) {
            return AttributeModifiersComponent.DEFAULT;
        }
        AttributeModifiersComponent.Builder builder = AttributeModifiersComponent.builder();
        AttributeModifierSlot modSlot = AttributeModifierSlot.forEquipmentSlot(slot);
        if (armor > 0.0) {
            builder.add(
                    EntityAttributes.ARMOR,
                    new EntityAttributeModifier(
                            AssetPathsRegistry.id(modifierPrefix + "_armor"),
                            armor,
                            EntityAttributeModifier.Operation.ADD_VALUE
                    ),
                    modSlot
            );
        }
        if (toughness > 0.0) {
            builder.add(
                    EntityAttributes.ARMOR_TOUGHNESS,
                    new EntityAttributeModifier(
                            AssetPathsRegistry.id(modifierPrefix + "_toughness"),
                            toughness,
                            EntityAttributeModifier.Operation.ADD_VALUE
                    ),
                    modSlot
            );
        }
        return builder.build();
    }

    public static ItemStack createRedShirtStack() {
        ModConfig.ItemsConfig cfg = ConfigManager.get().atze.items;
        ItemStack stack = new ItemStack(ModItems.ATZE_RED_SHIRT, 1);
        stack.set(
                DataComponentTypes.ATTRIBUTE_MODIFIERS,
                buildAttributes(EquipmentSlot.CHEST, cfg.redShirtArmor, cfg.redShirtToughness, "atze_red_shirt")
        );
        return stack;
    }

    public static ItemStack createWigStack() {
        ModConfig.ItemsConfig cfg = ConfigManager.get().atze.items;
        ItemStack stack = new ItemStack(ModItems.ATZE_WIG, 1);
        stack.set(
                DataComponentTypes.ATTRIBUTE_MODIFIERS,
                buildAttributes(EquipmentSlot.HEAD, cfg.wigArmor, cfg.wigToughness, "atze_wig")
        );
        return stack;
    }

    public static ItemStack createPantsStack() {
        ModConfig.ItemsConfig cfg = ConfigManager.get().atze.items;
        ItemStack stack = new ItemStack(ModItems.ATZE_PANTS, 1);
        stack.set(
                DataComponentTypes.ATTRIBUTE_MODIFIERS,
                buildAttributes(EquipmentSlot.LEGS, cfg.pantsArmor, cfg.pantsToughness, "atze_pants")
        );
        return stack;
    }

    public static ItemStack createShoesStack() {
        ModConfig.ItemsConfig cfg = ConfigManager.get().atze.items;
        ItemStack stack = new ItemStack(ModItems.ATZE_SHOES, 1);
        stack.set(
                DataComponentTypes.ATTRIBUTE_MODIFIERS,
                buildAttributes(EquipmentSlot.FEET, cfg.shoesArmor, cfg.shoesToughness, "atze_shoes")
        );
        return stack;
    }

    @Override
    public Item getPolymerItem(ItemStack itemStack, PacketContext context) {
        return vanillaFallback;
    }

    @Override
    public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context) {
        return PolymerResourcePackUtils.hasMainPack(context) ? itemModelId : null;
    }

    @Override
    public void modifyBasePolymerItemStack(ItemStack out, ItemStack stack, PacketContext context) {
        if (!PolymerResourcePackUtils.hasMainPack(context)) {
            out.set(DataComponentTypes.EQUIPPABLE, buildPacklessEquippable(slot));
            out.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(fallbackColorRgb));
        }
    }

    @Override
    public void modifyClientTooltip(List<Text> tooltip, ItemStack stack, PacketContext context) {
        tooltip.add(Text.translatableWithFallback(loreKey, fallbackLore).formatted(Formatting.GRAY, Formatting.ITALIC));
    }
}
