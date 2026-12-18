package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.gui.KundenakquiseGui;
import dev.hurens0hn.additions.registry.ModComponents;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import dev.hurens0hn.additions.util.PermissionHelper;
import dev.hurens0hn.additions.util.StrainTextUtil;
import eu.pb4.polymer.core.api.item.PolymerItem;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.UseCooldownComponent;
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
import java.util.Optional;

/**
 * "1&1 Kundenakquise" handheld wired phone item.
 * Right-clicking opens a paginated player selection sgui (wired in Milestone 6) to send
 * a delayed silent Marcell D'Avis visit toward the chosen player.
 */
public class KundenakquiseItem extends Item implements PolymerItem {
    public KundenakquiseItem(Settings settings) {
        super(settings
                .maxCount(1)
                .component(DataComponentTypes.ITEM_NAME, Text.translatableWithFallback(
                        "item.hurens0hn-additions.kundenakquise",
                        "1&1 Kundenakquise"
                ))
                .component(DataComponentTypes.USE_COOLDOWN, buildCooldown()));
    }

    public static UseCooldownComponent buildCooldown() {
        float secs = Math.max(0.05f, ConfigManager.get().marcell.phone.itemCooldownSeconds);
        return new UseCooldownComponent(secs, Optional.of(AssetPathsRegistry.ITEM_KUNDENAKQUISE));
    }

    public static ItemStack createStack() {
        ItemStack stack = new ItemStack(ModItems.KUNDENAKQUISE, 1);
        ModConfig.MarcellPhoneConfig cfg = ConfigManager.get().marcell.phone;
        stack.set(DataComponentTypes.USE_COOLDOWN, buildCooldown());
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
        new KundenakquiseGui(player, hand, false).open();
        return ActionResult.SUCCESS_SERVER;
    }

    @Override
    public Item getPolymerItem(ItemStack itemStack, PacketContext context) {
        return Items.COMPASS;
    }

    @Override
    public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context) {
        return PolymerResourcePackUtils.hasMainPack(context) ? AssetPathsRegistry.ITEM_KUNDENAKQUISE : null;
    }

    @Override
    public void modifyClientTooltip(List<Text> tooltip, ItemStack stack, PacketContext context) {
        tooltip.add(Text.translatableWithFallback(
                "item.hurens0hn-additions.kundenakquise.lore",
                "Right-click to dispatch Marcell D'Avis to any online customer."
        ).formatted(Formatting.BLUE, Formatting.ITALIC));
        appendInfusionTooltip(tooltip, stack);
    }

    public static void appendInfusionTooltip(List<Text> tooltip, ItemStack stack) {
        StrainDataComponent strainData = stack.get(ModComponents.STRAIN_DATA);
        if (strainData != null && strainData.strainId() != null && !strainData.strainId().isBlank()) {
            tooltip.add(Text.translatableWithFallback(
                    "item.hurens0hn-additions.kundenakquise.infused",
                    "Infused Strain: "
            ).formatted(Formatting.LIGHT_PURPLE).append(StrainTextUtil.coloredStrainName(StrainManager.get(strainData.strainId()))));
        }
    }
}
