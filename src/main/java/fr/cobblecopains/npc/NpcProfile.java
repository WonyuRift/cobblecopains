package fr.cobblecopains.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.cobblecopains.text.LocalizedText;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Un PNJ créé en jeu. Son skin est à part, dans un fichier PNG du même nom.
 *
 * @param greeting ce qu'il dit quand il n'a pas de quête
 * @param team     son équipe, vide s'il ne combat pas
 * @param slim     vrai si le skin est fait pour des bras fins
 */
public record NpcProfile(String name, LocalizedText greeting, List<Member> team, boolean slim) {
    public static final int MAX_NAME_LENGTH = 32;
    public static final int MAX_TEAM = 6;

    public static final Codec<NpcProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("name").forGetter(NpcProfile::name),
            LocalizedText.CODEC.optionalFieldOf("greeting", LocalizedText.EMPTY).forGetter(NpcProfile::greeting),
            Member.CODEC.listOf(0, MAX_TEAM).optionalFieldOf("team", List.of()).forGetter(NpcProfile::team),
            Codec.BOOL.optionalFieldOf("slim", false).forGetter(NpcProfile::slim)
    ).apply(instance, NpcProfile::new));
    public static final StreamCodec<ByteBuf, NpcProfile> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH), NpcProfile::name,
            LocalizedText.STREAM_CODEC, NpcProfile::greeting,
            Member.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_TEAM)), NpcProfile::team,
            ByteBufCodecs.BOOL, NpcProfile::slim,
            NpcProfile::new);

    /** Un Pokémon de l'équipe. */
    public record Member(ResourceLocation species, int level) {
        static final Codec<Member> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("species").forGetter(Member::species),
                Codec.intRange(1, 100).fieldOf("level").forGetter(Member::level)
        ).apply(instance, Member::new));
        static final StreamCodec<ByteBuf, Member> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Member::species,
                ByteBufCodecs.VAR_INT, Member::level,
                Member::new);
    }
}
