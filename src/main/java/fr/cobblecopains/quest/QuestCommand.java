package fr.cobblecopains.quest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * {@code /quetes} (ou {@code /quests}) montre ses quêtes en cours. Le journal utilise {@code track}, {@code untrack} et
 * {@code abandon}. Les opérateurs ont aussi {@code start} pour commencer ou recommencer une quête, et {@code reset} pour l'oublier.
 */
public final class QuestCommand {
    private static final String QUEST = "quest";

    private QuestCommand() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(build("quetes"));
        dispatcher.register(build("quests"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
        return Commands.literal(name)
                .executes(QuestCommand::list)
                .then(Commands.literal("track").then(ownQuest().executes(QuestCommand::track)))
                .then(Commands.literal("untrack").executes(context ->
                        QuestService.track(context.getSource().getPlayerOrException(), Optional.empty()) ? 1 : 0))
                .then(Commands.literal("abandon").then(ownQuest().executes(QuestCommand::abandon)))
                .then(Commands.literal("start").requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(quest().executes(QuestCommand::start)))
                .then(Commands.literal("reset").requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(quest().executes(QuestCommand::reset)));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> quest() {
        return Commands.argument(QUEST, ResourceLocationArgument.id())
                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(QuestManager.all().keySet(), builder));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> ownQuest() {
        return Commands.argument(QUEST, ResourceLocationArgument.id()).suggests((context, builder) ->
                SharedSuggestionProvider.suggestResource(QuestService.log(context.getSource().getPlayerOrException()).active(), builder));
    }

    private static int track(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(context, QUEST);
        return QuestService.track(context.getSource().getPlayerOrException(), Optional.of(id)) ? 1 : notActive(context, id);
    }

    private static int abandon(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(context, QUEST);
        return QuestService.abandon(context.getSource().getPlayerOrException(), id) ? 1 : notActive(context, id);
    }

    private static int notActive(CommandContext<CommandSourceStack> context, ResourceLocation id) {
        context.getSource().sendFailure(Component.translatable("cobblecopains.quest.not_active", id.toString()));
        return 0;
    }

    private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        int shown = 0;
        for (ResourceLocation id : QuestService.log(player).active()) {
            Quest quest = QuestManager.get(id);
            if (quest != null) {
                player.sendSystemMessage(QuestTexts.title(player, id).withStyle(ChatFormatting.GOLD));
                QuestTexts.objectives(player, id, quest).forEach(player::sendSystemMessage);
                shown++;
            }
        }
        if (shown == 0) {
            player.sendSystemMessage(Component.translatable("cobblecopains.quest.none"));
        }
        return shown;
    }

    private static int start(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(context, QUEST);
        if (!QuestService.forceStart(context.getSource().getPlayerOrException(), id)) {
            return unknown(context, id);
        }
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(context, QUEST);
        // Pas de vérification : on doit pouvoir oublier une quête dont le fichier a été supprimé
        QuestService.reset(context.getSource().getPlayerOrException(), id);
        context.getSource().sendSuccess(() -> Component.translatable("cobblecopains.quest.reset", id.toString()), false);
        return 1;
    }

    private static int unknown(CommandContext<CommandSourceStack> context, ResourceLocation id) {
        context.getSource().sendFailure(Component.translatable("cobblecopains.quest.unknown", id.toString()));
        return 0;
    }
}
