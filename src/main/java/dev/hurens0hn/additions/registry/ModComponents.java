package dev.hurens0hn.additions.registry;

import dev.hurens0hn.additions.data.BowlDataComponent;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.core.api.other.PolymerComponent;
import net.minecraft.component.ComponentType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/**
 * Registers server-only data components and informs Polymer never to sync raw custom types to vanilla clients.
 */
public final class ModComponents {
    private ModComponents() {
    }

    public static final ComponentType<StrainDataComponent> STRAIN_DATA = register(
            "strain_data",
            ComponentType.<StrainDataComponent>builder().codec(StrainDataComponent.CODEC).build()
    );

    public static final ComponentType<BowlDataComponent> BOWL_DATA = register(
            "bowl_data",
            ComponentType.<BowlDataComponent>builder().codec(BowlDataComponent.CODEC).build()
    );

    private static <T> ComponentType<T> register(String name, ComponentType<T> type) {
        ComponentType<T> registered = Registry.register(Registries.DATA_COMPONENT_TYPE, AssetPathsRegistry.id(name), type);
        PolymerComponent.registerDataComponent(registered);
        return registered;
    }

    public static void init() {
    }
}
