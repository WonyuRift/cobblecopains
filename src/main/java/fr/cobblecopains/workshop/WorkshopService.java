package fr.cobblecopains.workshop;

import com.cobblemon.mod.common.api.npc.NPCClass;
import com.cobblemon.mod.common.api.npc.NPCClasses;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.npc.NpcNames;
import fr.cobblecopains.npc.NpcProfile;
import fr.cobblecopains.npc.NpcProfiles;
import fr.cobblecopains.npc.NpcSkin;
import fr.cobblecopains.npc.QuestNpcInteraction;
import fr.cobblecopains.quest.Quest;
import fr.cobblecopains.quest.QuestManager;
import fr.cobblecopains.quest.QuestObjective;
import fr.cobblecopains.quest.QuestTexts;
import fr.cobblecopains.text.LocalizedText;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * L'atelier, côté serveur : crée, modifie et supprime des PNJ et des quêtes. Tout est vérifié ici, car le jeu d'un
 * joueur peut envoyer n'importe quoi.
 */
public final class WorkshopService {
    /** Ce que les formulaires peuvent afficher. */
    public static final int MAX_OBJECTIVES = 6;
    public static final int MAX_REWARDS = 6;
    public static final int MAX_REQUIRES = 3;
    public static final int MAX_TITLE_LENGTH = 50;

    private WorkshopService() {
    }

    /** Une demande impossible, avec la raison à montrer au joueur. */
    private static final class RefusedException extends Exception {
        private final Component reason;

        private RefusedException(String key, Object... arguments) {
            super(key);
            reason = Component.translatable("cobblecopains.workshop.error." + key, arguments);
        }
    }

    @FunctionalInterface
    private interface Action {
        /** @return ce qui a été fait, à montrer au joueur */
        Component run(MinecraftServer server) throws RefusedException, IOException;
    }

    public static boolean isAllowed(ServerPlayer player) {
        return player.hasPermissions(Commands.LEVEL_GAMEMASTERS);
    }

    public static void open(ServerPlayer player) {
        send(player, Optional.empty(), Optional.empty());
    }

    public static void edit(ServerPlayer player, ResourceLocation npc) {
        send(player, Optional.of(npc), Optional.empty());
    }

    static void saveNpc(ServerPlayer player, WorkshopPayloads.SaveNpc request) {
        handle(player, server -> {
            NpcProfile profile = request.profile();
            checkNpc(profile);
            NpcProfiles.Entry current = request.id().map(NpcProfiles::get).orElse(null);
            if (request.id().isPresent() && current == null) {
                throw new RefusedException("npc_gone");
            }
            byte[] skin = request.skin().orElse(current != null ? current.skin() : NpcSkin.NONE);
            if (skin.length > 0 && !NpcSkin.isValid(skin)) {
                throw new RefusedException("skin_invalid");
            }
            ResourceLocation id = request.id().orElseGet(() -> NpcProfiles.newId(server, profile.name()));
            NpcProfiles.save(server, id, profile, skin);
            if (request.place()) {
                NpcProfiles.place(player, id);
            }
            return saved(request.place() ? "npc_placed" : "npc_saved", Component.literal(profile.name()),
                    profile.greeting().isHalfTranslated());
        });
    }

    static void saveQuest(ServerPlayer player, WorkshopPayloads.SaveQuest request) {
        handle(player, server -> {
            Quest quest = request.quest();
            ResourceLocation current = request.id().orElse(null);
            if (current != null && !QuestManager.isFromWorld(current)) {
                throw new RefusedException("quest_gone");
            }
            checkQuest(player, current, quest);
            Quest.Texts texts = quest.texts().orElseThrow();
            ResourceLocation id = current != null ? current
                    : QuestManager.newId(server, texts.title().get("fr"));
            QuestManager.save(server, id, quest);
            return saved("quest_saved", texts.title().forPlayer(player), texts(quest).anyMatch(LocalizedText::isHalfTranslated));
        });
    }

