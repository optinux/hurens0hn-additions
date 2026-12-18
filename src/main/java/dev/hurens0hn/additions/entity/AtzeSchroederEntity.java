package dev.hurens0hn.additions.entity;

import com.mojang.datafixers.util.Pair;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.integration.IntegrationManager;
import dev.hurens0hn.additions.integration.NpcStrainEffectHelper;
import dev.hurens0hn.additions.item.AtzeWearableItem;
import dev.hurens0hn.additions.item.BruzzlerItem;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.ItemStackUtil;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.TradedItem;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

/**
 * Server-side Atze Schröder wandering merchant rendered on vanilla 1.21.9+ clients as a Mannequin
 * with Wandering Trader AI, persistence, and configurable invulnerability/drops.
 */
public class AtzeSchroederEntity extends AbstractMannequinMerchantEntity {

    @Nullable
    private BlockPos wanderTarget;
    private int despawnDelay = 0;
    private int lastVoiceIndex = -1;
    private int nextVoiceTick = -1;
    private boolean jointRewardGiven = false;
    private boolean vipGreeted = false;
    private final AtzeVoiceController voiceController = new AtzeVoiceController();

    public AtzeSchroederEntity(EntityType<? extends MerchantEntity> entityType, World world) {
        super(entityType, world);
        applyConfigChanges();
    }

