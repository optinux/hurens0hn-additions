package dev.hurens0hn.additions.entity;

import com.mojang.datafixers.util.Pair;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.item.KundenakquiseItem;
import dev.hurens0hn.additions.marcell.MarcellVisit;
import dev.hurens0hn.additions.marcell.MarcellVisitManager;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.ai.pathing.MobNavigation;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Uuids;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.TradedItem;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Server-side Marcell D'Avis NPC rendered as a vanilla 1.21.9+ Mannequin.
 * Extends AbstractMannequinMerchantEntity for shared Mannequin skin/DataTracker handling,
 * vanilla Merchant trading, door-aware navigation, and configurable anger/melee behavior.
 */
public class MarcellDavisEntity extends AbstractMannequinMerchantEntity {
    private static final String PROFILE_KEY = "hurens0hn-additions:marcell_davis";
    private static final int SUIT_JACKET_FALLBACK_RGB = 0x2C2624;
    private static final int SUIT_PANTS_FALLBACK_RGB = 0x26211F;

    @Nullable
    private UUID visitId;
    private boolean angry = false;
    private boolean orphanedCheckPending = true;

    public MarcellDavisEntity(EntityType<? extends MerchantEntity> entityType, World world) {
        super(entityType, world);
        if (getNavigation() instanceof MobNavigation mobNav) {
            mobNav.setCanOpenDoors(true);
            mobNav.getNodeMaker().setCanOpenDoors(true);
            mobNav.getNodeMaker().setCanEnterOpenDoors(true);
        }
        applyConfigChanges();
    }

