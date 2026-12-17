package dev.hurens0hn.additions.mixin;

import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.decoration.MannequinEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Optional;

/**
 * Exposes MannequinEntity's DataTracker keys for server-side PolymerEntity rendering.
 */
@Mixin(MannequinEntity.class)
public interface MannequinEntityAccessor {
    @Accessor("PROFILE")
    static TrackedData<ProfileComponent> getProfile() {
        throw new AssertionError();
    }

    @Accessor("IMMOVABLE")
    static TrackedData<Boolean> getImmovable() {
        throw new AssertionError();
    }

    @Accessor("DESCRIPTION")
    static TrackedData<Optional<Text>> getDescription() {
        throw new AssertionError();
    }
}
