package dev.hurens0hn.additions.entity;

import dev.hurens0hn.additions.mixin.MannequinEntityAccessor;
import dev.hurens0hn.additions.mixin.PlayerLikeEntityAccessor;
import eu.pb4.polymer.core.api.entity.PolymerEntity;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

import java.util.List;
import java.util.Optional;

/**
 * Shared PolymerEntity base class for server-side humanoid merchants rendered on vanilla 1.21.9+
 * clients as a MannequinEntity. Handles DataTracker slot isolation, skin profile injection,
 * subtitle formatting, and humanoid audio/merchant defaults.
 */
public abstract class AbstractMannequinMerchantEntity extends MerchantEntity implements PolymerEntity {
    protected static final byte ALL_SKIN_LAYERS = 0x7F;

    protected AbstractMannequinMerchantEntity(EntityType<? extends MerchantEntity> entityType, World world) {
        super(entityType, world);
    }

    protected abstract ProfileComponent resolveClientProfile(@Nullable ServerPlayerEntity player);

    protected abstract Optional<Text> resolveDescriptionSubtitle();

    public abstract void applyConfigChanges();

    protected static Optional<Text> optionalSubtitle(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(Text.literal(raw));
    }

    protected static Item resolveCurrencyItem(String rawId) {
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
                    resolveClientProfile(player)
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
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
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
}