    public static DefaultAttributeContainer.Builder createAtzeAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 20.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.5)
                .add(EntityAttributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(1, new StopFollowingCustomerGoal(this));
        this.goalSelector.add(1, new FleeEntityGoal<>(this, ZombieEntity.class, 8.0f, 0.5, 0.5));
        this.goalSelector.add(1, new FleeEntityGoal<>(this, EvokerEntity.class, 12.0f, 0.5, 0.5));
        this.goalSelector.add(1, new FleeEntityGoal<>(this, VindicatorEntity.class, 8.0f, 0.5, 0.5));
        this.goalSelector.add(1, new FleeEntityGoal<>(this, VexEntity.class, 8.0f, 0.5, 0.5));
        this.goalSelector.add(1, new FleeEntityGoal<>(this, PillagerEntity.class, 15.0f, 0.5, 0.5));
        this.goalSelector.add(1, new FleeEntityGoal<>(this, IllusionerEntity.class, 12.0f, 0.5, 0.5));
        this.goalSelector.add(1, new FleeEntityGoal<>(this, ZoglinEntity.class, 10.0f, 0.5, 0.5));
        this.goalSelector.add(1, new EscapeDangerGoal(this, 0.5));
        this.goalSelector.add(1, new LookAtCustomerGoal(this));
        this.goalSelector.add(2, new WanderToTargetGoal(this, 2.0, 0.35));
        this.goalSelector.add(4, new GoToWalkTargetGoal(this, 0.35));
        this.goalSelector.add(8, new WanderAroundFarGoal(this, 0.35));
        this.goalSelector.add(9, new StopAndLookAtEntityGoal(this, PlayerEntity.class, 3.0f, 1.0f));
        this.goalSelector.add(10, new LookAtEntityGoal(this, MobEntity.class, 8.0f));
    }

    @Override
    public void applyConfigChanges() {
        ModConfig.AtzeConfig cfg = ConfigManager.get().atze;
        setCustomName(Text.literal(cfg.appearance.displayName));
        setCustomNameVisible(cfg.appearance.showNameTag);
        this.experiencePoints = cfg.deathExperiencePoints;
    }

    @Override
    protected ProfileComponent resolveClientProfile(@Nullable ServerPlayerEntity player) {
        return AtzeProfileHelper.resolveForPlayer(player);
    }

    @Override
    protected Optional<Text> resolveDescriptionSubtitle() {
        return optionalSubtitle(ConfigManager.get().atze.appearance.descriptionSubtitle);
    }

    @Override
    public List<Pair<EquipmentSlot, ItemStack>> getPolymerVisibleEquipment(List<Pair<EquipmentSlot, ItemStack>> items, ServerPlayerEntity player) {
        List<Pair<EquipmentSlot, ItemStack>> out = new ArrayList<>();
        if (AtzeProfileHelper.hasPacklessSkinFallback(player)) {
            ItemStack shirt = new ItemStack(Items.LEATHER_CHESTPLATE);
            shirt.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(AtzeWearableItem.RED_SHIRT_FALLBACK_RGB));
            out.add(Pair.of(EquipmentSlot.CHEST, shirt));

            ItemStack wig = new ItemStack(Items.LEATHER_HELMET);
            wig.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(AtzeWearableItem.WIG_FALLBACK_RGB));
            out.add(Pair.of(EquipmentSlot.HEAD, wig));

            ItemStack pants = new ItemStack(Items.LEATHER_LEGGINGS);
            pants.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(AtzeWearableItem.PANTS_FALLBACK_RGB));
            out.add(Pair.of(EquipmentSlot.LEGS, pants));

            ItemStack shoes = new ItemStack(Items.LEATHER_BOOTS);
            shoes.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(AtzeWearableItem.SHOES_FALLBACK_RGB));
            out.add(Pair.of(EquipmentSlot.FEET, shoes));
        }
        if (ConfigManager.get().atze.appearance.holdBruzzler) {
            ItemStack held = PolymerItemUtils.getPolymerItemStack(BruzzlerItem.createStack(1), PacketContext.create(player));
            out.add(Pair.of(EquipmentSlot.MAINHAND, held));
        }
        return out;
    }

    @Override
    public void tickMovement() {
        super.tickMovement();
        if (getEntityWorld() instanceof ServerWorld serverWorld) {
            tickDespawnDelay();
            this.voiceController.tick(serverWorld, this);
        }
    }

    @Override
    public void onRemoved() {
        this.voiceController.cleanup();
        NpcStrainEffectHelper.clearEntity(this);
        super.onRemoved();
    }

    @Override
    public void onDeath(DamageSource damageSource) {
        this.voiceController.cleanup();
        NpcStrainEffectHelper.clearEntity(this);
        super.onDeath(damageSource);
    }

    public void cleanupVoiceBubble() {
        this.voiceController.cleanup();
    }

    private void tickDespawnDelay() {
        if (this.despawnDelay > 0 && !this.hasCustomer() && --this.despawnDelay == 0) {
            this.discard();
        }
    }

    public void setDespawnDelay(int despawnDelay) {
        this.despawnDelay = Math.max(0, despawnDelay);
    }

    public int getDespawnDelay() {
        return this.despawnDelay;
    }

    public void setWanderTarget(@Nullable BlockPos wanderTarget) {
        this.wanderTarget = wanderTarget;
    }

    @Nullable
    public BlockPos getWanderTarget() {
        return this.wanderTarget;
    }

    public int getLastVoiceIndex() {
        return lastVoiceIndex;
    }

    public void setLastVoiceIndex(int lastVoiceIndex) {
        this.lastVoiceIndex = lastVoiceIndex;
    }

    public int getNextVoiceTick() {
        return nextVoiceTick;
    }

    public void setNextVoiceTick(int nextVoiceTick) {
        this.nextVoiceTick = nextVoiceTick;
    }

    @Override
    protected void writeCustomData(WriteView view) {
        super.writeCustomData(view);
        view.putInt("DespawnDelay", this.despawnDelay);
        view.putNullable("wander_target", BlockPos.CODEC, this.wanderTarget);
        view.putInt("LastVoiceIndex", this.lastVoiceIndex);
        view.putInt("NextVoiceTick", this.nextVoiceTick);
        view.putBoolean("JointRewardGiven", this.jointRewardGiven);
        view.putBoolean("VipGreeted", this.vipGreeted);
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        this.despawnDelay = Math.max(0, view.getInt("DespawnDelay", 0));
        this.wanderTarget = view.read("wander_target", BlockPos.CODEC).orElse(null);
        this.lastVoiceIndex = view.getInt("LastVoiceIndex", -1);
        this.nextVoiceTick = view.getInt("NextVoiceTick", -1);
        this.jointRewardGiven = view.getBoolean("JointRewardGiven", false);
        this.vipGreeted = view.getBoolean("VipGreeted", false);
        setBreedingAge(Math.max(0, getBreedingAge()));
        applyConfigChanges();
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(ServerWorld world, DamageSource source) {
        if (!source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY) && ConfigManager.get().atze.invulnerable) {
            return true;
        }
        return super.isInvulnerableTo(world, source);
    }

    @Override
    protected void dropLoot(ServerWorld world, DamageSource damageSource, boolean causedByPlayer) {
        if (ConfigManager.get().atze.dropOnDeath) {
            dropStack(world, BruzzlerItem.createStack(1));
        }
    }

    @Override
    protected int getExperienceToDrop(ServerWorld world) {
        return ConfigManager.get().atze.deathExperiencePoints;
    }

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        ItemStack held = player.getStackInHand(hand);
        if (held.isOf(ModItems.JOINT) && this.isAlive() && !this.isBaby()) {
            ModConfig cfg = ConfigManager.get();
            if (cfg.integration.enabled && cfg.integration.jointNpcInteractionsEnabled) {
                if (getEntityWorld().isClient()) {
                    return ActionResult.SUCCESS;
                }
                if (getEntityWorld() instanceof ServerWorld serverWorld && player instanceof ServerPlayerEntity sp) {
                    shareJointWithAtze(serverWorld, sp, held);
                }
                return ActionResult.SUCCESS;
            }
        }
        if (!held.isOf(Items.VILLAGER_SPAWN_EGG) && this.isAlive() && !this.hasCustomer() && !this.isBaby()) {
            if (hand == Hand.MAIN_HAND) {
                player.incrementStat(Stats.TALKED_TO_VILLAGER);
            }
            if (getEntityWorld() instanceof ServerWorld serverWorld) {
                TradeOfferList list = this.getOffers();
                if (list.isEmpty()) {
                    return ActionResult.CONSUME;
                }
                if (player instanceof ServerPlayerEntity sp) {
                    maybeGiveVipSample(serverWorld, sp);
                    this.voiceController.onTradeOpen(serverWorld, this, sp);
                }
                this.setCustomer(player);
                this.sendOffers(player, this.getDisplayName(), 1);
            }
            return ActionResult.SUCCESS;
        }
        return super.interactMob(player, hand);
    }

    private void shareJointWithAtze(ServerWorld world, ServerPlayerEntity player, ItemStack jointStack) {
        StrainDataComponent data = ItemStackUtil.getStrainData(jointStack);
        StrainDefinition strain = StrainManager.get(data.strainId());
        if (!player.isCreative()) {
            jointStack.decrement(1);
        }

        world.spawnParticles(
                new DustParticleEffect(strain.particleRgbColor(), 1.35f),
                getX(), getEyeY(), getZ(),
                12, 0.25, 0.2, 0.25, 0.02
        );
        world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getEyeY(), getZ(), 6, 0.18, 0.18, 0.18, 0.02);
        world.playSound(null, getBlockPos(), SoundEvents.ENTITY_BREEZE_INHALE, SoundCategory.NEUTRAL, 0.85f, 1.0f);

        NpcStrainEffectHelper.applyStrainToNpc(world, this, strain.id, 600);
        if (this.despawnDelay > 0) {
            this.despawnDelay += 12000;
        }

        if (!this.jointRewardGiven) {
            this.jointRewardGiven = true;
            int bonus = "grillmeister_og".equals(strain.id) ? 3 : 2;
            player.getInventory().offerOrDrop(BruzzlerItem.createStack(bonus));
            player.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.integration.atze_joint_thanks",
                    "Atze approves of the herb and hands you %s× Bruzzler!",
                    bonus
            ).formatted(net.minecraft.util.Formatting.GOLD), true);
        } else {
            player.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.integration.atze_joint_puff",
                    "Atze takes a massive puff and sticks around longer!"
            ).formatted(net.minecraft.util.Formatting.GREEN), true);
        }
    }

    private void maybeGiveVipSample(ServerWorld world, ServerPlayerEntity player) {
        ModConfig.IntegrationConfig intCfg = ConfigManager.get().integration;
        if (!intCfg.enabled || !intCfg.atzeDisguisePerksEnabled || this.vipGreeted) {
            return;
        }
        if (IntegrationManager.isWearingAtzeDisguise(player)) {
            this.vipGreeted = true;
            player.getInventory().offerOrDrop(BruzzlerItem.createStack(1));
            world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.NEUTRAL, 0.8f, 1.2f);
            player.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.integration.atze_vip_sample",
                    "Atze admires the matching outfit and tosses you a free VIP Bruzzler!"
            ).formatted(net.minecraft.util.Formatting.GOLD), true);
        }
    }

    @Override
    protected void fillRecipes() {
        ModConfig rootCfg = ConfigManager.get();
        ModConfig.TradingConfig cfg = rootCfg.atze.trading;
        Item currency = resolveCurrencyItem(cfg.currencyItem);
        int merchantXp = cfg.rewardXp ? 2 : 0;

        TradeOfferList list = this.getOffers();
        list.add(new TradeOffer(
                new TradedItem(currency, cfg.bruzzlerPrice),
                BruzzlerItem.createStack(cfg.bruzzlerCount),
                cfg.bruzzlerMaxUses,
                merchantXp,
                0.05f
        ));
        list.add(new TradeOffer(
                new TradedItem(currency, cfg.redShirtPrice),
                AtzeWearableItem.createRedShirtStack(),
                cfg.redShirtMaxUses,
                merchantXp,
                0.05f
        ));
        list.add(new TradeOffer(
                new TradedItem(currency, cfg.wigPrice),
                AtzeWearableItem.createWigStack(),
                cfg.wigMaxUses,
                merchantXp,
                0.05f
        ));
        list.add(new TradeOffer(
                new TradedItem(currency, cfg.pantsPrice),
                AtzeWearableItem.createPantsStack(),
                cfg.pantsMaxUses,
                merchantXp,
                0.05f
        ));
        list.add(new TradeOffer(
                new TradedItem(currency, cfg.shoesPrice),
                AtzeWearableItem.createShoesStack(),
                cfg.shoesMaxUses,
                merchantXp,
                0.05f
        ));

        if (rootCfg.integration.enabled && rootCfg.integration.atzeBarterEnabled) {
            addRotatingHerbOffers(list, currency, merchantXp);
        }
    }

    private void addRotatingHerbOffers(TradeOfferList list, Item currency, int merchantXp) {
        List<StrainDefinition> buybackPool = new ArrayList<>();
        List<StrainDefinition> mysteryPool = new ArrayList<>();
        for (StrainDefinition def : StrainManager.all()) {
            int rank = def.tierEnum().rank();
            if (rank <= 3) {
                buybackPool.add(def);
            }
            if (rank == 2 || rank == 3) {
                mysteryPool.add(def);
            }
        }
        if (!buybackPool.isEmpty()) {
            StrainDefinition picked = buybackPool.get(this.random.nextInt(buybackPool.size()));
            int emeraldPay = Math.min(64, 5 + picked.tierEnum().rank() * 2);
            list.add(new TradeOffer(
                    new TradedItem(ModItems.DRIED_BUD, 3),
                    new ItemStack(currency, emeraldPay),
                    6,
                    merchantXp,
                    0.05f
            ));
        }
        if (!mysteryPool.isEmpty()) {
            StrainDefinition picked = mysteryPool.get(this.random.nextInt(mysteryPool.size()));
            int price = 5 + picked.tierEnum().rank();
            list.add(new TradeOffer(
                    new TradedItem(currency, Math.min(64, price)),
                    ItemStackUtil.createStrainStack(ModItems.WEED_SEED, picked.id, 2),
                    3,
                    merchantXp,
                    0.05f
            ));
        }
    }

    @Override
    protected void afterUsing(TradeOffer offer) {
        if (ConfigManager.get().atze.trading.rewardXp && offer.shouldRewardPlayerExperience()) {
            int xp = 3 + this.random.nextInt(4);
            this.getEntityWorld().spawnEntity(new ExperienceOrbEntity(
                    this.getEntityWorld(),
                    this.getX(),
                    this.getY() + 0.5,
                    this.getZ(),
                    xp
            ));
        }
    }

    private static class WanderToTargetGoal extends Goal {
        private final AtzeSchroederEntity trader;
        private final double proximityDistance;
        private final double speed;

        WanderToTargetGoal(AtzeSchroederEntity trader, double proximityDistance, double speed) {
            this.trader = trader;
            this.proximityDistance = proximityDistance;
            this.speed = speed;
            this.setControls(EnumSet.of(Control.MOVE));
        }

        @Override
        public void stop() {
            this.trader.setWanderTarget(null);
            this.trader.getNavigation().stop();
        }

        @Override
        public boolean canStart() {
            BlockPos target = this.trader.getWanderTarget();
            return target != null && isTooFarFrom(target, this.proximityDistance);
        }

        @Override
        public void tick() {
            BlockPos target = this.trader.getWanderTarget();
            if (target != null && this.trader.getNavigation().isIdle()) {
                if (isTooFarFrom(target, 10.0)) {
                    Vec3d dir = new Vec3d(
                            target.getX() - this.trader.getX(),
                            target.getY() - this.trader.getY(),
                            target.getZ() - this.trader.getZ()
                    ).normalize();
                    Vec3d step = dir.multiply(10.0).add(this.trader.getX(), this.trader.getY(), this.trader.getZ());
                    this.trader.getNavigation().startMovingTo(step.x, step.y, step.z, this.speed);
                } else {
                    this.trader.getNavigation().startMovingTo(target.getX(), target.getY(), target.getZ(), this.speed);
                }
            }
        }

        private boolean isTooFarFrom(BlockPos pos, double distance) {
            return !pos.isWithinDistance(this.trader.getEntityPos(), distance);
        }
    }
}
