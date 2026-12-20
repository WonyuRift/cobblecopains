package fr.cobblecopains.quest;

import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.client.ClientJournal;
import fr.cobblecopains.npc.NpcNames;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce que le joueur voit de ses quêtes, dans son journal et sur le côté de l'écran. Le serveur l'envoie tout prêt, avec les
 * textes dans la langue du joueur : le jeu du joueur n'a que l'affichage à faire.
 */
public record Journal(List<Entry> active, List<Finished> finished, Optional<ResourceLocation> tracked, Group group) implements CustomPacketPayload {
    public static final Journal EMPTY = new Journal(List.of(), List.of(), Optional.empty(), new Group(List.of(), false, Optional.empty()));

    static final Type<Journal> TYPE = new Type<>(Cobblecopains.id("journal"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Journal> CODEC = StreamCodec.composite(
            Entry.CODEC.apply(ByteBufCodecs.list()), Journal::active,
            Finished.CODEC.apply(ByteBufCodecs.list()), Journal::finished,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Journal::tracked,
            Group.CODEC, Journal::group,
            Journal::new);

    /** Le temps restant change sans arrêt : le jeu du joueur le décompte, et on le corrige de temps en temps. */
    private static final int TIME_STEP = 10;
    private static final Map<UUID, Journal> LAST_SENT = new HashMap<>();

    /**
     * @param story       ce que le joueur a entendu en dernier
     * @param see         le PNJ à voir quand les objectifs sont remplis
     * @param secondsLeft une valeur négative si le temps n'est pas limité
     * @param shared      vrai si un groupe avance ensemble
     */
    public record Entry(ResourceLocation id, Component title, Component giver, Component story, List<Line> lines, Optional<Component> see,
                        boolean ready, int secondsLeft, boolean shared, List<Reward> rewards) {
        private static final StreamCodec<RegistryFriendlyByteBuf, List<Line>> LINES = Line.CODEC.apply(ByteBufCodecs.list());
        private static final StreamCodec<RegistryFriendlyByteBuf, List<Reward>> REWARDS = Reward.CODEC.apply(ByteBufCodecs.list());
        private static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.ofMember(Entry::write, Entry::read);

        private void write(RegistryFriendlyByteBuf buffer) {
            buffer.writeResourceLocation(id);
            ComponentSerialization.STREAM_CODEC.encode(buffer, title);
            ComponentSerialization.STREAM_CODEC.encode(buffer, giver);
            ComponentSerialization.STREAM_CODEC.encode(buffer, story);
            LINES.encode(buffer, lines);
            ComponentSerialization.OPTIONAL_STREAM_CODEC.encode(buffer, see);
            buffer.writeBoolean(ready);
            buffer.writeVarInt(secondsLeft);
            buffer.writeBoolean(shared);
            REWARDS.encode(buffer, rewards);
        }

        private static Entry read(RegistryFriendlyByteBuf buffer) {
            return new Entry(buffer.readResourceLocation(), ComponentSerialization.STREAM_CODEC.decode(buffer),
                    ComponentSerialization.STREAM_CODEC.decode(buffer), ComponentSerialization.STREAM_CODEC.decode(buffer),
                    LINES.decode(buffer), ComponentSerialization.OPTIONAL_STREAM_CODEC.decode(buffer), buffer.readBoolean(),
                    buffer.readVarInt(), buffer.readBoolean(), REWARDS.decode(buffer));
        }
    }

    /** Un objectif. */
    public record Line(Component text, int progress, int count) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Line> CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, Line::text,
                ByteBufCodecs.VAR_INT, Line::progress,
                ByteBufCodecs.VAR_INT, Line::count,
                Line::new);

        public boolean isDone() {
            return progress >= count;
        }
    }

