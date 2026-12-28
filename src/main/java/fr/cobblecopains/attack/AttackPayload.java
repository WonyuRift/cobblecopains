package fr.cobblecopains.attack;

import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.client.attack.ClientAttacks;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;

/** Le serveur demande aux joueurs proches de dessiner une attaque. */
public record AttackPayload(String attack, int attacker, List<Target> targets, float charge, float travel, Sound sound) implements CustomPacketPayload {
    private static final Type<AttackPayload> TYPE = new Type<>(Cobblecopains.id("attack"));
    private static final StreamCodec<ByteBuf, AttackPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, AttackPayload::attack,
            ByteBufCodecs.VAR_INT, AttackPayload::attacker,
            Target.CODEC.apply(ByteBufCodecs.list()), AttackPayload::targets,
            ByteBufCodecs.FLOAT, AttackPayload::charge,
            ByteBufCodecs.FLOAT, AttackPayload::travel,
            Sound.CODEC, AttackPayload::sound,
            AttackPayload::new);

    public record Target(int entity, boolean hit) {
        private static final StreamCodec<ByteBuf, Target> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Target::entity,
                ByteBufCodecs.BOOL, Target::hit,
                Target::new);
    }

    /** Les sons à ajouter : ceux de ce type (feu, eau…), plus forts si {@code loud} est grand. Un type vide n'ajoute rien. {@code status} : une attaque de statut, qui ne frappe pas. */
    public record Sound(String type, float loud, boolean status) {
        private static final StreamCodec<ByteBuf, Sound> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Sound::type,
                ByteBufCodecs.FLOAT, Sound::loud,
                ByteBufCodecs.BOOL, Sound::status,
                Sound::new);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToClient(TYPE, CODEC, (payload, context) -> ClientAttacks.start(payload));
    }

    @Override
    public Type<AttackPayload> type() {
        return TYPE;
    }
}
