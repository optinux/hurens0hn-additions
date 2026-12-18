package dev.hurens0hn.additions.entity;

import dev.hurens0hn.additions.item.BruzzlerItem;
import dev.hurens0hn.additions.registry.ModEntities;
import dev.hurens0hn.additions.registry.ModItems;
import eu.pb4.polymer.core.api.entity.PolymerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;
import xyz.nucleoid.packettweaker.PacketContext;

/**
 * Sizzling Bruzzler sausage projectile hurled by Deluxe Marcell D'Avis.
 * Rendered on vanilla clients as a thrown Snowball carrying the Bruzzler item stack.
 */
public class BruzzlerProjectileEntity extends ThrownItemEntity implements PolymerEntity {
    public static final String BALLOON_TAG = "hurens0hn_marcell_balloon";

    private float damage = 5.0f;

    public BruzzlerProjectileEntity(EntityType<? extends BruzzlerProjectileEntity> entityType, World world) {
        super(entityType, world);
        this.setItem(BruzzlerItem.createStack(1));
    }

    public BruzzlerProjectileEntity(ServerWorld world, LivingEntity owner, float damage) {
        super(ModEntities.BRUZZLER_PROJECTILE, owner, world, BruzzlerItem.createStack(1));
        this.damage = damage;
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.BRUZZLER;
    }

    @Override
    public EntityType<?> getPolymerEntityType(PacketContext context) {
        return EntityType.SNOWBALL;
    }

    @Override
    protected boolean canHit(Entity entity) {
        return super.canHit(entity) && entity != this.getOwner() && !entity.getCommandTags().contains(BALLOON_TAG);
    }

    @Override
    protected void writeCustomData(WriteView view) {
        super.writeCustomData(view);
        view.putFloat("BruzzlerDamage", this.damage);
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        this.damage = view.getFloat("BruzzlerDamage", 5.0f);
    }

    @Override
    protected void onEntityHit(EntityHitResult entityHitResult) {
        super.onEntityHit(entityHitResult);
        Entity hit = entityHitResult.getEntity();
        if (!(getEntityWorld() instanceof ServerWorld serverWorld)) {
            return;
        }
        if (hit == getOwner() || hit.getCommandTags().contains(BALLOON_TAG)) {
            return;
        }
        hit.damage(serverWorld, getDamageSources().thrown(this, getOwner()), this.damage);
        serverWorld.spawnParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 6, 0.15, 0.15, 0.15, 0.03);
        serverWorld.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY(), getZ(), 4, 0.12, 0.12, 0.12, 0.02);
        serverWorld.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_GENERIC_BURN, SoundCategory.HOSTILE, 0.8f, 1.2f);
    }

    @Override
    protected void onCollision(HitResult hitResult) {
        super.onCollision(hitResult);
        if (getEntityWorld() instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY(), getZ(), 3, 0.1, 0.1, 0.1, 0.01);
            this.discard();
        }
    }
}