    public static DefaultAttributeContainer.Builder createMarcellAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 20.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.5)
                .add(EntityAttributes.FOLLOW_RANGE, 48.0)
                .add(EntityAttributes.ATTACK_DAMAGE, 2.0);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(1, new StopFollowingCustomerGoal(this));
        this.goalSelector.add(1, new LookAtCustomerGoal(this));
        this.goalSelector.add(2, new LongDoorInteractGoal(this, false));
        this.goalSelector.add(3, new MarcellMeleeGoal(this, 0.65));
        this.goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));

        this.targetSelector.add(1, new RevengeGoal(this));
        this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false,
                (entity, world) -> this.angry && entity instanceof PlayerEntity p && !p.isCreative() && !p.isSpectator()));
    }

    @Override
    public void applyConfigChanges() {
        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;
        setCustomName(Text.literal(cfg.appearance.displayName));
        setCustomNameVisible(cfg.appearance.showNameTag);
        this.experiencePoints = cfg.combat.deathExperiencePoints;

        EntityAttributeInstance maxHealth = getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(cfg.combat.maxHealth);
            if (getHealth() > cfg.combat.maxHealth) {
                setHealth((float) cfg.combat.maxHealth);
            }
        }
        EntityAttributeInstance attackDmg = getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (attackDmg != null) {
            attackDmg.setBaseValue(cfg.combat.attackDamage);
        }
    }

    @Override
    protected ProfileComponent resolveClientProfile(@Nullable ServerPlayerEntity player) {
        ModConfig.MarcellAppearanceConfig cfg = ConfigManager.get().marcell.appearance;
        return MannequinProfileHelper.resolveForPlayer(
                player,
                AssetPathsRegistry.ENTITY_SKIN_MARCELL,
                PROFILE_KEY,
                "MarcellDAvis",
                cfg.skinTextureValue,
                cfg.skinTextureSignature,
                cfg.preferSignedSkin
        );
    }

    @Override
    protected Optional<Text> resolveDescriptionSubtitle() {
        return optionalSubtitle(ConfigManager.get().marcell.appearance.descriptionSubtitle);
    }

    @Override
    public List<Pair<EquipmentSlot, ItemStack>> getPolymerVisibleEquipment(List<Pair<EquipmentSlot, ItemStack>> items, ServerPlayerEntity player) {
        List<Pair<EquipmentSlot, ItemStack>> out = new ArrayList<>();
        ModConfig.MarcellAppearanceConfig cfg = ConfigManager.get().marcell.appearance;
        if (MannequinProfileHelper.hasPacklessSkinFallback(player, cfg.skinTextureValue, cfg.preferSignedSkin)) {
            ItemStack suitJacket = new ItemStack(Items.LEATHER_CHESTPLATE);
            suitJacket.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(SUIT_JACKET_FALLBACK_RGB));
            out.add(Pair.of(EquipmentSlot.CHEST, suitJacket));

            ItemStack suitPants = new ItemStack(Items.LEATHER_LEGGINGS);
            suitPants.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(SUIT_PANTS_FALLBACK_RGB));
            out.add(Pair.of(EquipmentSlot.LEGS, suitPants));
        }
        if (cfg.holdPhone) {
            ItemStack phone = PolymerItemUtils.getPolymerItemStack(KundenakquiseItem.createStack(), PacketContext.create(player));
            out.add(Pair.of(EquipmentSlot.MAINHAND, phone));
        }
        return out;
    }

    @Nullable
    public UUID getVisitId() {
        return visitId;
    }

    public void setVisitId(@Nullable UUID visitId) {
        this.visitId = visitId;
        this.orphanedCheckPending = false;
    }

    public boolean isAngry() {
        return angry;
    }

    public void setAngry(boolean angry) {
        this.angry = angry;
        if (!angry) {
            setTarget(null);
            setAttacking(false);
        }
    }

    @Override
    public void tickMovement() {
        super.tickMovement();
        if (getEntityWorld() instanceof ServerWorld serverWorld && this.orphanedCheckPending) {
            this.orphanedCheckPending = false;
            if (MarcellVisitManager.isOrphanEntity(serverWorld.getServer(), this)) {
                discard();
            }
        }
    }

    @Override
    protected void writeCustomData(WriteView view) {
        super.writeCustomData(view);
        view.putNullable("MarcellVisitId", Uuids.CODEC, this.visitId);
        view.putBoolean("MarcellAngry", this.angry);
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        this.visitId = view.read("MarcellVisitId", Uuids.CODEC).orElse(null);
        this.angry = view.getBoolean("MarcellAngry", false);
        this.orphanedCheckPending = true;
        setBreedingAge(Math.max(0, getBreedingAge()));
    }

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        boolean damaged = super.damage(world, source, amount);
        if (damaged && this.isAlive() && source.getAttacker() instanceof LivingEntity attacker) {
            MarcellVisitManager.onEntityDamaged(world, this, attacker);
        }
        return damaged;
    }

    @Override
    public void onDeath(DamageSource damageSource) {
        if (getEntityWorld() instanceof ServerWorld serverWorld) {
            MarcellVisitManager.onEntityDied(serverWorld, this);
        }
        super.onDeath(damageSource);
    }

    @Override
    protected void dropLoot(ServerWorld world, DamageSource damageSource, boolean causedByPlayer) {
        if (ConfigManager.get().marcell.combat.dropOnDeath) {
            super.dropLoot(world, damageSource, causedByPlayer);
        }
    }

    @Override
    protected int getExperienceToDrop(ServerWorld world) {
        return ConfigManager.get().marcell.combat.deathExperiencePoints;
    }

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        ItemStack held = player.getStackInHand(hand);
        if (held.isOf(Items.VILLAGER_SPAWN_EGG) || !this.isAlive() || this.isBaby()) {
            return super.interactMob(player, hand);
        }
        if (getEntityWorld().isClient()) {
            return ActionResult.SUCCESS;
        }
        if (!(getEntityWorld() instanceof ServerWorld serverWorld) || !(player instanceof ServerPlayerEntity sp)) {
            return ActionResult.PASS;
        }

        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;
        if (this.angry && cfg.trading.disableTradeWhileAngry) {
            sp.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.marcell.angry_no_trade",
                    "He's far too upset to discuss service contracts now!"
            ).formatted(Formatting.RED), true);
            return ActionResult.FAIL;
        }

        MarcellVisit visit = this.visitId != null ? MarcellVisitManager.findVisit(serverWorld.getServer(), this.visitId) : null;
        if (visit != null) {
            if (visit.state == MarcellVisit.State.DOOR_OPENED) {
                sp.sendMessage(Text.translatableWithFallback(
                        "message.hurens0hn-additions.marcell.listen_pitch",
                        "Hold on — hear out the full 1&1 pitch first!"
                ).formatted(Formatting.YELLOW), true);
                return ActionResult.CONSUME;
            }
            if (visit.state == MarcellVisit.State.DOORLESS_WAIT) {
                MarcellVisitManager.triggerDoorOpened(serverWorld, this, visit, serverWorld.getServer());
                return ActionResult.SUCCESS;
            }
            if (visit.state != MarcellVisit.State.TRADING_OPEN && !(this.angry && !cfg.trading.disableTradeWhileAngry)) {
                return ActionResult.CONSUME;
            }
        }

        if (this.hasCustomer()) {
            return ActionResult.CONSUME;
        }

        TradeOfferList list = this.getOffers();
        if (list.isEmpty()) {
            return ActionResult.CONSUME;
        }
        if (hand == Hand.MAIN_HAND) {
            player.incrementStat(Stats.TALKED_TO_VILLAGER);
        }
        this.setCustomer(player);
        this.sendOffers(player, this.getDisplayName(), 1);
        return ActionResult.SUCCESS;
    }

    @Override
    protected void fillRecipes() {
        ModConfig.MarcellTradingConfig cfg = ConfigManager.get().marcell.trading;
        Item currency = resolveCurrencyItem(cfg.currencyItem);
        int merchantXp = cfg.rewardXp ? 2 : 0;

        this.getOffers().add(new TradeOffer(
                new TradedItem(currency, cfg.phonePrice),
                KundenakquiseItem.createStack(),
                1,
                merchantXp,
                0.05f
        ));
    }

    @Override
    protected void afterUsing(TradeOffer offer) {
        if (ConfigManager.get().marcell.trading.rewardXp && offer.shouldRewardPlayerExperience()) {
            int xp = 3 + this.random.nextInt(4);
            this.getEntityWorld().spawnEntity(new ExperienceOrbEntity(
                    this.getEntityWorld(),
                    this.getX(),
                    this.getY() + 0.5,
                    this.getZ(),
                    xp
            ));
        }
        if (getEntityWorld() instanceof ServerWorld serverWorld) {
            MarcellVisitManager.onTradeCompleted(serverWorld.getServer(), this);
        }
    }

    @Override
    public void playAmbientSound() {
        // Marcell only uses his custom 1&1 voice clips, never vanilla mob ambient sounds.
    }

    @Override
    public void onSellingItem(ItemStack stack) {
        // Suppress vanilla MerchantEntity's ENTITY_VILLAGER_YES / ENTITY_VILLAGER_NO sounds.
    }

    @Override
    public SoundEvent getYesSound() {
        return SoundEvents.INTENTIONALLY_EMPTY;
    }

    @Override
    protected SoundEvent getTradingSound(boolean sold) {
        return SoundEvents.INTENTIONALLY_EMPTY;
    }

    @Override
    public void playCelebrateSound() {
        // Suppress vanilla MerchantEntity's ENTITY_VILLAGER_CELEBRATE sound.
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_PLAYER_DEATH;
    }

    private static final class MarcellMeleeGoal extends MeleeAttackGoal {
        private final MarcellDavisEntity marcell;
        private int customCooldown = 0;

        MarcellMeleeGoal(MarcellDavisEntity marcell, double speed) {
            super(marcell, speed, true);
            this.marcell = marcell;
        }

        @Override
        public boolean canStart() {
            return this.marcell.isAngry() && super.canStart();
        }

        @Override
        public boolean shouldContinue() {
            return this.marcell.isAngry() && super.shouldContinue();
        }

        @Override
        public void tick() {
            if (this.customCooldown > 0) {
                this.customCooldown--;
            }
            super.tick();
        }

        @Override
        protected void resetCooldown() {
            this.customCooldown = ConfigManager.get().marcell.combat.attackCooldownTicks;
        }

        @Override
        protected boolean isCooledDown() {
            return this.customCooldown <= 0;
        }

        @Override
        protected int getCooldown() {
            return this.customCooldown;
        }

        @Override
        protected int getMaxCooldown() {
            return ConfigManager.get().marcell.combat.attackCooldownTicks;
        }
    }
}
