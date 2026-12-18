package dev.hurens0hn.additions.entity;

import com.mojang.datafixers.util.Pair;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.integration.IntegrationManager;
import dev.hurens0hn.additions.integration.NpcStrainEffectHelper;
import dev.hurens0hn.additions.item.BruzzlerItem;
import dev.hurens0hn.additions.item.KundenakquiseDeluxeItem;
import dev.hurens0hn.additions.item.KundenakquiseItem;
import dev.hurens0hn.additions.marcell.MarcellVisit;
import dev.hurens0hn.additions.marcell.MarcellVisitManager;
import dev.hurens0hn.additions.registry.ModItems;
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
import net.minecraft.sound.SoundCategory;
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
    private boolean deluxe = false;
    private int bruzzlerShootCooldown = 20;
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
                .add(EntityAttributes.MAX_HEALTH, 30.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.5)
                .add(EntityAttributes.FOLLOW_RANGE, 48.0)
                .add(EntityAttributes.ATTACK_DAMAGE, 6.0);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(1, new StopFollowingCustomerGoal(this));
        this.goalSelector.add(1, new LookAtCustomerGoal(this));
        this.goalSelector.add(2, new LongDoorInteractGoal(this, false));
        this.goalSelector.add(3, new MarcellMeleeGoal(this, 0.78));
        this.goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));

        this.targetSelector.add(1, new RevengeGoal(this));
        this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false,
                (entity, world) -> this.angry && entity instanceof PlayerEntity p && !p.isCreative() && !p.isSpectator()));
    }

    @Override
    public void applyConfigChanges() {
        ModConfig root = ConfigManager.get();
        ModConfig.MarcellConfig cfg = root.marcell;
        if (this.deluxe) {
            setCustomName(Text.literal(cfg.appearance.displayName + " (DELUXE)").formatted(Formatting.RED, Formatting.BOLD));
        } else {
            setCustomName(Text.literal(cfg.appearance.displayName));
        }
        setCustomNameVisible(cfg.appearance.showNameTag);
        this.experiencePoints = cfg.combat.deathExperiencePoints;

        double targetHp = this.deluxe ? root.integration.deluxeMaxHealth : cfg.combat.maxHealth;
        double targetDmg = this.deluxe ? root.integration.deluxeMeleeDamage : cfg.combat.attackDamage;

        EntityAttributeInstance maxHealth = getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(targetHp);
            if (getHealth() > targetHp) {
                setHealth((float) targetHp);
            }
        }
        EntityAttributeInstance attackDmg = getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
        if (attackDmg != null) {
            attackDmg.setBaseValue(targetDmg);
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
        if (this.deluxe) {
            ItemStack deluxePhone = PolymerItemUtils.getPolymerItemStack(KundenakquiseDeluxeItem.createStack(), PacketContext.create(player));
            out.add(Pair.of(EquipmentSlot.MAINHAND, deluxePhone));
            ItemStack offhandBruzzler = PolymerItemUtils.getPolymerItemStack(BruzzlerItem.createStack(1), PacketContext.create(player));
            out.add(Pair.of(EquipmentSlot.OFFHAND, offhandBruzzler));
        } else if (cfg.holdPhone) {
            ItemStack phone = PolymerItemUtils.getPolymerItemStack(KundenakquiseItem.createStack(), PacketContext.create(player));
            out.add(Pair.of(EquipmentSlot.MAINHAND, phone));
        }
        return out;
    }

    public boolean isDeluxe() {
        return this.deluxe;
    }

    public void setDeluxe(boolean deluxe) {
        this.deluxe = deluxe;
        applyConfigChanges();
        if (deluxe) {
            setHealth(getMaxHealth());
        }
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
        if (getEntityWorld() instanceof ServerWorld serverWorld) {
            if (this.orphanedCheckPending) {
                this.orphanedCheckPending = false;
                if (MarcellVisitManager.isOrphanEntity(serverWorld.getServer(), this)) {
                    discard();
                    return;
                }
            }
            if (this.deluxe && this.angry && this.isAlive()) {
                tickDeluxeBruzzlerAttack(serverWorld);
            }
        }
    }

    private void tickDeluxeBruzzlerAttack(ServerWorld world) {
        if (--this.bruzzlerShootCooldown > 0) {
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || target.getEntityWorld() != world) {
            return;
        }
        double sqDist = this.squaredDistanceTo(target);
        if (sqDist < 9.0 || sqDist > 400.0 || !this.canSee(target)) {
            return;
        }
        ModConfig.IntegrationConfig cfg = ConfigManager.get().integration;
        this.bruzzlerShootCooldown = cfg.deluxeProjectileCooldownTicks;

        double dx = target.getX() - this.getX();
        double dy = target.getBodyY(0.5) - this.getEyeY();
        double dz = target.getZ() - this.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);

        BruzzlerProjectileEntity proj = new BruzzlerProjectileEntity(world, this, cfg.deluxeProjectileDamage);
        proj.setPosition(this.getX(), this.getEyeY() - 0.1, this.getZ());
        proj.setVelocity(dx, dy + horiz * 0.14, dz, 1.45f, 2.5f);
        world.spawnEntity(proj);

        this.swingHand(Hand.OFF_HAND);
        world.playSound(null, this.getBlockPos(), SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.HOSTILE, 0.9f, 0.85f);
        world.playSound(null, this.getBlockPos(), SoundEvents.BLOCK_CAMPFIRE_CRACKLE, SoundCategory.HOSTILE, 0.7f, 1.15f);
    }

    @Override
    protected void writeCustomData(WriteView view) {
        super.writeCustomData(view);
        view.putNullable("MarcellVisitId", Uuids.CODEC, this.visitId);
        view.putBoolean("MarcellAngry", this.angry);
        view.putBoolean("MarcellDeluxe", this.deluxe);
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        this.visitId = view.read("MarcellVisitId", Uuids.CODEC).orElse(null);
        this.angry = view.getBoolean("MarcellAngry", false);
        this.deluxe = view.getBoolean("MarcellDeluxe", false);
        this.orphanedCheckPending = true;
        setBreedingAge(Math.max(0, getBreedingAge()));
        applyConfigChanges();
    }

    @Override
    public void onRemoved() {
        if (getEntityWorld() instanceof ServerWorld serverWorld
                && getRemovalReason() != null
                && getRemovalReason().shouldDestroy()) {
            MarcellVisitManager.onEntityRemoved(serverWorld, this);
        }
        NpcStrainEffectHelper.clearEntity(this);
        super.onRemoved();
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
        NpcStrainEffectHelper.clearEntity(this);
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

        ModConfig rootCfg = ConfigManager.get();
        if (held.isOf(ModItems.JOINT) && rootCfg.integration.enabled && rootCfg.integration.jointNpcInteractionsEnabled) {
            MarcellVisitManager.onJointOffered(serverWorld, this, sp, held);
            return ActionResult.SUCCESS;
        }

        ModConfig.MarcellConfig cfg = rootCfg.marcell;
        if (this.angry && cfg.trading.disableTradeWhileAngry) {
            sp.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.marcell.angry_no_trade",
                    "He's far too upset to discuss service contracts now!"
            ).formatted(Formatting.RED), true);
            return ActionResult.FAIL;
        }

        MarcellVisit visit = this.visitId != null ? MarcellVisitManager.findVisit(serverWorld.getServer(), this.visitId) : null;
        if (visit != null) {
            if (visit.deluxe && !this.angry && (visit.state == MarcellVisit.State.ARRIVING
                    || visit.state == MarcellVisit.State.KNOCK_1
                    || visit.state == MarcellVisit.State.HELLO
                    || visit.state == MarcellVisit.State.KNOCK_2
                    || visit.state == MarcellVisit.State.WAITING_AT_DOOR
                    || visit.state == MarcellVisit.State.DOORLESS_HELLO
                    || visit.state == MarcellVisit.State.DOORLESS_WAIT)) {
                MarcellVisitManager.triggerDoorOpened(serverWorld, this, visit, serverWorld.getServer());
                return ActionResult.SUCCESS;
            }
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

        if (!this.deluxe && rootCfg.integration.enabled && rootCfg.integration.atzeDisguisePerksEnabled
                && IntegrationManager.isWearingAtzeDisguise(sp)) {
            int vipPrice = rootCfg.integration.atzeDisguisePhonePrice;
            TradeOfferList currentOffers = this.getOffers();
            int currentPrice = !currentOffers.isEmpty()
                    ? currentOffers.get(0).getOriginalFirstBuyItem().getCount()
                    : cfg.trading.phonePrice;
            if ((visit == null || visit.discountedPrice == 0 || vipPrice < visit.discountedPrice)
                    && vipPrice < currentPrice) {
                if (visit != null) {
                    visit.discountedPrice = vipPrice;
                }
                applyOfferDiscount(vipPrice);
                sp.sendMessage(Text.translatableWithFallback(
                        "message.hurens0hn-additions.integration.marcell_vip_discount",
                        "VIP discount! Wearing Atze's look drops the phone price to %s emeralds.",
                        vipPrice
                ).formatted(Formatting.GOLD), true);
            }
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

    public void applyOfferDiscount(int newPrice) {
        ModConfig.MarcellTradingConfig cfg = ConfigManager.get().marcell.trading;
        Item currency = resolveCurrencyItem(cfg.currencyItem);
        int merchantXp = cfg.rewardXp ? 2 : 0;
        int clampedPrice = Math.max(1, Math.min(64, newPrice));

        TradeOfferList list = this.getOffers();
        int prevUses = !list.isEmpty() ? list.get(0).getUses() : 0;
        list.clear();
        TradeOffer offer = new TradeOffer(
                new TradedItem(currency, clampedPrice),
                KundenakquiseItem.createStack(),
                1,
                merchantXp,
                0.05f
        );
        for (int i = 0; i < prevUses; i++) {
            offer.use();
        }
        list.add(offer);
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
