package dev.hurens0hn.additions.entity;

import com.mojang.datafixers.util.Pair;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.item.AtzeWearableItem;
import dev.hurens0hn.additions.item.BruzzlerItem;
import dev.hurens0hn.additions.mixin.MannequinEntityAccessor;
import dev.hurens0hn.additions.mixin.PlayerLikeEntityAccessor;
import eu.pb4.polymer.core.api.entity.PolymerEntity;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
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
public class AtzeSchroederEntity extends MerchantEntity implements PolymerEntity {
    private static final byte ALL_SKIN_LAYERS = 0x7F;

    @Nullable
    private BlockPos wanderTarget;
    private int despawnDelay = 0;
    private int lastVoiceIndex = -1;
    private int nextVoiceTick = -1;
    private final AtzeVoiceController voiceController = new AtzeVoiceController();

    public AtzeSchroederEntity(EntityType<? extends MerchantEntity> entityType, World world) {
        super(entityType, world);
        this.experiencePoints = 0;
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

    public void applyConfigChanges() {
        ModConfig.AtzeConfig cfg = ConfigManager.get().atze;
        setCustomName(Text.literal(cfg.appearance.displayName));
        setCustomNameVisible(cfg.appearance.showNameTag);
    }

    @Override
    public EntityType<?> getPolymerEntityType(PacketContext context) {
        return EntityType.MANNEQUIN;
    }

    @Override
    public void modifyRawTrackedData(List<DataTracker.SerializedEntry<?>> data, ServerPlayerEntity player, boolean initial) {
        int mannequinStartId = PlayerLikeEntityAccessor.getMainArmId().id();
        data.removeIf(entry -> entry.id() >= mannequinStartId);

        if (initial) {
            data.add(DataTracker.SerializedEntry.of(
                    PlayerLikeEntityAccessor.getMainArmId(),
                    (byte) Arm.RIGHT.getId()
            ));
            data.add(DataTracker.SerializedEntry.of(
                    PlayerLikeEntityAccessor.getPlayerModeCustomizationId(),
                    ALL_SKIN_LAYERS
            ));
            data.add(DataTracker.SerializedEntry.of(
                    MannequinEntityAccessor.getProfile(),
                    AtzeProfileHelper.resolveForPlayer(player)
            ));
            data.add(DataTracker.SerializedEntry.of(
                    MannequinEntityAccessor.getImmovable(),
                    Boolean.FALSE
            ));
            data.add(DataTracker.SerializedEntry.of(
                    MannequinEntityAccessor.getDescription(),
                    resolveDescriptionSubtitle()
            ));
        }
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
        }
        if (ConfigManager.get().atze.appearance.holdBruzzler) {
            ItemStack held = PolymerItemUtils.getPolymerItemStack(BruzzlerItem.createStack(1), PacketContext.create(player));
            out.add(Pair.of(EquipmentSlot.MAINHAND, held));
        }
        return out;
    }

    private Optional<Text> resolveDescriptionSubtitle() {
        String subtitle = ConfigManager.get().atze.appearance.descriptionSubtitle;
        if (subtitle == null || subtitle.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(Text.literal(subtitle));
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
        super.onRemoved();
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
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        this.despawnDelay = Math.max(0, view.getInt("DespawnDelay", 0));
        this.wanderTarget = view.read("wander_target", BlockPos.CODEC).orElse(null);
        this.lastVoiceIndex = view.getInt("LastVoiceIndex", -1);
        this.nextVoiceTick = view.getInt("NextVoiceTick", -1);
        setBreedingAge(Math.max(0, getBreedingAge()));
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
        return 0;
    }

    @Override
    public boolean isLeveledMerchant() {
        return false;
    }

    @Override
    public boolean canRefreshTrades() {
        return false;
    }

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        ItemStack held = player.getStackInHand(hand);
        if (!held.isOf(Items.VILLAGER_SPAWN_EGG) && this.isAlive() && !this.hasCustomer() && !this.isBaby()) {
            if (hand == Hand.MAIN_HAND) {
                player.incrementStat(Stats.TALKED_TO_VILLAGER);
            }
            if (getEntityWorld() instanceof ServerWorld serverWorld) {
                TradeOfferList list = this.getOffers();
                if (list.isEmpty()) {
                    return ActionResult.CONSUME;
                }
                this.setCustomer(player);
                this.sendOffers(player, this.getDisplayName(), 1);
                if (player instanceof ServerPlayerEntity serverPlayer) {
                    this.voiceController.onTradeOpen(serverWorld, this, serverPlayer);
                }
            }
            return ActionResult.SUCCESS;
        }
        return super.interactMob(player, hand);
    }

    @Override
    protected void fillRecipes() {
        ModConfig.TradingConfig cfg = ConfigManager.get().atze.trading;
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

    private static Item resolveCurrencyItem(String rawId) {
        Identifier id = Identifier.tryParse(rawId);
        if (id != null && Registries.ITEM.containsId(id)) {
            Item item = Registries.ITEM.get(id);
            if (item != Items.AIR) {
                return item;
            }
        }
        return Items.EMERALD;
    }

    @Override
    @Nullable
    public PassiveEntity createChild(ServerWorld world, PassiveEntity entity) {
        return null;
    }

    @Override
    @Nullable
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_PLAYER_DEATH;
    }

    @Override
    public SoundEvent getYesSound() {
        return SoundEvents.ENTITY_VILLAGER_YES;
    }

    @Override
    protected SoundEvent getTradingSound(boolean sold) {
        return sold ? SoundEvents.ENTITY_VILLAGER_YES : SoundEvents.ENTITY_VILLAGER_NO;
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
