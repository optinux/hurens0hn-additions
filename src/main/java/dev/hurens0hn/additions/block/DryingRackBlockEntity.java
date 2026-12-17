package dev.hurens0hn.additions.block;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.registry.ModBlockEntities;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.ItemStackUtil;
import eu.pb4.polymer.virtualentity.api.attachment.BlockBoundAttachment;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * BlockEntity holding up to 4 hanging buds and persisting their drying progress across chunk unloads & restarts.
 */
public class DryingRackBlockEntity extends BlockEntity {
    public static final int SLOTS = 4;
    private static final int TICK_STEP = 20;

    private final ItemStack[] slots = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
    private final int[] progressTicks = new int[SLOTS];
    private final int[] targetTicks = new int[SLOTS];
    private int tickCounter = 0;

    public DryingRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DRYING_RACK, pos, state);
    }

    public ItemStack getSlotStack(int index) {
        return (index >= 0 && index < SLOTS) ? slots[index] : ItemStack.EMPTY;
    }

    public boolean tryInsertFreshBud(ItemStack handStack, boolean creative) {
        if (!handStack.isOf(ModItems.FRESH_BUD) || handStack.isEmpty()) {
            return false;
        }
        for (int i = 0; i < SLOTS; i++) {
            if (slots[i].isEmpty()) {
                slots[i] = handStack.copyWithCount(1);
                progressTicks[i] = 0;
                targetTicks[i] = Math.max(40, ConfigManager.get().dryingTimeTicks);
                if (!creative) {
                    handStack.decrement(1);
                }
                markDirty();
                refreshElementHolder();
                return true;
            }
        }
        return false;
    }

    public ItemStack tryTakeDriedBud() {
        for (int i = 0; i < SLOTS; i++) {
            if (slots[i].isOf(ModItems.DRIED_BUD)) {
                ItemStack out = slots[i].copy();
                slots[i] = ItemStack.EMPTY;
                progressTicks[i] = 0;
                targetTicks[i] = 0;
                markDirty();
                refreshElementHolder();
                return out;
            }
        }
        return ItemStack.EMPTY;
    }

    public ItemStack tryTakeAnyBud() {
        for (int i = SLOTS - 1; i >= 0; i--) {
            if (!slots[i].isEmpty()) {
                ItemStack out = slots[i].copy();
                slots[i] = ItemStack.EMPTY;
                progressTicks[i] = 0;
                targetTicks[i] = 0;
                markDirty();
                refreshElementHolder();
                return out;
            }
        }
        return ItemStack.EMPTY;
    }

    public boolean hasAnyDrying() {
        for (int i = 0; i < SLOTS; i++) {
            if (slots[i].isOf(ModItems.FRESH_BUD)) {
                return true;
            }
        }
        return false;
    }

    public int countOccupiedSlots() {
        int c = 0;
        for (ItemStack s : slots) {
            if (!s.isEmpty()) {
                c++;
            }
        }
        return c;
    }

    public int getHighestProgressPercent() {
        int best = 0;
        for (int i = 0; i < SLOTS; i++) {
            if (slots[i].isOf(ModItems.DRIED_BUD)) {
                return 100;
            }
            if (slots[i].isOf(ModItems.FRESH_BUD) && targetTicks[i] > 0) {
                int pct = Math.min(99, (int) Math.round((progressTicks[i] * 100.0) / targetTicks[i]));
                if (pct > best) {
                    best = pct;
                }
            }
        }
        return best;
    }

    public static void serverTick(World world, BlockPos pos, BlockState state, DryingRackBlockEntity be) {
        if (world.isClient() || !(world instanceof ServerWorld sw)) {
            return;
        }
        be.tickCounter++;
        if (be.tickCounter % TICK_STEP != 0 || !be.hasAnyDrying()) {
            return;
        }

        double speed = 1.0;
        boolean skyOpen = sw.isSkyVisible(pos.up());
        if (skyOpen && sw.isRaining()) {
            speed *= 0.4;
        } else if (skyOpen && sw.isDay()) {
            speed *= ConfigManager.get().dryingSunBoostMultiplier;
        }
        if (sw.getBiome(pos).value().getTemperature() >= 1.0f) {
            speed *= 1.25;
        }

        int step = Math.max(1, (int) Math.round(TICK_STEP * speed));
        boolean changed = false;
        boolean finishedAny = false;

        for (int i = 0; i < SLOTS; i++) {
            if (!be.slots[i].isOf(ModItems.FRESH_BUD)) {
                continue;
            }
            int target = be.targetTicks[i] > 0 ? be.targetTicks[i] : ConfigManager.get().dryingTimeTicks;
            be.progressTicks[i] += step;
            if (be.progressTicks[i] >= target) {
                StrainDataComponent data = ItemStackUtil.getStrainData(be.slots[i]);
                be.slots[i] = ItemStackUtil.createStrainStack(ModItems.DRIED_BUD, data, 1);
                be.progressTicks[i] = target;
                be.targetTicks[i] = target;
                finishedAny = true;
            }
            changed = true;
        }

        if (changed) {
            be.markDirty();
        }
        if (finishedAny) {
            sw.playSound(null, pos, SoundEvents.BLOCK_COMPOSTER_READY, SoundCategory.BLOCKS, 0.7f, 1.25f);
            be.refreshElementHolder();
        }
    }

    public void refreshElementHolder() {
        if (this.world instanceof ServerWorld sw) {
            BlockBoundAttachment attachment = BlockBoundAttachment.get(sw, this.pos);
            if (attachment != null && attachment.holder() instanceof DryingRackElementHolder holder) {
                holder.updateSlots(this.getCachedState(), this);
                holder.tick();
            }
        }
    }

    @Override
    protected void writeData(WriteView view) {
        super.writeData(view);
        for (int i = 0; i < SLOTS; i++) {
            view.put("slot_" + i, ItemStack.OPTIONAL_CODEC, slots[i]);
            view.putInt("prog_" + i, progressTicks[i]);
            view.putInt("target_" + i, targetTicks[i]);
        }
    }

    @Override
    protected void readData(ReadView view) {
        super.readData(view);
        for (int i = 0; i < SLOTS; i++) {
            slots[i] = view.read("slot_" + i, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
            progressTicks[i] = view.getInt("prog_" + i, 0);
            targetTicks[i] = view.getInt("target_" + i, ConfigManager.get().dryingTimeTicks);
        }
        refreshElementHolder();
    }

    @Override
    public void onBlockReplaced(BlockPos pos, BlockState oldState) {
        super.onBlockReplaced(pos, oldState);
        if (this.world instanceof ServerWorld sw && !sw.getBlockState(pos).isOf(oldState.getBlock())) {
            for (int i = 0; i < SLOTS; i++) {
                if (!slots[i].isEmpty()) {
                    ItemScatterer.spawn(sw, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, slots[i].copy());
                    slots[i] = ItemStack.EMPTY;
                }
            }
        }
    }
}
