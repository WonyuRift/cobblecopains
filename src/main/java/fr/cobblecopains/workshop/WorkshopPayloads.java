package fr.cobblecopains.workshop;

import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.client.ClientWorkshop;
import fr.cobblecopains.npc.NpcProfile;
import fr.cobblecopains.npc.NpcSkin;
import fr.cobblecopains.quest.Quest;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.List;
import java.util.Optional;

/** Les messages de l'atelier entre le jeu et le serveur. */
public final class WorkshopPayloads {
    private static final StreamCodec<ByteBuf, byte[]> SKIN = ByteBufCodecs.byteArray(NpcSkin.MAX_BYTES);

    private WorkshopPayloads() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(Open.TYPE, Open.CODEC, (payload, context) -> ClientWorkshop.open(payload));
        registrar.playToClient(Refused.TYPE, Refused.CODEC, (payload, context) -> ClientWorkshop.refused(payload));
        registrar.playToClient(Skin.TYPE, Skin.CODEC, (payload, context) -> ClientWorkshop.skin(payload));

        registrar.playToServer(SaveNpc.TYPE, SaveNpc.CODEC, (payload, context) -> WorkshopService.saveNpc((ServerPlayer) context.player(), payload));
        registrar.playToServer(SaveQuest.TYPE, SaveQuest.CODEC, (payload, context) -> WorkshopService.saveQuest((ServerPlayer) context.player(), payload));
        registrar.playToServer(Delete.TYPE, Delete.CODEC, (payload, context) -> WorkshopService.delete((ServerPlayer) context.player(), payload));
        registrar.playToServer(PlaceNpc.TYPE, PlaceNpc.CODEC, (payload, context) -> WorkshopService.place((ServerPlayer) context.player(), payload.id()));
        registrar.playToServer(AskSkin.TYPE, AskSkin.CODEC, (payload, context) -> WorkshopService.sendSkin((ServerPlayer) context.player(), payload.id()));
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> named(String name) {
        return new CustomPacketPayload.Type<>(Cobblecopains.id("workshop/" + name));
    }

    /** @param profile vide pour un PNJ des fichiers du mod, qui ne se modifie pas en jeu */
    public record NpcEntry(ResourceLocation id, Component name, Optional<NpcProfile> profile, boolean hasSkin) {
        static final StreamCodec<RegistryFriendlyByteBuf, NpcEntry> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, NpcEntry::id,
                ComponentSerialization.STREAM_CODEC, NpcEntry::name,
                ByteBufCodecs.optional(NpcProfile.STREAM_CODEC), NpcEntry::profile,
                ByteBufCodecs.BOOL, NpcEntry::hasSkin,
                NpcEntry::new);
    }

    public record QuestEntry(ResourceLocation id, Quest quest, boolean editable) {
        static final StreamCodec<RegistryFriendlyByteBuf, QuestEntry> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, QuestEntry::id,
                Quest.STREAM_CODEC, QuestEntry::quest,
                ByteBufCodecs.BOOL, QuestEntry::editable,
                QuestEntry::new);
    }

    /**
     * Ouvre l'atelier, ou le met à jour après un changement.
     *
     * @param edit    le PNJ à modifier tout de suite
     * @param message ce qui vient d'être fait
     */
    public record Open(List<NpcEntry> npcs, List<QuestEntry> quests, Optional<ResourceLocation> edit,
                       Optional<Component> message) implements CustomPacketPayload {
        static final Type<Open> TYPE = named("open");
        static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.composite(
                NpcEntry.CODEC.apply(ByteBufCodecs.list()), Open::npcs,
                QuestEntry.CODEC.apply(ByteBufCodecs.list()), Open::quests,
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Open::edit,
                ByteBufCodecs.optional(ComponentSerialization.STREAM_CODEC), Open::message,
                Open::new);

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    /** Une demande refusée. Le formulaire reste ouvert pour corriger. */
    public record Refused(Component reason) implements CustomPacketPayload {
        static final Type<Refused> TYPE = named("refused");
        static final StreamCodec<RegistryFriendlyByteBuf, Refused> CODEC =
                ComponentSerialization.STREAM_CODEC.map(Refused::new, Refused::reason);

        @Override
        public Type<Refused> type() {
            return TYPE;
        }
    }

    public record Skin(ResourceLocation id, byte[] png) implements CustomPacketPayload {
        static final Type<Skin> TYPE = named("skin");
        static final StreamCodec<ByteBuf, Skin> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Skin::id, SKIN, Skin::png, Skin::new);

        @Override
        public Type<Skin> type() {
            return TYPE;
        }
    }

    /**
     * @param id   vide pour un nouveau PNJ
     * @param skin vide pour garder le skin actuel, {@link NpcSkin#NONE} pour le retirer
     */
    public record SaveNpc(Optional<ResourceLocation> id, NpcProfile profile, Optional<byte[]> skin,
                          boolean place) implements CustomPacketPayload {
        static final Type<SaveNpc> TYPE = named("save_npc");
        static final StreamCodec<RegistryFriendlyByteBuf, SaveNpc> CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), SaveNpc::id,
                NpcProfile.STREAM_CODEC, SaveNpc::profile,
                ByteBufCodecs.optional(SKIN), SaveNpc::skin,
                ByteBufCodecs.BOOL, SaveNpc::place,
                SaveNpc::new);

        @Override
        public Type<SaveNpc> type() {
            return TYPE;
        }
    }

    /** @param id vide pour une nouvelle quête */
    public record SaveQuest(Optional<ResourceLocation> id, Quest quest) implements CustomPacketPayload {
        static final Type<SaveQuest> TYPE = named("save_quest");
        static final StreamCodec<RegistryFriendlyByteBuf, SaveQuest> CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), SaveQuest::id,
                Quest.STREAM_CODEC, SaveQuest::quest,
                SaveQuest::new);

        @Override
        public Type<SaveQuest> type() {
            return TYPE;
        }
    }

    /** @param npc vrai pour un PNJ, faux pour une quête */
    public record Delete(boolean npc, ResourceLocation id) implements CustomPacketPayload {
        static final Type<Delete> TYPE = named("delete");
        static final StreamCodec<ByteBuf, Delete> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Delete::npc, ResourceLocation.STREAM_CODEC, Delete::id, Delete::new);

        @Override
        public Type<Delete> type() {
            return TYPE;
        }
    }

    public record PlaceNpc(ResourceLocation id) implements CustomPacketPayload {
        static final Type<PlaceNpc> TYPE = named("place_npc");
        static final StreamCodec<ByteBuf, PlaceNpc> CODEC = ResourceLocation.STREAM_CODEC.map(PlaceNpc::new, PlaceNpc::id);

        @Override
        public Type<PlaceNpc> type() {
            return TYPE;
        }
    }

    public record AskSkin(ResourceLocation id) implements CustomPacketPayload {
        static final Type<AskSkin> TYPE = named("ask_skin");
        static final StreamCodec<ByteBuf, AskSkin> CODEC = ResourceLocation.STREAM_CODEC.map(AskSkin::new, AskSkin::id);

        @Override
        public Type<AskSkin> type() {
            return TYPE;
        }
    }
}
