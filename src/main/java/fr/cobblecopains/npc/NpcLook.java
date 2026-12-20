package fr.cobblecopains.npc;

import com.cobblemon.mod.common.CobblemonEntities;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.cobblemon.mod.common.pokemon.Species;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.cobblecopains.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

import java.util.Optional;
import java.util.Set;

/**
 * L'apparence d'un PNJ qui ne ressemble pas à un joueur : une créature de Minecraft ou d'un mod, ou un Pokémon.
 * Il reste un PNJ, avec ses quêtes, son dialogue et ses combats : seuls son dessin et la place qu'il prend changent.
 *
 * @param aspects pour un Pokémon, sa forme et sa couleur, comme {@code alolan} ou {@link #SHINY}
 */
public record NpcLook(Kind kind, ResourceLocation id, Set<String> aspects) {
    public static final String SHINY = "shiny";
    public static final float MIN_SIZE = 0.1F;
    public static final float MAX_SIZE = 5;
    /** Au-delà, un PNJ géant attraperait tous les clics autour de lui. */
    private static final float MAX_HITBOX_WIDTH = 8;
    private static final float MAX_HITBOX_HEIGHT = 16;
    private static final int MAX_ASPECTS = 16;
    private static final int MAX_ASPECT_LENGTH = 64;

    public static final Codec<NpcLook> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            StringRepresentable.fromEnum(Kind::values).fieldOf("type").forGetter(NpcLook::kind),
            ResourceLocation.CODEC.fieldOf("id").forGetter(NpcLook::id),
            Codec.string(1, MAX_ASPECT_LENGTH).listOf(0, MAX_ASPECTS).<Set<String>>xmap(Set::copyOf, aspects -> aspects.stream().sorted().toList())
                    .optionalFieldOf("aspects", Set.of()).forGetter(NpcLook::aspects)
    ).apply(instance, NpcLook::new));
    public static final StreamCodec<ByteBuf, NpcLook> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(id -> Kind.values()[id], Kind::ordinal), NpcLook::kind,
            ResourceLocation.STREAM_CODEC, NpcLook::id,
            ByteBufCodecs.stringUtf8(MAX_ASPECT_LENGTH).apply(ByteBufCodecs.list(MAX_ASPECTS)).map(Set::copyOf, aspects -> aspects.stream().toList()), NpcLook::aspects,
            NpcLook::new);

    public enum Kind implements StringRepresentable {
        ENTITY("entity"),
        POKEMON("pokemon");

        private final String name;

        Kind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static NpcLook entity(ResourceLocation id) {
        return new NpcLook(Kind.ENTITY, id, Set.of());
    }

    public static NpcLook pokemon(ResourceLocation species, Set<String> aspects) {
        return new NpcLook(Kind.POKEMON, species, aspects);
    }

    /** Vrai pour tout ce qui est vivant, donc pas pour une flèche ou un bateau. Les joueurs et les Pokémon se choisissent autrement. */
    public static boolean isCreature(EntityType<?> type) {
        return DefaultAttributes.hasSupplier(type) && type != EntityType.PLAYER && type != CobblemonEntities.NPC && type != CobblemonEntities.POKEMON;
    }

    /** Sa taille dans le jeu. Vide si cette créature n'existe pas, par exemple parce que son mod a été retiré. */
    public Optional<EntityDimensions> dimensions() {
        return switch (kind) {
            case ENTITY -> BuiltInRegistries.ENTITY_TYPE.getOptional(id).filter(NpcLook::isCreature).map(EntityType::getDimensions);
            case POKEMON -> Optional.ofNullable(PokemonSpecies.getByIdentifier(id)).filter(Species::getImplemented)
                    .map(species -> species.getForm(aspects)).map(form -> form.getHitbox().scale(form.getBaseScale()));
        };
    }

    /**
     * Aussi utilisé par l'aperçu de l'atelier.
     *
     * @param look vide pour l'apparence d'un joueur
     */
    public static void apply(NPCEntity npc, Optional<NpcLook> look, float size) {
        EntityDimensions dimensions = look.flatMap(NpcLook::dimensions).orElse(null);
        if (dimensions == null) {
            npc.removeData(ModAttachments.NPC_LOOK);
        } else {
            npc.setData(ModAttachments.NPC_LOOK, look.get());
        }
        npc.setHitboxScale(size);
        npc.setHitbox(dimensions == null ? null : EntityDimensions.scalable(
                Math.min(dimensions.width(), MAX_HITBOX_WIDTH / size), Math.min(dimensions.height(), MAX_HITBOX_HEIGHT / size)));
        npc.refreshDimensions();
    }
}
