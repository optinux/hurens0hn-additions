package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.gui.KundenakquiseGui;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import dev.hurens0hn.additions.util.PermissionHelper;
import eu.pb4.polymer.core.api.item.PolymerItem;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

import java.util.List;

/**
 * Red "1&1 Kundenakquise Deluxe" wired phone unlocked by sharing Grillmeister OG with Marcell.
 * Sends an aggressive balloon-borne Marcell D'Avis armed with flying Bruzzlers.
 */
public class KundenakquiseDeluxeItem extends Item implements PolymerItem {
    public KundenakquiseDeluxeItem(Settings settings) {
        super(settings
                .maxCount(1)
                .component(DataComponentTypes.ITEM_NAME, Text.translatableWithFallback(
                        "item.hurens0hn-additions.kundenakquise_deluxe",
                        "1&1 Kundenakquise Deluxe"
                ))
                .component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true)
                .component(DataComponentTypes.USE_COOLDOWN, KundenakquiseItem.buildCooldown()));
    }

    public static ItemStack createStack() {
        ItemStack stack = new ItemStack(ModItems.KUNDENAKQUISE_DELUXE, 1);
        ModConfig.MarcellPhoneConfig cfg = ConfigManager.get().marcell.phone;
        stack.set(DataComponentTypes.USE_COOLDOWN, KundenakquiseItem.buildCooldown());
        stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        if (cfg.uses > 1) {
            stack.set(DataComponentTypes.MAX_DAMAGE, cfg.uses);
            stack.set(DataComponentTypes.DAMAGE, 0);
        }
        return stack;
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient() || !(user instanceof ServerPlayerEntity player)) {
            return ActionResult.SUCCESS;
        }
        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;
        if (!cfg.enabled) {
            player.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.marcell.disabled",
                    "The 1&1 service line is currently unavailable."
            ).formatted(Formatting.GRAY), true);
            return ActionResult.FAIL;
        }
        if (!PermissionHelper.check(player, PermissionHelper.MARCELL_USE, cfg.safeguards.useMinOpLevel)) {
            player.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.marcell.no_permission",
                    "You don't have permission to use the 1&1 line."
            ).formatted(Formatting.RED), true);
            return ActionResult.FAIL;
        }
        ItemStack stack = player.getStackInHand(hand);
        if (player.getItemCooldownManager().isCoolingDown(stack)) {
            return ActionResult.FAIL;
        }
        new KundenakquiseGui(player, hand, true).open();
        return ActionResult.SUCCESS_SERVER;
    }

    @Override
    public Item getPolymerItem(ItemStack itemStack, PacketContext context) {
        return Items.COMPASS;
    }

    @Override
    public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context) {
        return PolymerResourcePackUtils.hasMainPack(context) ? AssetPathsRegistry.ITEM_KUNDENAKQUISE_DELUXE : null;
    }

    @Override
    public void modifyClientTooltip(List<Text> tooltip, ItemStack stack, PacketContext context) {
        tooltip.add(Text.translatableWithFallback(
                "item.hurens0hn-additions.kundenakquise_deluxe.lore",
                "DELUXE DISPATCH: Sends 5-balloon Marcell into a Bruzzler-throwing rampage!"
        ).formatted(Formatting.RED, Formatting.ITALIC));
        tooltip.add(Text.translatableWithFallback(
                "item.hurens0hn-additions.kundenakquise_deluxe.lore_warning",
                "Turns hostile whether the customer trades or ignores the door."
        ).formatted(Formatting.GOLD));
        KundenakquiseItem.appendInfusionTooltip(tooltip, stack);
    }
}
