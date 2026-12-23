package fr.cobblecopains.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.cobblecopains.text.LocalizedText;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Un PNJ créé en jeu. Son skin est à part, dans un fichier PNG du même nom.
 *
 * @param greeting  ce qu'il dit quand il n'a pas de quête
 * @param team      son équipe, vide s'il ne combat pas
 * @param slim      vrai si le skin est fait pour des bras fins
 * @param equipment son armure et ce qu'il tient. Il ne les perd jamais
 * @param look      la créature à laquelle il ressemble, vide pour un joueur avec son skin
 * @param size      1 pour sa taille normale
 */
public record NpcProfile(String name, LocalizedText greeting, List<Member> team, boolean slim, Map<EquipmentSlot, ItemStack> equipment,
                         Optional<NpcLook> look, float size) {
    public static final int MAX_NAME_LENGTH = 32;
    public static final int MAX_TEAM = 6;
    /** Les emplacements d'un personnage, de la tête aux mains. Les autres sont pour les animaux. */
    public static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND);

    public static final Codec<NpcProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("name").forGetter(NpcProfile::name),
            LocalizedText.CODEC.optionalFieldOf("greeting", LocalizedText.EMPTY).forGetter(NpcProfile::greeting),
            Member.CODEC.listOf(0, MAX_TEAM).optionalFieldOf("team", List.of()).forGetter(NpcProfile::team),
            Codec.BOOL.optionalFieldOf("slim", false).forGetter(NpcProfile::slim),
            Codec.unboundedMap(EquipmentSlot.CODEC, ItemStack.CODEC).optionalFieldOf("equipment", Map.of()).forGetter(NpcProfile::equipment),
            NpcLook.CODEC.optionalFieldOf("look").forGetter(NpcProfile::look),
            Codec.floatRange(NpcLook.MIN_SIZE, NpcLook.MAX_SIZE).optionalFieldOf("size", 1F).forGetter(NpcProfile::size)
    ).apply(instance, NpcProfile::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, NpcProfile> STREAM_CODEC = NeoForgeStreamCodecs.composite(
            ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH), NpcProfile::name,
            LocalizedText.STREAM_CODEC, NpcProfile::greeting,
            Member.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_TEAM)), NpcProfile::team,
            ByteBufCodecs.BOOL, NpcProfile::slim,
            ByteBufCodecs.map(size -> new EnumMap<>(EquipmentSlot.class), NeoForgeStreamCodecs.enumCodec(EquipmentSlot.class),
                    ItemStack.STREAM_CODEC, EquipmentSlot.values().length), NpcProfile::equipment,
            ByteBufCodecs.optional(NpcLook.STREAM_CODEC), NpcProfile::look,
            ByteBufCodecs.FLOAT, NpcProfile::size,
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