    static void delete(ServerPlayer player, WorkshopPayloads.Delete request) {
        ResourceLocation id = request.id();
        handle(player, server -> {
            // Supprimer un élément encore utilisé bloquerait des quêtes sans que personne ne le voie
            for (var entry : QuestManager.all().entrySet()) {
                boolean used = request.npc() ? uses(entry.getValue(), id) : entry.getValue().requires().contains(id);
                if (used) {
                    throw new RefusedException(request.npc() ? "npc_used" : "quest_used", QuestTexts.title(player, entry.getKey()));
                }
            }
            if (request.npc()) {
                if (NpcProfiles.get(id) == null) {
                    throw new RefusedException("npc_gone");
                }
                Component name = NpcNames.of(id);
                NpcProfiles.delete(server, id);
                return Component.translatable("cobblecopains.workshop.deleted", name);
            }
            if (!QuestManager.isFromWorld(id)) {
                throw new RefusedException("quest_gone");
            }
            Component title = QuestTexts.title(player, id);
            QuestManager.delete(server, id);
            return Component.translatable("cobblecopains.workshop.deleted", title);
        });
    }

    static void place(ServerPlayer player, ResourceLocation id) {
        handle(player, server -> {
            if (!NpcProfiles.place(player, id)) {
                throw new RefusedException("npc_gone");
            }
            return Component.translatable("cobblecopains.workshop.npc_placed", NpcNames.of(id));
        });
    }

    static void sendSkin(ServerPlayer player, ResourceLocation id) {
        NpcProfiles.Entry entry = NpcProfiles.get(id);
        if (isAllowed(player) && entry != null) {
            PacketDistributor.sendToPlayer(player, new WorkshopPayloads.Skin(id, entry.skin()));
        }
    }

    private static void handle(ServerPlayer player, Action action) {
        if (!isAllowed(player)) {
            return;
        }
        CustomPacketPayload refusal;
        try {
            Component done = action.run(player.server);
            send(player, Optional.empty(), Optional.of(done));
            return;
        } catch (RefusedException exception) {
            refusal = new WorkshopPayloads.Refused(exception.reason);
        } catch (IOException exception) {
            Cobblecopains.LOGGER.error("Enregistrement impossible dans le dossier du monde", exception);
            refusal = new WorkshopPayloads.Refused(Component.translatable("cobblecopains.workshop.error.write"));
        }
        PacketDistributor.sendToPlayer(player, refusal);
    }

    private static void send(ServerPlayer player, Optional<ResourceLocation> edit, Optional<Component> message) {
        List<WorkshopPayloads.NpcEntry> npcs = new ArrayList<>();
        NpcProfiles.all().forEach((id, entry) -> npcs.add(new WorkshopPayloads.NpcEntry(id,
                Component.literal(entry.profile().name()), Optional.of(entry.profile()), entry.skin().length > 0)));
        NPCClasses.getClasses().stream().filter(WorkshopService::givesQuests).map(NPCClass::getId).sorted(Comparator.naturalOrder())
                .forEach(id -> npcs.add(new WorkshopPayloads.NpcEntry(id, NpcNames.of(id), Optional.empty(), false)));

        List<WorkshopPayloads.QuestEntry> quests = new ArrayList<>();
        QuestManager.all().forEach((id, quest) -> quests.add(new WorkshopPayloads.QuestEntry(id, quest,
                QuestManager.isFromWorld(id) && fitsForm(quest))));
        // D'abord celles qu'on peut modifier
        quests.sort(Comparator.comparing(WorkshopPayloads.QuestEntry::editable).reversed());
        PacketDistributor.sendToPlayer(player, new WorkshopPayloads.Open(npcs, quests, edit, message));
    }

    private static boolean givesQuests(NPCClass npc) {
        return npc.getId().getNamespace().equals(Cobblecopains.MOD_ID) && !npc.getId().equals(NpcProfiles.BASE)
                && npc.getInteraction() instanceof QuestNpcInteraction && NpcProfiles.get(npc.getId()) == null;
    }

