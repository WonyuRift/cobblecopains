package fr.cobblecopains.quest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.stream.Collectors;

/** {@code /groupe} (ou {@code /group}) : jouer des quêtes à plusieurs. Le journal utilise les mêmes commandes. */
public final class GroupCommand {
    private static final String PLAYER = "player";

    private GroupCommand() {
    }

    private interface Action {
        boolean run(QuestGroups groups, ServerPlayer player) throws CommandSyntaxException;
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(build("groupe"));
        dispatcher.register(build("group"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
        return Commands.literal(name)
                .executes(context -> run(context, GroupCommand::list))
                .then(Commands.literal("invite").then(Commands.argument(PLAYER, EntityArgument.player())
                        .executes(context -> run(context, (groups, player) -> groups.invite(player, EntityArgument.getPlayer(context, PLAYER))))))
                .then(Commands.literal("accept").executes(context -> run(context, QuestGroups::accept)))
                .then(Commands.literal("decline").executes(context -> run(context, QuestGroups::decline)))
                .then(Commands.literal("leave").executes(context -> run(context, QuestGroups::leave)))
                // Un texte et pas un joueur : on doit pouvoir retirer quelqu'un qui n'est pas connecté
                .then(Commands.literal("kick").then(Commands.argument(PLAYER, StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(members(context.getSource().getPlayerOrException()), builder))
                        .executes(context -> run(context, (groups, player) -> groups.kick(player, StringArgumentType.getString(context, PLAYER))))));
    }

    private static int run(CommandContext<CommandSourceStack> context, Action action) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        return action.run(QuestGroups.get(player.server), player) ? 1 : 0;
    }

    private static boolean list(QuestGroups groups, ServerPlayer player) {
        List<String> members = members(player);
        player.sendSystemMessage(members.isEmpty() ? Component.translatable("cobblecopains.group.none")
                : Component.translatable("cobblecopains.group.members", members.stream().collect(Collectors.joining(", "))));
        return !members.isEmpty();
    }

    private static List<String> members(ServerPlayer player) {
        return QuestGroups.get(player.server).of(player.getUUID()).stream().map(QuestGroups.Member::name).toList();
    }
}