    public record Reward(ItemStack icon, Component text) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Reward> CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, Reward::icon,
                ComponentSerialization.STREAM_CODEC, Reward::text,
                Reward::new);

        // ItemStack ne sait pas se comparer tout seul, et on n'envoie le journal que s'il a changé
        @Override
        public boolean equals(Object other) {
            return other instanceof Reward reward && ItemStack.matches(icon, reward.icon) && text.equals(reward.text);
        }

        @Override
        public int hashCode() {
            return text.hashCode();
        }
    }

    /** @param again quand la quête pourra être refaite */
    public record Finished(ResourceLocation id, Component title, Optional<Component> again) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Finished> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Finished::id,
                ComponentSerialization.STREAM_CODEC, Finished::title,
                ComponentSerialization.OPTIONAL_STREAM_CODEC, Finished::again,
                Finished::new);
    }

    /**
     * @param members    le chef en premier. Vide si le joueur est seul
     * @param leader     vrai si ce joueur est le chef
     * @param invitation le nom de celui qui l'invite
     */
    public record Group(List<Member> members, boolean leader, Optional<String> invitation) {
        private static final StreamCodec<ByteBuf, Group> CODEC = StreamCodec.composite(
                Member.CODEC.apply(ByteBufCodecs.list()), Group::members,
                ByteBufCodecs.BOOL, Group::leader,
                ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), Group::invitation,
                Group::new);
    }

    public record Member(String name, boolean online) {
        private static final StreamCodec<ByteBuf, Member> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Member::name,
                ByteBufCodecs.BOOL, Member::online,
                Member::new);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (payload, context) -> ClientJournal.receive(payload));
    }

    @Override
    public Type<Journal> type() {
        return TYPE;
    }

    /** Envoie le journal s'il a changé depuis la dernière fois. */
    static void update(ServerPlayer player) {
        Journal journal = of(player);
        Journal comparable = journal.withRoundedTimes();
        if (!comparable.equals(LAST_SENT.put(player.getUUID(), comparable))) {
            PacketDistributor.sendToPlayer(player, journal);
        }
    }

    static void forget(ServerPlayer player) {
        LAST_SENT.remove(player.getUUID());
    }

    static Journal of(ServerPlayer player) {
        QuestLog log = QuestService.log(player);
        List<Entry> active = new ArrayList<>();
        for (ResourceLocation id : log.active()) {
            Quest quest = QuestManager.get(id);
            if (quest != null) {
                active.add(entry(player, id, quest, log.get(id)));
            }
        }
        List<Finished> finished = new ArrayList<>();
        for (ResourceLocation id : log.completed()) {
            Quest quest = QuestManager.get(id);
            if (quest != null && !log.active().contains(id)) {
                finished.add(new Finished(id, QuestTexts.title(player, id), again(player, id, quest)));
            }
        }
        return new Journal(active, finished, log.tracked(), group(player));
    }

    private static Entry entry(ServerPlayer player, ResourceLocation id, Quest quest, QuestLog.Active state) {
        Quest.Step step = QuestService.step(player, id, quest);
        List<Line> lines = step.objectives().stream().map(objective -> new Line(objective.description(QuestTexts.language(player)),
                QuestService.progress(player, id, objective), objective.count())).toList();
        List<Reward> rewards = quest.rewards().stream().flatMap(reward -> reward.description().stream()
                .map(text -> new Reward(reward.icon(), text))).toList();
        return new Entry(id, QuestTexts.title(player, id), NpcNames.of(quest.npc()), QuestTexts.story(player, id), lines,
                quest.endNpc(step).map(NpcNames::of), QuestService.state(player, id, quest) == QuestService.State.READY,
                state.secondsLeft(), quest.rules().group() > 0, rewards);
    }

    private static Optional<Component> again(ServerPlayer player, ResourceLocation id, Quest quest) {
        return switch (QuestService.state(player, id, quest)) {
            case AVAILABLE -> Optional.of(Component.translatable("cobblecopains.journal.again", NpcNames.of(quest.npc())));
            case WAITING -> Optional.of(Component.translatable("cobblecopains.journal.again_" + quest.rules().repeat().getSerializedName()));
            default -> Optional.empty();
        };
    }

    private static Group group(ServerPlayer player) {
        QuestGroups groups = QuestGroups.get(player.server);
        List<QuestGroups.Member> members = groups.of(player.getUUID());
        return new Group(members.stream().map(member -> new Member(member.name(), player.server.getPlayerList().getPlayer(member.id()) != null)).toList(),
                !members.isEmpty() && members.getFirst().id().equals(player.getUUID()), groups.invitationOf(player));
    }

    private Journal withRoundedTimes() {
        return new Journal(active.stream().map(entry -> new Entry(entry.id, entry.title, entry.giver, entry.story, entry.lines, entry.see,
                entry.ready, entry.secondsLeft / TIME_STEP, entry.shared, entry.rewards)).toList(), finished, tracked, group);
    }
}
