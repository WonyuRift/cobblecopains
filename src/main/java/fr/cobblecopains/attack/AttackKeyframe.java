package fr.cobblecopains.attack;

import com.cobblemon.mod.common.api.molang.ExpressionLike;
import com.cobblemon.mod.common.api.moves.animations.ActionEffectContext;
import com.cobblemon.mod.common.api.moves.animations.TargetsProvider;
import com.cobblemon.mod.common.api.moves.animations.UsersProvider;
import com.cobblemon.mod.common.api.moves.animations.keyframes.ActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.ConditionalActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.EntityConditionalActionEffectKeyframe;
import com.cobblemon.mod.common.util.MoLangExtensionsKt;
import kotlin.Unit;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * L'étape {@code cobblecopains:attack} des fichiers {@code action_effects} de Cobblemon : elle montre une de nos attaques.
 * Elle n'attend pas la fin du dessin : le fichier garde la main sur les sons et les pauses.
 */
public final class AttackKeyframe extends ConditionalActionEffectKeyframe implements EntityConditionalActionEffectKeyframe {
    private static final ExpressionLike HIT = MoLangExtensionsKt.asExpressionLike("q.missed(q.entity.uuid) == false");

    // Remplis depuis le fichier
    private String attack = "";
    /** Ce qu'on montre quand Cobblemon ne donne pas de cible : le premier tour d'une attaque qui en prend deux. */
    private String alone = "";
    /** Secondes d'élan avant que l'attaque parte. */
    private float charge = 1;
    /** Secondes entre le départ et le choc. */
    private float travel = 0.4F;
    /** Le type dont on ajoute les sons, comme {@code fire}. Vide : seulement les sons du fichier. */
    private String sounds = "";
    /** 1 pour une attaque ordinaire, plus pour une attaque puissante. */
    private float loud = 1;
    /** Vrai pour une attaque de statut : elle a ses propres sons, plus doux. */
    private boolean status;

    public static void register() {
        ActionEffectKeyframe.Companion.getTypes().put("cobblecopains:attack", AttackKeyframe.class);
    }

    @Override
    public ExpressionLike getEntityCondition() {
        return HIT;
    }

    @Override
    public CompletableFuture<Unit> playWhenTrue(ActionEffectContext context) {
        List<AttackPayload.Target> targets = new ArrayList<>();
        for (Object provider : context.getProviders()) {
            if (provider instanceof TargetsProvider found) {
                found.getEntities().forEach(target -> targets.add(new AttackPayload.Target(target.getId(), test(context, target, false))));
            }
        }
        String shown = targets.isEmpty() ? alone : attack;
        for (Object provider : context.getProviders()) {
            if (provider instanceof UsersProvider found && !shown.isEmpty()) {
                for (Entity user : found.getEntities()) {
                    List<AttackPayload.Target> seen = targets.isEmpty() ? List.of(new AttackPayload.Target(user.getId(), true)) : targets;
                    PacketDistributor.sendToPlayersTrackingEntity(user, new AttackPayload(shown, user.getId(), seen, charge, travel, new AttackPayload.Sound(sounds, loud, status)));
                }
            }
        }
        return CompletableFuture.completedFuture(Unit.INSTANCE);
    }
}
