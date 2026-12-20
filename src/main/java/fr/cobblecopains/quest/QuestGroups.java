package fr.cobblecopains.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.cobblecopains.Cobblecopains;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Les groupes de joueurs, pour faire des quêtes à plusieurs. Ils sont enregistrés dans le monde. */
public final class QuestGroups extends SavedData {
    private static final String FILE = Cobblecopains.MOD_ID + "_groups";
    private static final String GROUPS = "groups";
    private static final long INVITATION_MILLIS = 120_000L;

    public record Member(UUID id, String name) {
        private static final Codec<Member> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Member::id),
                Codec.STRING.fieldOf("name").forGetter(Member::name)
        ).apply(instance, Member::new));

        private static Member of(ServerPlayer player) {
            return new Member(player.getUUID(), player.getGameProfile().getName());
        }
    }

    private record Invitation(Member from, long expiresAt) {
    }

    private static final Codec<List<List<Member>>> CODEC = Member.CODEC.listOf().listOf();

    /** Le premier membre d'un groupe en est le chef. */
    private final List<List<Member>> groups = new ArrayList<>();
    private final Map<UUID, Invitation> invitations = new HashMap<>();

    public static QuestGroups get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(QuestGroups::new, QuestGroups::load), FILE);
    }

    private static QuestGroups load(CompoundTag tag, HolderLookup.Provider registries) {
        QuestGroups loaded = new QuestGroups();
        CODEC.parse(NbtOps.INSTANCE, tag.get(GROUPS))
                .ifSuccess(groups -> groups.forEach(group -> loaded.groups.add(new ArrayList<>(group))))
                .ifError(error -> Cobblecopains.LOGGER.error("Groupes illisibles : {}", error.message()));
        return loaded;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(GROUPS, CODEC.encodeStart(NbtOps.INSTANCE, groups).getOrThrow());
        return tag;
    }

    /** Les membres du groupe de ce joueur, le chef en premier. Vide s'il est seul. */
    public List<Member> of(UUID player) {
        return groups.stream().filter(group -> group.stream().anyMatch(member -> member.id().equals(player)))
                .findFirst().map(List::copyOf).orElse(List.of());
    }

    /** Ce joueur, puis les membres connectés de son groupe. */
    static List<ServerPlayer> online(ServerPlayer player) {
        List<ServerPlayer> online = new ArrayList<>(List.of(player));
        for (Member member : get(player.server).of(player.getUUID())) {
            ServerPlayer found = player.server.getPlayerList().getPlayer(member.id());
            if (found != null && found != player) {
                online.add(found);
            }
        }
        return online;
    }

    /** Le nom de celui qui invite ce joueur. */
    public Optional<String> invitationOf(ServerPlayer player) {
        return Optional.ofNullable(invitations.get(player.getUUID()))
                .filter(invitation -> invitation.expiresAt() > Util.getMillis()).map(invitation -> invitation.from().name());
    }

    public boolean invite(ServerPlayer player, ServerPlayer invited) {
        List<Member> group = of(player.getUUID());
        if (player == invited) {
            return refuse(player, "invite_self");
        }
        if (!group.isEmpty() && !isLeader(group, player)) {
            return refuse(player, "not_leader");
        }
        if (group.size() >= Quest.MAX_GROUP) {
            return refuse(player, "full", Quest.MAX_GROUP);
        }
        if (!of(invited.getUUID()).isEmpty()) {
            return refuse(player, "already_grouped", invited.getDisplayName());
        }
        invitations.put(invited.getUUID(), new Invitation(Member.of(player), Util.getMillis() + INVITATION_MILLIS));
        player.sendSystemMessage(message("invited", invited.getDisplayName()));
        invited.sendSystemMessage(message("invitation", player.getDisplayName()).append(" ")
                .append(answer("accept", ChatFormatting.GREEN)).append(" ").append(answer("decline", ChatFormatting.RED)));
        return true;
    }

    public boolean accept(ServerPlayer player) {
        Optional<String> from = invitationOf(player);
        Invitation invitation = invitations.remove(player.getUUID());
        if (from.isEmpty()) {
            return refuse(player, "no_invitation");
        }
        if (!of(player.getUUID()).isEmpty()) {
            return refuse(player, "leave_first");
        }
        List<Member> group = groups.stream().filter(found -> found.contains(invitation.from())).findFirst().orElse(null);
        if (group != null && group.size() >= Quest.MAX_GROUP) {
            return refuse(player, "full", Quest.MAX_GROUP);
        }
        if (group == null) {
            group = new ArrayList<>(List.of(invitation.from()));
            groups.add(group);
        }
        group.add(Member.of(player));
        setDirty();
        tell(player.server, group, message("joined", player.getDisplayName()).withStyle(ChatFormatting.GREEN));
        QuestService.joinGroup(player);
        return true;
    }

    public boolean decline(ServerPlayer player) {
        Invitation invitation = invitations.remove(player.getUUID());
        if (invitation == null) {
            return refuse(player, "no_invitation");
        }
        tell(player.server, List.of(invitation.from()), message("declined", player.getDisplayName()));
        return true;
    }

    public boolean leave(ServerPlayer player) {
        List<Member> before = of(player.getUUID());
        if (before.isEmpty()) {
            return refuse(player, "none");
        }
        remove(player.server, player.getUUID());
        tell(player.server, before, message("left", player.getDisplayName()));
        return true;
    }

    public boolean kick(ServerPlayer leader, String name) {
        List<Member> before = of(leader.getUUID());
        if (before.isEmpty() || !isLeader(before, leader)) {
            return refuse(leader, "not_leader");
        }
        Optional<Member> kicked = before.stream().filter(member -> member.name().equalsIgnoreCase(name)).findFirst();
        if (kicked.isEmpty() || kicked.get().id().equals(leader.getUUID())) {
            return refuse(leader, "not_member", name);
        }
        remove(leader.server, kicked.get().id());
        tell(leader.server, before, message("kicked", kicked.get().name()));
        return true;
    }

    private void remove(MinecraftServer server, UUID player) {
        for (List<Member> group : groups) {
            if (group.removeIf(member -> member.id().equals(player))) {
                setDirty();
                if (group.size() == 1) {
                    tell(server, group, message("ended"));
                }
            }
        }
        groups.removeIf(group -> group.size() <= 1);
    }

    private static boolean isLeader(List<Member> group, ServerPlayer player) {
        return group.getFirst().id().equals(player.getUUID());
    }

    private static void tell(MinecraftServer server, List<Member> members, Component message) {
        for (Member member : members) {
            ServerPlayer online = server.getPlayerList().getPlayer(member.id());
            if (online != null) {
                online.sendSystemMessage(message);
            }
        }
    }

    private static boolean refuse(ServerPlayer player, String key, Object... arguments) {
        player.sendSystemMessage(message(key, arguments).withStyle(ChatFormatting.RED));
        return false;
    }

    private static MutableComponent message(String key, Object... arguments) {
        return Component.translatable("cobblecopains.group." + key, arguments);
    }

    private static Component answer(String action, ChatFormatting color) {
        return message("button." + action).withStyle(style -> style.withColor(color).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/groupe " + action)));
    }
}
