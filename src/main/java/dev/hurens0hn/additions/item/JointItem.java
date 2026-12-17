package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.data.PlayerJournalState;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.effect.StrainEffectManager;
import dev.hurens0hn.additions.effect.ToleranceManager;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import dev.hurens0hn.additions.util.ItemStackUtil;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ConsumableComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

import java.util.List;
import java.util.Locale;

/**
 * Single-use smokeable joint using vanilla ConsumableComponent for zero-client-mod animations.
 */
public class JointItem extends AbstractStrainItem {
    public static ConsumableComponent createConsumable() {
        return ConsumableComponent.builder()
                .consumeSeconds(1.8f)
                .useAction(UseAction.TOOT_HORN)
                .sound(Registries.SOUND_EVENT.getEntry(SoundEvents.ENTITY_BREEZE_INHALE))
                .consumeParticles(false)
                .build();
    }

    public JointItem(Settings settings) {
        super(
                settings.component(DataComponentTypes.CONSUMABLE, createConsumable()),
                AssetPathsRegistry.ITEM_JOINT,
                Items.BAMBOO,
                "Joint"
        );
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (!world.isClient() && user instanceof ServerPlayerEntity player) {
            MinecraftServer server = player.getEntityWorld().getServer();
            long now = server != null ? server.getTicks() : 0L;
            long remaining = ToleranceManager.getRemainingCooldownTicks(player.getUuid(), now);
            if (remaining > 0) {
                player.sendMessage(
                        Text.literal("Wait " + String.format(Locale.ROOT, "%.1fs", remaining / 20.0) + " before smoking again.")
                                .formatted(Formatting.GRAY),
                        true
                );
                return ActionResult.FAIL;
            }
        }
        return super.use(world, user, hand);
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (!world.isClient() && user instanceof ServerPlayerEntity player) {
            StrainDataComponent data = ItemStackUtil.getStrainData(stack);
            StrainDefinition strain = StrainManager.get(data.strainId());
            if (!StrainEffectManager.tryApplySmoke(player, strain, data.potencyTrait(), 1.0f, false)) {
                return stack;
            }
            PlayerJournalState.discover(player, strain.id);
        }
        // ConsumableComponent.finishConsumption decrements the stack by 1
        return super.finishUsing(stack, world, user);
    }

    @Override
    protected void appendExtraTooltip(List<Text> tooltip, ItemStack stack, StrainDefinition strain, StrainDataComponent data) {
        tooltip.add(Text.literal("Hold Right-Click to smoke (1 puff).").formatted(Formatting.YELLOW));
    }
}
