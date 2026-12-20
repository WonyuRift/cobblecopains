package fr.cobblecopains.quest;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.cobblecopains.npc.NpcNames;
import fr.cobblecopains.text.LocalizedText;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Ce que le joueur doit faire dans une étape de quête. Pour ajouter un type d'objectif : une valeur dans {@link Type}, un
 * record ici, un appel à {@link QuestService#advance} quand l'action a lieu ({@link QuestEvents}), et les champs du
 * formulaire dans {@code ObjectiveFormScreen}.
 */
public sealed interface QuestObjective {
    Codec<QuestObjective> CODEC = Type.CODEC.dispatch("type", QuestObjective::type, Type::codec);

    Type type();

    /** Ce qui distingue cet objectif des autres. L'avancement du joueur est enregistré sous ce nom. */
    String key();

    /** Le nombre de fois où l'action est demandée. */
    int count();

    /** @param language la langue du joueur, pour les textes écrits en jeu */
    Component description(String language);

    /** L'avancement actuel, à partir de la valeur enregistrée pour ce joueur. */
    default int progress(ServerPlayer player, int saved) {
        return Math.min(saved, count());
    }

    /** Vrai si l'objectif est rempli par l'endroit où se trouve le joueur. Vérifié chaque seconde. */
    default boolean isReachedBy(ServerPlayer player) {
        return false;
    }

    /** Appelé quand le joueur termine l'étape. */
    default void onTurnIn(ServerPlayer player) {
    }

    /** Le PNJ dont cet objectif a besoin. */
    default Optional<ResourceLocation> wantedNpc() {
        return Optional.empty();
    }

    /** Les Pokémon dont cet objectif a besoin. */
    default PokemonFilter filter() {
        return PokemonFilter.ANY;
    }

    default Stream<LocalizedText> texts() {
        return Stream.empty();
    }

    /** Un nom qui n'existe pas, en dehors de {@link #wantedNpc}. */
    default Optional<QuestProblem> problem(MinecraftServer server) {
        return filter().problem();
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
        public Component description(String language) {
            return Component.translatable("cobblecopains.quest.objective.talk", NpcNames.of(npc));
        }

        @Override
        public Optional<ResourceLocation> wantedNpc() {
            return Optional.of(npc);
        }

        @Override
        public Stream<LocalizedText> texts() {
            return Stream.of(reply);
        }
    }

    /** Capturer des Pokémon. */
    record Capture(PokemonFilter filter, int count) implements QuestObjective {
        static final MapCodec<Capture> CODEC = counted(PokemonFilter.CODEC, Capture::filter, Capture::new);

        @Override
        public Type type() {
            return Type.CAPTURE;
        }

        @Override
        public String key() {
            return "capture" + filter.key();
        }

        @Override
        public Component description(String language) {
            return Component.translatable("cobblecopains.quest.objective.capture", filter.describe());
        }
    }

    /** Faire évoluer des Pokémon. Le filtre porte sur le Pokémon avant son évolution. */
    record Evolve(PokemonFilter filter, int count) implements QuestObjective {
        static final MapCodec<Evolve> CODEC = counted(PokemonFilter.CODEC, Evolve::filter, Evolve::new);

        @Override
        public Type type() {
            return Type.EVOLVE;
        }

        @Override
        public String key() {
            return "evolve" + filter.key();
        }

        @Override
        public Component description(String language) {
            return Component.translatable("cobblecopains.quest.objective.evolve", filter.describe());
        }
    }

    /** Vaincre des Pokémon sauvages en combat. */
    record Defeat(PokemonFilter filter, int count) implements QuestObjective {
        static final MapCodec<Defeat> CODEC = counted(PokemonFilter.CODEC, Defeat::filter, Defeat::new);

        @Override
        public Type type() {
            return Type.DEFEAT;
        }

        @Override
        public String key() {
            return "defeat" + filter.key();
        }

        @Override
        public Component description(String language) {
            return Component.translatable("cobblecopains.quest.objective.defeat", filter.describe());
        }
    }

    /**
     * Avoir un Pokémon dans son équipe. Il reste au joueur.
     *
     * @param level le niveau minimum
     */
    record Show(PokemonFilter filter, int level) implements QuestObjective {
        static final MapCodec<Show> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                PokemonFilter.CODEC.forGetter(Show::filter),
                Codec.intRange(1, 100).optionalFieldOf("level", 1).forGetter(Show::level)
        ).apply(instance, Show::new));

        @Override
        public Type type() {
            return Type.SHOW;
        }

        @Override
        public String key() {
            return "show" + filter.key() + "/" + level;
        }

        @Override
        public int count() {
            return 1;
        }

        @Override
        public Component description(String language) {
            return level > 1 ? Component.translatable("cobblecopains.quest.objective.show_level", filter.describe(), level)
                    : Component.translatable("cobblecopains.quest.objective.show", filter.describe());
        }

        @Override
        public int progress(ServerPlayer player, int saved) {
            for (Pokemon pokemon : Cobblemon.INSTANCE.getStorage().getParty(player)) {
                if (pokemon.getLevel() >= level && filter.accepts(pokemon)) {
                    return 1;
                }
            }
            return 0;
        }
    }

    /** Gagner des combats Pokémon, contre un PNJ précis ou contre n'importe qui. */
    record Battle(Optional<ResourceLocation> npc, int count) implements QuestObjective {
        static final MapCodec<Battle> CODEC = counted(ResourceLocation.CODEC.optionalFieldOf("npc"), Battle::npc, Battle::new);

        @Override
        public Type type() {
            return Type.BATTLE;
        }

        @Override
        public String key() {
            return npc.map(id -> "battle/" + id).orElse("battle");
        }

        @Override
        public Component description(String language) {
            return npc.map(id -> Component.translatable("cobblecopains.quest.objective.battle_npc", NpcNames.of(id)))
                    .orElseGet(() -> Component.translatable("cobblecopains.quest.objective.battle"));
        }

        @Override
        public Optional<ResourceLocation> wantedNpc() {
            return npc;
        }
    }

    /** Rapporter des objets. Ils sont comptés dans l'inventaire, puis repris à la fin de l'étape. */
    record Bring(Item item, int count) implements QuestObjective {
        static final MapCodec<Bring> CODEC = counted(BuiltInRegistries.ITEM.byNameCodec().fieldOf("item"), Bring::item, Bring::new);

        @Override
        public Type type() {
            return Type.ITEM;
        }

        @Override
        public String key() {
            return "item/" + BuiltInRegistries.ITEM.getKey(item);
        }

        @Override
        public Component description(String language) {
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

    /** Fabriquer des objets : établi, four, tailleur de pierre. */
    record Craft(Item item, int count) implements QuestObjective {
        static final MapCodec<Craft> CODEC = counted(BuiltInRegistries.ITEM.byNameCodec().fieldOf("item"), Craft::item, Craft::new);

        @Override
        public Type type() {
            return Type.CRAFT;
        }

        @Override
        public String key() {
            return "craft/" + BuiltInRegistries.ITEM.getKey(item);
        }

        @Override
        public Component description(String language) {
            return Component.translatable("cobblecopains.quest.objective.craft", item.getDescription());
        }
    }

    /** Casser des blocs. Ceux que le joueur vient de poser ne comptent pas. */
    record Mine(Block block, int count) implements QuestObjective {
        private static final String ORES = "ores/";
        static final MapCodec<Mine> CODEC = counted(BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block"), Mine::block, Mine::new);

        /** « Minerai de fer » accepte aussi celui des abysses : les deux ont l'étiquette {@code c:ores/iron}. */
        public boolean accepts(BlockState mined) {
            return mined.is(block) || block.defaultBlockState().getTags()
                    .anyMatch(tag -> tag.location().getNamespace().equals("c") && tag.location().getPath().startsWith(ORES) && mined.is(tag));
        }

        @Override
        public Type type() {
            return Type.MINE;
        }

        @Override
        public String key() {
            return "mine/" + BuiltInRegistries.BLOCK.getKey(block);
        }

        @Override
        public Component description(String language) {
            return Component.translatable("cobblecopains.quest.objective.mine", block.getName());
        }
    }

    /** Récolter des plantes mûres. */
    record Harvest(Optional<Block> crop, int count) implements QuestObjective {
        static final MapCodec<Harvest> CODEC = counted(
                BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("crop"), Harvest::crop, Harvest::new);

        public boolean accepts(Block harvested) {
            return crop.isEmpty() || crop.get() == harvested;
        }

        @Override
        public Type type() {
            return Type.HARVEST;
        }

        @Override
        public String key() {
            return crop.map(block -> "harvest/" + BuiltInRegistries.BLOCK.getKey(block)).orElse("harvest");
        }

        @Override
        public Component description(String language) {
            return crop.map(block -> Component.translatable("cobblecopains.quest.objective.harvest", block.getName()))
                    .orElseGet(() -> Component.translatable("cobblecopains.quest.objective.harvest_any"));
        }
    }

    /** Pêcher des poissons, ou des Pokémon avec une Poké Canne. */
    record Fish(int count) implements QuestObjective {
        static final MapCodec<Fish> CODEC = ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1)
                .xmap(Fish::new, Fish::count);

        @Override
        public Type type() {
            return Type.FISH;
        }

        @Override
        public String key() {
            return "fish";
        }

        @Override
        public Component description(String language) {
            return Component.translatable("cobblecopains.quest.objective.fish");
        }
    }

    /**
     * Aller à un endroit.
     *
     * @param radius la distance à laquelle il est atteint, en blocs
     * @param name   ce que lit le joueur. Sans nom, il voit les coordonnées
     */
    record Reach(ResourceKey<Level> dimension, BlockPos pos, int radius, LocalizedText name) implements QuestObjective {
        public static final int DEFAULT_RADIUS = 5;
        static final MapCodec<Reach> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Level.RESOURCE_KEY_CODEC.optionalFieldOf("dimension", Level.OVERWORLD).forGetter(Reach::dimension),
                BlockPos.CODEC.fieldOf("pos").forGetter(Reach::pos),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("radius", DEFAULT_RADIUS).forGetter(Reach::radius),
                LocalizedText.CODEC.optionalFieldOf("name", LocalizedText.EMPTY).forGetter(Reach::name)
        ).apply(instance, Reach::new));

        @Override
        public Type type() {
            return Type.PLACE;
        }

        @Override
        public String key() {
            return "place/" + dimension.location() + "/" + pos.toShortString();
        }

        @Override
        public int count() {
            return 1;
        }

        @Override
        public Component description(String language) {
            return name.isBlank() ? Component.translatable("cobblecopains.quest.objective.place_pos",
                    pos.getX(), pos.getY(), pos.getZ(), dimensionName(dimension.location()))
                    : Component.translatable("cobblecopains.quest.objective.place", name.get(language));
        }

        @Override
        public boolean isReachedBy(ServerPlayer player) {
            return player.level().dimension() == dimension && pos.closerToCenterThan(player.position(), radius);
        }

        @Override
        public Stream<LocalizedText> texts() {
            return Stream.of(name);
        }

        @Override
        public Optional<QuestProblem> problem(MinecraftServer server) {
            return dimensionProblem(server, dimension.location());
        }
    }

    /** Aller dans un biome. */
    record Biome(ResourceLocation biome) implements QuestObjective {
        static final MapCodec<Biome> CODEC = ResourceLocation.CODEC.fieldOf("biome").xmap(Biome::new, Biome::biome);

        @Override
        public Type type() {
            return Type.BIOME;
        }

        @Override
        public String key() {
            return "biome/" + biome;
        }

        @Override
        public int count() {
            return 1;
        }

        @Override
        public Component description(String language) {
            return Component.translatable("cobblecopains.quest.objective.biome", biomeName(biome));
        }

        @Override
        public boolean isReachedBy(ServerPlayer player) {
            return player.level().getBiome(player.blockPosition()).is(biome);
        }

        @Override
        public Optional<QuestProblem> problem(MinecraftServer server) {
            return server.registryAccess().registryOrThrow(Registries.BIOME).containsKey(biome) ? Optional.empty()
                    : Optional.of(new QuestProblem("unknown_biome", biome.toString()));
        }
    }

    /** Aller dans une dimension. */
    record Dimension(ResourceLocation dimension) implements QuestObjective {
        static final MapCodec<Dimension> CODEC = ResourceLocation.CODEC.fieldOf("dimension").xmap(Dimension::new, Dimension::dimension);

        @Override
        public Type type() {
            return Type.DIMENSION;
        }

        @Override
        public String key() {
            return "dimension/" + dimension;
        }

        @Override
        public int count() {
            return 1;
        }

        @Override
        public Component description(String language) {
            return Component.translatable("cobblecopains.quest.objective.dimension", dimensionName(dimension));
        }

        @Override
        public boolean isReachedBy(ServerPlayer player) {
            return player.level().dimension().location().equals(dimension);
        }

        @Override
        public Optional<QuestProblem> problem(MinecraftServer server) {
            return dimensionProblem(server, dimension);
        }
    }

    static Component biomeName(ResourceLocation biome) {
        return Component.translatableWithFallback(Util.makeDescriptionId("biome", biome), readable(biome));
    }

    /** Minecraft ne traduit pas le nom des dimensions : la traduction vient de nos fichiers de langue, sinon de l'identifiant. */
    static Component dimensionName(ResourceLocation dimension) {
        return Component.translatableWithFallback(Util.makeDescriptionId("dimension", dimension), readable(dimension));
    }

    private static String readable(ResourceLocation id) {
        String words = id.getPath().replace('_', ' ').replace('/', ' ');
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    private static Optional<QuestProblem> dimensionProblem(MinecraftServer server, ResourceLocation dimension) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension)) != null ? Optional.empty()
                : Optional.of(new QuestProblem("unknown_dimension", dimension.toString()));
    }

    /** Un objectif fait de ce qu'il faut viser et d'un nombre. */
    private static <A, T extends QuestObjective> MapCodec<T> counted(MapCodec<A> target, Function<T, A> getter, BiFunction<A, Integer, T> create) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                target.forGetter(getter),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(QuestObjective::count)
        ).apply(instance, create));
    }

    enum Type implements StringRepresentable {
        TALK("talk"),
        ITEM("item"),
        CAPTURE("capture"),
        EVOLVE("evolve"),
        SHOW("show"),
        BATTLE("battle"),
        DEFEAT("defeat"),
        MINE("mine"),
        HARVEST("harvest"),
        FISH("fish"),
        CRAFT("craft"),
        PLACE("place"),
        BIOME("biome"),
        DIMENSION("dimension");

        static final Codec<Type> CODEC = StringRepresentable.fromEnum(Type::values);

        private final String name;

        Type(String name) {
            this.name = name;
        }

        MapCodec<? extends QuestObjective> codec() {
            return switch (this) {
                case TALK -> Talk.CODEC;
                case ITEM -> Bring.CODEC;
                case CAPTURE -> Capture.CODEC;
                case EVOLVE -> Evolve.CODEC;
                case SHOW -> Show.CODEC;
                case BATTLE -> Battle.CODEC;
                case DEFEAT -> Defeat.CODEC;
                case MINE -> Mine.CODEC;
                case HARVEST -> Harvest.CODEC;
                case FISH -> Fish.CODEC;
                case CRAFT -> Craft.CODEC;
                case PLACE -> Reach.CODEC;
                case BIOME -> Biome.CODEC;
                case DIMENSION -> Dimension.CODEC;
            };
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}
