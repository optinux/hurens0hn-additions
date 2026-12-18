package dev.hurens0hn.additions.registry;

import dev.hurens0hn.additions.entity.AtzeSchroederEntity;
import dev.hurens0hn.additions.entity.BruzzlerProjectileEntity;
import dev.hurens0hn.additions.entity.MarcellDavisEntity;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.core.api.entity.PolymerEntityUtils;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

/**
 * Registers server-side Polymer entities and their default living/mob attributes.
 */
public final class ModEntities {
    private ModEntities() {
    }

    public static final Identifier ATZE_ID = AssetPathsRegistry.id("atze_schroeder");
    public static final RegistryKey<EntityType<?>> ATZE_KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, ATZE_ID);

    public static final EntityType<AtzeSchroederEntity> ATZE_SCHROEDER = Registry.register(
            Registries.ENTITY_TYPE,
            ATZE_KEY,
            EntityType.Builder.create(AtzeSchroederEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.6f, 1.8f)
                    .eyeHeight(1.62f)
                    .maxTrackingRange(10)
                    .build(ATZE_KEY)
    );

    public static final Identifier MARCELL_ID = AssetPathsRegistry.id("marcell_davis");
    public static final RegistryKey<EntityType<?>> MARCELL_KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, MARCELL_ID);

    public static final EntityType<MarcellDavisEntity> MARCELL_DAVIS = Registry.register(
            Registries.ENTITY_TYPE,
            MARCELL_KEY,
            EntityType.Builder.create(MarcellDavisEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.6f, 1.8f)
                    .eyeHeight(1.62f)
                    .maxTrackingRange(10)
                    .build(MARCELL_KEY)
    );

    public static final Identifier BRUZZLER_PROJ_ID = AssetPathsRegistry.id("bruzzler_projectile");
    public static final RegistryKey<EntityType<?>> BRUZZLER_PROJ_KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, BRUZZLER_PROJ_ID);

    public static final EntityType<BruzzlerProjectileEntity> BRUZZLER_PROJECTILE = Registry.register(
            Registries.ENTITY_TYPE,
            BRUZZLER_PROJ_KEY,
            EntityType.Builder.<BruzzlerProjectileEntity>create(BruzzlerProjectileEntity::new, SpawnGroup.MISC)
                    .dimensions(0.3f, 0.3f)
                    .maxTrackingRange(4)
                    .trackingTickInterval(10)
                    .build(BRUZZLER_PROJ_KEY)
    );

    public static void init() {
        PolymerEntityUtils.registerType(ATZE_SCHROEDER);
        PolymerEntityUtils.registerType(MARCELL_DAVIS);
        PolymerEntityUtils.registerType(BRUZZLER_PROJECTILE);
        FabricDefaultAttributeRegistry.register(ATZE_SCHROEDER, AtzeSchroederEntity.createAtzeAttributes());
        FabricDefaultAttributeRegistry.register(MARCELL_DAVIS, MarcellDavisEntity.createMarcellAttributes());
    }
}
