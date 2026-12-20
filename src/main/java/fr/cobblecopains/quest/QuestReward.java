package fr.cobblecopains.quest;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.CobblemonItems;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;
import java.util.function.Function;

/** Ce que reçoit le joueur. Un objet s'écrit directement, les autres récompenses ont un champ {@code type}. */
public sealed interface QuestReward {
    int MAX_COMMAND_LENGTH = 200;

    Codec<QuestReward> CODEC = Codec.either(ItemStack.CODEC, Type.CODEC.<QuestReward>dispatch("type", QuestReward::type, Type::codec)).xmap(
            either -> either.map(Item::new, Function.identity()),
            reward -> reward instanceof Item item ? Either.left(item.stack()) : Either.right(reward));

    Type type();

    void give(ServerPlayer player);

    /** Ce qui est montré au joueur dans son journal. Vide pour une récompense cachée. */
    Optional<Component> description();

    ItemStack icon();

    default Optional<QuestProblem> problem() {
        return Optional.empty();
    }

    record Item(ItemStack stack) implements QuestReward {
        @Override
        public Type type() {
            return Type.ITEM;
        }

        @Override
        public void give(ServerPlayer player) {
            player.getInventory().placeItemBackInInventory(stack.copy());
        }

        @Override
        public Optional<Component> description() {
            return Optional.of(Component.translatable("cobblecopains.quest.reward.item", stack.getHoverName(), stack.getCount()));
        }

        @Override
        public ItemStack icon() {
            return stack;
        }
    }

    /** Un Pokémon, qui rejoint l'équipe du joueur ou son PC. */
    record Pokemon(ResourceLocation species, int level, boolean shiny) implements QuestReward {
        static final MapCodec<Pokemon> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("species").forGetter(Pokemon::species),
                Codec.intRange(1, 100).optionalFieldOf("level", 5).forGetter(Pokemon::level),
                Codec.BOOL.optionalFieldOf("shiny", false).forGetter(Pokemon::shiny)
        ).apply(instance, Pokemon::new));

        private PokemonFilter asFilter() {
            return new PokemonFilter(Optional.of(species), Optional.empty(), shiny);
        }

        @Override
        public Type type() {
            return Type.POKEMON;
        }

        @Override
        public void give(ServerPlayer player) {
            PokemonProperties properties = new PokemonProperties();
            properties.setSpecies(species.toString());
            properties.setLevel(level);
            properties.setShiny(shiny);
            Cobblemon.INSTANCE.getStorage().getParty(player).add(properties.create(player));
        }

        @Override
        public Optional<Component> description() {
            return Optional.of(Component.translatable("cobblecopains.quest.reward.pokemon", asFilter().describe(), level));
        }

        @Override
        public ItemStack icon() {
            return new ItemStack(CobblemonItems.POKE_BALL);
        }

        @Override
        public Optional<QuestProblem> problem() {
            return asFilter().problem();
        }
    }

    /** De l'expérience pour le joueur, en points. */
    record Experience(int count) implements QuestReward {
        static final MapCodec<Experience> CODEC = ExtraCodecs.POSITIVE_INT.fieldOf("count").xmap(Experience::new, Experience::count);

        @Override
        public Type type() {
            return Type.EXPERIENCE;
        }

        @Override
        public void give(ServerPlayer player) {
            player.giveExperiencePoints(count);
        }

        @Override
        public Optional<Component> description() {
            return Optional.of(Component.translatable("cobblecopains.quest.reward.experience", count));
        }

        @Override
        public ItemStack icon() {
            return new ItemStack(Items.EXPERIENCE_BOTTLE);
        }
    }

    /**
     * Une commande lancée par le serveur, pour tout ce que le mod ne sait pas donner. {@code @s} est le joueur.
     * Elle a les droits d'un bloc de commande.
     */
    record Command(String command) implements QuestReward {
        static final MapCodec<Command> CODEC = Codec.string(1, MAX_COMMAND_LENGTH).fieldOf("command").xmap(Command::new, Command::command);

        @Override
        public Type type() {
            return Type.COMMAND;
        }

        @Override
        public void give(ServerPlayer player) {
            CommandSourceStack source = player.createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS).withSuppressedOutput();
            player.server.getCommands().performPrefixedCommand(source, command);
        }

        @Override
        public Optional<Component> description() {
            return Optional.empty();
        }

        @Override
        public ItemStack icon() {
            return ItemStack.EMPTY;
        }
    }

    enum Type implements StringRepresentable {
        ITEM("item"),
        POKEMON("pokemon"),
        EXPERIENCE("experience"),
        COMMAND("command");

        static final Codec<Type> CODEC = StringRepresentable.fromEnum(Type::values);

        private final String name;

        Type(String name) {
            this.name = name;
        }

        MapCodec<? extends QuestReward> codec() {
            return switch (this) {
                case ITEM -> ItemStack.CODEC.fieldOf("item").xmap(Item::new, Item::stack);
                case POKEMON -> Pokemon.CODEC;
                case EXPERIENCE -> Experience.CODEC;
                case COMMAND -> Command.CODEC;
            };
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}
