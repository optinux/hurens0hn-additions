package dev.hurens0hn.additions.mixin;

import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.data.TrackedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes PlayerLikeEntity's DataTracker keys so PolymerEntity packets can target vanilla Mannequin slots cleanly.
 */
@Mixin(PlayerLikeEntity.class)
public interface PlayerLikeEntityAccessor {
    @Accessor("MAIN_ARM_ID")
    static TrackedData<Byte> getMainArmId() {
        throw new AssertionError();
    }

    @Accessor("PLAYER_MODE_CUSTOMIZATION_ID")
    static TrackedData<Byte> getPlayerModeCustomizationId() {
        throw new AssertionError();
    }
}
