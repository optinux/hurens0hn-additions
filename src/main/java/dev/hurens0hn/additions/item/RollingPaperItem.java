package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import dev.hurens0hn.additions.util.ItemStackUtil;
import dev.hurens0hn.additions.util.StrainTextUtil;
import eu.pb4.polymer.core.api.item.PolymerItem;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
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
 * Thin rolling paper crafted from paper + sugar cane.
 * Right-click while holding Ground Herb in the offhand to quick-roll a Joint.
 */
public class RollingPaperItem extends Item implements PolymerItem {
    public RollingPaperItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient() || !(user instanceof ServerPlayerEntity player)) {
            return ActionResult.PASS;
        }
        Hand otherHand = hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND;
        ItemStack paperStack = player.getStackInHand(hand);
        ItemStack groundStack = player.getStackInHand(otherHand);
        if (!groundStack.isOf(ModItems.GROUND_WEED)) {
            return ActionResult.PASS;
        }

        StrainDataComponent data = ItemStackUtil.getStrainData(groundStack);
        ItemStack joint = ItemStackUtil.createStrainStack(ModItems.JOINT, data, 1);

        if (!player.isCreative()) {
            paperStack.decrement(1);
            groundStack.decrement(1);
        }
        player.getInventory().offerOrDrop(joint);
        player.getEntityWorld().playSound(null, player.getBlockPos(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundCategory.PLAYERS, 0.7f, 1.25f);
        player.sendMessage(
                Text.literal("Rolled ").formatted(Formatting.GRAY)
                        .append(StrainTextUtil.coloredStrainName(StrainManager.get(data.strainId())))
                        .append(Text.literal(" Joint").formatted(Formatting.GRAY)),
                true
        );
        return ActionResult.SUCCESS_SERVER;
    }

    @Override
    public Item getPolymerItem(ItemStack itemStack, PacketContext context) {
        return Items.PAPER;
    }

    @Override
    public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context) {
        return PolymerResourcePackUtils.hasMainPack(context) ? AssetPathsRegistry.ITEM_ROLLING_PAPER : null;
    }

    @Override
    public void modifyClientTooltip(List<Text> tooltip, ItemStack stack, PacketContext context) {
        tooltip.add(Text.literal("Craft or offhand-combine with Ground Herb to roll a Joint.").formatted(Formatting.GRAY));
    }
}
