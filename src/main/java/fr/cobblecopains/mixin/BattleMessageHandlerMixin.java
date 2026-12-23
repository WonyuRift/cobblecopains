package fr.cobblecopains.mixin;

import com.cobblemon.mod.common.client.net.battle.BattleMessageHandler;
import com.cobblemon.mod.common.net.messages.client.battle.BattleMessagePacket;
import fr.cobblecopains.client.BattleCamera;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cobblemon n'a pas d'événement pour dire au jeu du joueur qu'une attaque commence. */
@Mixin(BattleMessageHandler.class)
abstract class BattleMessageHandlerMixin {
    @Inject(method = "handle(Lcom/cobblemon/mod/common/net/messages/client/battle/BattleMessagePacket;Lnet/minecraft/client/Minecraft;)V", at = @At("HEAD"))
    private void cobblecopains$followAttack(BattleMessagePacket packet, Minecraft game, CallbackInfo info) {
        packet.getMessages().forEach(BattleCamera::onMessage);
    }
}
