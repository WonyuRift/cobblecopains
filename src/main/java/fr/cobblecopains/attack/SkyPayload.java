package fr.cobblecopains.attack;

import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.client.attack.Weather;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.UUID;

/**
 * La météo et le champ d'un combat, au nom de Showdown ({@code sandstorm}, {@code electricterrain}…), vides s'il n'y en a pas.
 * {@code spread} : jusqu'où vont les Pokémon depuis le milieu du combat.
 */
public record SkyPayload(UUID battle, Vec3 center, float spread, String weather, String terrain) implements CustomPacketPayload {
    private static final Type<SkyPayload> TYPE = new Type<>(Cobblecopains.id("sky"));
    private static final StreamCodec<ByteBuf, SkyPayload> CODEC = StreamCodec.of((buffer, sky) -> {
        UUIDUtil.STREAM_CODEC.encode(buffer, sky.battle);
        buffer.writeDouble(sky.center.x);
        buffer.writeDouble(sky.center.y);
        buffer.writeDouble(sky.center.z);
        buffer.writeFloat(sky.spread);
        ByteBufCodecs.STRING_UTF8.encode(buffer, sky.weather);
        ByteBufCodecs.STRING_UTF8.encode(buffer, sky.terrain);
    }, buffer -> new SkyPayload(UUIDUtil.STREAM_CODEC.decode(buffer), new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()),
            buffer.readFloat(), ByteBufCodecs.STRING_UTF8.decode(buffer), ByteBufCodecs.STRING_UTF8.decode(buffer)));

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToClient(TYPE, CODEC, (payload, context) -> Weather.show(payload));
    }

    @Override
    public Type<SkyPayload> type() {
        return TYPE;
    }
}
