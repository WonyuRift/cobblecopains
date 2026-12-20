package fr.cobblecopains.quest;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.cobblecopains.npc.NpcNames;
import fr.cobblecopains.text.LocalizedText;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;

import java.util.Optional;

/**
 * Ce que le joueur doit faire dans une quête. Pour ajouter un type d'objectif : une valeur dans {@link Type},
 * un record ici, et un appel à {@link QuestService#advance} quand l'action a lieu.
 */
public sealed interface QuestObjective {
    Codec<QuestObjective> CODEC = Type.CODEC.dispatch("type", QuestObjective::type, Type::codec);

    Type type();

    /** Ce qui distingue cet objectif des autres. L'avancement du joueur est enregistré sous ce nom. */
    String key();

    /** Le nombre de fois où l'action est demandée. */
    int count();

    Component description();

    /** L'avancement actuel, à partir de la valeur enregistrée pour ce joueur. */
    default int progress(ServerPlayer player, int saved) {
        return Math.min(saved, count());
    }

    /** Appelé quand le joueur rend la quête. */
    default void onTurnIn(ServerPlayer player) {
    }

    /**
     * Parler à un PNJ.
     *
     * @param reply ce qu'il répond, pour une quête écrite en jeu
     */
    record Talk(ResourceLocation npc, LocalizedText reply) implements QuestObjective {
        static final MapCodec<Talk> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("npc").forGetter(Talk::npc),
                LocalizedText.CODEC.optionalFieldOf("reply", LocalizedText.EMPTY).forGetter(Talk::reply)
        ).apply(instance, Talk::new));

        @Override
        public Type type() {
            return Type.TALK;
        }

        @Override
        public String key() {
            return "talk/" + npc;
        }

        @Override
        public int count() {
            return 1;
        }

        @Override
        public Component description() {
            return Component.translatable("cobblecopains.quest.objective.talk", NpcNames.of(npc));
        }
    }

    /** Capturer des Pokémon, d'une espèce précise ou non. */
    record Capture(Optional<ResourceLocation> species, int count) implements QuestObjective {
        static final MapCodec<Capture> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ResourceLocation.CODEC.optionalFieldOf("species").forGetter(Capture::species),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(Capture::count)
        ).apply(instance, Capture::new));

        public boolean accepts(ResourceLocation captured) {
            return species.isEmpty() || species.get().equals(captured);
        }

        @Override
        public Type type() {
            return Type.CAPTURE;
        }

        @Override
        public String key() {
            return species.map(id -> "capture/" + id).orElse("capture");
        }

        @Override
        public Component description() {
            if (species.isEmpty()) {
                return Component.translatable("cobblecopains.quest.objective.capture_any");
            }
            Species found = PokemonSpecies.getByIdentifier(species.get());
            return Component.translatable("cobblecopains.quest.objective.capture",
                    found != null ? found.getTranslatedName() : Component.literal(species.get().toString()));
        }
    }

    /** Gagner des combats Pokémon, contre n'importe qui. */
    record Battle(int count) implements QuestObjective {
        static final MapCodec<Battle> CODEC = ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1)
                .xmap(Battle::new, Battle::count);

        @Override
        public Type type() {
            return Type.BATTLE;
        }

        @Override
        public String key() {
            return "battle";
        }

        @Override
        public Component description() {
            return Component.translatable("cobblecopains.quest.objective.battle");
        }
    }

    /** Rapporter des objets. Ils sont comptés dans l'inventaire, puis repris quand la quête est rendue. */
    record Bring(Item item, int count) implements QuestObjective {
        static final MapCodec<Bring> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(Bring::item),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(Bring::count)
        ).apply(instance, Bring::new));

        @Override
        public Type type() {
            return Type.ITEM;
        }

        @Override
        public String key() {
            return "item/" + BuiltInRegistries.ITEM.getKey(item);
        }

        @Override
        public Component description() {
            return Component.translatable("cobblecopains.quest.objective.item", item.getDescription());
        }

        @Override
        public int progress(ServerPlayer player, int saved) {
            return Math.min(player.getInventory().countItem(item), count);
        }

        @Override
        public void onTurnIn(ServerPlayer player) {
            player.getInventory().clearOrCountMatchingItems(stack -> stack.is(item), count, player.inventoryMenu.getCraftSlots());
            player.containerMenu.broadcastChanges();
        }
    }

    enum Type implements StringRepresentable {
        TALK("talk"),
        CAPTURE("capture"),
        BATTLE("battle"),
        ITEM("item");

        static final Codec<Type> CODEC = StringRepresentable.fromEnum(Type::values);

        private final String name;

        Type(String name) {
            this.name = name;
        }

        MapCodec<? extends QuestObjective> codec() {
            return switch (this) {
                case TALK -> Talk.CODEC;
                case CAPTURE -> Capture.CODEC;
                case BATTLE -> Battle.CODEC;
                case ITEM -> Bring.CODEC;
            };
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}