    /** Faux pour un fichier écrit à la main que le formulaire ne pourrait pas montrer en entier. */
    private static boolean fitsForm(Quest quest) {
        return quest.texts().isPresent() && quest.objectives().size() <= MAX_OBJECTIVES
                && quest.rewards().size() <= MAX_REWARDS && quest.requires().size() <= MAX_REQUIRES;
    }

    private static void checkNpc(NpcProfile profile) throws RefusedException {
        if (profile.name().isBlank()) {
            throw new RefusedException("npc_name");
        }
        for (NpcProfile.Member member : profile.team()) {
            checkSpecies(member.species());
            if (member.level() < 1 || member.level() > 100) {
                throw new RefusedException("level");
            }
        }
    }

    private static void checkQuest(ServerPlayer player, @Nullable ResourceLocation id, Quest quest) throws RefusedException {
        Quest.Texts texts = quest.texts().orElseThrow(() -> new RefusedException("quest_title"));
        if (texts.title().isBlank()) {
            throw new RefusedException("quest_title");
        }
        if (texts(quest).anyMatch(text -> Math.max(text.fr().length(), text.en().length()) > LocalizedText.MAX_LENGTH)) {
            throw new RefusedException("too_long");
        }
        if (!NpcNames.exists(quest.npc())) {
            throw new RefusedException("quest_npc");
        }
        if (quest.objectives().isEmpty()) {
            throw new RefusedException("no_objective");
        }
        if (quest.hasSameObjectiveTwice()) {
            throw new RefusedException("same_objective");
        }
        if (texts.offer().isBlank()) {
            throw new RefusedException("quest_offer");
        }
        if (!fitsForm(quest)) {
            throw new RefusedException("too_big");
        }
        for (QuestObjective objective : quest.objectives()) {
            if (objective instanceof QuestObjective.Talk talk && !NpcNames.exists(talk.npc())) {
                throw new RefusedException("unknown_npc", talk.npc().toString());
            }
            if (objective instanceof QuestObjective.Capture capture && capture.species().isPresent()) {
                checkSpecies(capture.species().get());
            }
        }
        for (ResourceLocation required : quest.requires()) {
            if (QuestManager.get(required) == null) {
                throw new RefusedException("unknown_quest", required.toString());
            }
            // Deux quêtes qui s'attendent l'une l'autre ne pourraient jamais commencer
            if (id != null && needs(required, id, new HashSet<>())) {
                throw new RefusedException("loop", QuestTexts.title(player, required));
            }
        }
    }

    private static void checkSpecies(ResourceLocation species) throws RefusedException {
        if (PokemonSpecies.getByIdentifier(species) == null) {
            throw new RefusedException("unknown_species", species.toString());
        }
    }

    /** Vrai s'il faut avoir terminé {@code wanted}, même indirectement, pour faire {@code quest}. */
    private static boolean needs(ResourceLocation quest, ResourceLocation wanted, Set<ResourceLocation> seen) {
        if (quest.equals(wanted)) {
            return true;
        }
        Quest found = QuestManager.get(quest);
        return found != null && seen.add(quest) && found.requires().stream().anyMatch(required -> needs(required, wanted, seen));
    }

    private static boolean uses(Quest quest, ResourceLocation npc) {
        return quest.npc().equals(npc) || quest.objectives().stream()
                .anyMatch(objective -> objective instanceof QuestObjective.Talk talk && talk.npc().equals(npc));
    }

    private static Stream<LocalizedText> texts(Quest quest) {
        Quest.Texts texts = quest.texts().orElseThrow();
        return Stream.concat(Stream.of(texts.title(), texts.offer(), texts.progress(), texts.done()), quest.objectives().stream()
                .map(objective -> objective instanceof QuestObjective.Talk talk ? talk.reply() : LocalizedText.EMPTY));
    }

    private static Component saved(String key, Component name, boolean halfTranslated) {
        Component done = Component.translatable("cobblecopains.workshop." + key, name);
        return halfTranslated ? Component.empty().append(done).append(" ")
                .append(Component.translatable("cobblecopains.workshop.half_translated")) : done;
    }
}
