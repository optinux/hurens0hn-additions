package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.effect.StrainEffectManager;
import dev.hurens0hn.additions.effect.ToleranceManager;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.core.api.item.PolymerItem;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ConsumableComponent;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.ApplyEffectsConsumeEffect;
import net.minecraft.item.consume.UseAction;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

import java.util.List;
import java.util.Optional;

/**
 * Atze's signature grilled sausage ("Bruzzler"): honest food item configured via Atze items config.
 */
public class BruzzlerItem extends Item implements PolymerItem {
    public BruzzlerItem(Settings settings) {
        super(settings
                .component(DataComponentTypes.ITEM_NAME, Text.translatableWithFallback(
                        "item.hurens0hn-additions.bruzzler",
                        "Bruzzler"
                ))
                .component(DataComponentTypes.FOOD, buildFoodComponent())
                .component(DataComponentTypes.CONSUMABLE, buildConsumableComponent()));
    }

    public static FoodComponent buildFoodComponent() {
        ModConfig.ItemsConfig cfg = ConfigManager.get().atze.items;
        FoodComponent.Builder builder = new FoodComponent.Builder()
                .nutrition(cfg.bruzzlerNutrition)
                .saturationModifier(cfg.bruzzlerSaturationModifier);
        if (cfg.bruzzlerAlwaysEdible) {
            builder.alwaysEdible();
        }
        return builder.build();
    }

    public static ConsumableComponent buildConsumableComponent() {
        ModConfig.ItemsConfig cfg = ConfigManager.get().atze.items;
        ConsumableComponent.Builder builder = ConsumableComponent.builder()
                .consumeSeconds(1.6f)
                .useAction(UseAction.EAT)
                .sound(SoundEvents.ENTITY_GENERIC_EAT)
                .consumeParticles(true);

        if (cfg.bruzzlerEffectId != null && !cfg.bruzzlerEffectId.isBlank()) {
            Identifier effectId = Identifier.tryParse(cfg.bruzzlerEffectId.trim());
            if (effectId != null) {
                Optional<RegistryEntry.Reference<StatusEffect>> effect = Registries.STATUS_EFFECT.getEntry(effectId);
                effect.ifPresent(entry -> builder.consumeEffect(new ApplyEffectsConsumeEffect(
                        new StatusEffectInstance(entry, cfg.bruzzlerEffectDurationTicks, cfg.bruzzlerEffectAmplifier)
                )));
            }
        }
        return builder.build();
    }

    public static ItemStack createStack(int count) {
        ItemStack stack = new ItemStack(ModItems.BRUZZLER, Math.max(1, count));
        stack.set(DataComponentTypes.FOOD, buildFoodComponent());
        stack.set(DataComponentTypes.CONSUMABLE, buildConsumableComponent());
        return stack;
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        ItemStack result = super.finishUsing(stack, world, user);
        if (!world.isClient() && user instanceof ServerPlayerEntity player) {
            ModConfig cfg = ConfigManager.get();
            if (cfg.integration.enabled && cfg.integration.bruzzlerMunchiesEnabled) {
                boolean anyHigh = StrainEffectManager.hasActiveEffect(player.getUuid());
                boolean munchies = StrainEffectManager.hasActiveStrain(player.getUuid(), "munchie_mints");
                boolean grillmeister = StrainEffectManager.hasActiveStrain(player.getUuid(), "grillmeister_og");
                MinecraftServer server = player.getEntityWorld().getServer();
                long nowTick = server != null ? server.getTicks() : 0L;

                if (anyHigh) {
                    int cleared = ToleranceManager.reduceTolerance(player.getUuid(), munchies ? 2 : 1, nowTick);
                    ServerWorld sw = player.getEntityWorld();
                    sw.spawnParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 1.1, player.getZ(), 8, 0.25, 0.2, 0.25, 0.02);
                    sw.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, player.getX(), player.getY() + 1.2, player.getZ(), 5, 0.2, 0.2, 0.2, 0.015);
                    sw.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_CAMPFIRE_CRACKLE, SoundCategory.PLAYERS, 0.9f, 1.1f);

                    if (munchies) {
                        player.getHungerManager().add(4, 0.8f);
                        player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 200, 0, false, true, true));
                        player.sendMessage(Text.translatableWithFallback(
                                "message.hurens0hn-additions.integration.bruzzler_munchies",
                                "Munchies cured! Sizzling Bruzzler + Absorption + cleared %s tolerance!",
                                cleared
                        ).formatted(Formatting.GOLD), true);
                    } else if (cleared > 0) {
                        player.sendMessage(Text.translatableWithFallback(
                                "message.hurens0hn-additions.integration.bruzzler_reset",
                                "Fresh Bruzzler cleared %s smoking tolerance!",
                                cleared
                        ).formatted(Formatting.YELLOW), true);
                    }
                }
                if (grillmeister) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 160, 1, false, true, true));
                }
            }
        }
        return result;
    }

    @Override
    public Item getPolymerItem(ItemStack itemStack, PacketContext context) {
        return Items.COOKED_BEEF;
    }

    @Override
    public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context) {
        return PolymerResourcePackUtils.hasMainPack(context) ? AssetPathsRegistry.ITEM_BRUZZLER : null;
    }

    @Override
    public void modifyClientTooltip(List<Text> tooltip, ItemStack stack, PacketContext context) {
        tooltip.add(Text.translatableWithFallback(
                "item.hurens0hn-additions.bruzzler.lore",
                "Sizzling barbecue sausage straight from Atze's grill."
        ).formatted(Formatting.GOLD, Formatting.ITALIC));
    }
}
