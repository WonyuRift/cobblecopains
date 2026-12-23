package fr.cobblecopains.mixin;

import fr.cobblecopains.client.attack.Nudge;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Un Pokémon qui charge ne bouscule pas les joueurs sur son passage : seule son image avance. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Inject(method = "pushEntities", at = @At("HEAD"), cancellable = true)
    private void cobblecopains$passThrough(CallbackInfo info) {
        if (Nudge.moved((LivingEntity) (Object) this)) {
            info.cancel();
        }
    }
}
