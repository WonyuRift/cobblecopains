package fr.cobblecopains.mixin;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NeoForge permet de tourner la caméra, mais pas de la déplacer. Priorité 900 : les mods qui la font trembler passent après. */
@Mixin(value = Camera.class, priority = 900)
abstract class CameraMixin {
    @Shadow
    private Vec3 position;
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot, float roll);

    @Inject(method = "setup", at = @At("TAIL"))
    private void cobblecopains$filmBattle(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick, CallbackInfo info) {
        BattleCamera.Pose pose = BattleCamera.frame(position, yRot, xRot, partialTick);
        if (pose != null) {
            setRotation(pose.yaw(), pose.pitch(), 0);
            setPosition(pose.eye());
            this.detached = pose.showPlayer();
        }
    }
}
