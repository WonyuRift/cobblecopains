package fr.cobblecopains.npc;

import com.cobblemon.mod.common.api.npc.NPCClass;
import com.cobblemon.mod.common.api.npc.NPCClasses;
import com.cobblemon.mod.common.api.npc.configuration.NPCBattleConfiguration;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.storage.party.NPCPartyStore;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.workshop.WorldFiles;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.entity.EntityTypeTest;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Les PNJ créés en jeu. Un même PNJ peut être placé à plusieurs endroits : chaque exemplaire retient son identifiant
 * ({@link QuestNpcInteraction}) et se met à jour quand le PNJ est modifié.
 */
public final class NpcProfiles {
    /** Le PNJ Cobblemon qui sert de base à tous les autres. */
    public static final ResourceLocation BASE = Cobblecopains.id("custom");

    private static final WorldFiles<NpcProfile> FILES = new WorldFiles<>("npcs", NpcProfile.CODEC);
    private static final Map<ResourceLocation, Entry> ENTRIES = new TreeMap<>();

    /** @param version change dès que le PNJ ou son skin change */
    public record Entry(NpcProfile profile, byte[] skin, int version) {
        private static Entry of(MinecraftServer server, NpcProfile profile, byte[] skin) {
            // Cette valeur est enregistrée avec le PNJ : elle doit rester la même après un redémarrage, donc elle vient du fichier
            JsonElement json = NpcProfile.CODEC.encodeStart(server.registryAccess().createSerializationContext(JsonOps.INSTANCE), profile).getOrThrow();
            return new Entry(profile, skin, 31 * json.hashCode() + Arrays.hashCode(skin));
        }
    }

    private NpcProfiles() {
    }

    public static Map<ResourceLocation, Entry> all() {
        return Collections.unmodifiableMap(ENTRIES);
    }

    @Nullable
    public static Entry get(ResourceLocation id) {
        return ENTRIES.get(id);
    }

    public static void load(MinecraftServer server) {
        ENTRIES.clear();
        FILES.load(server).forEach((id, profile) -> ENTRIES.put(id, Entry.of(server, profile, readSkin(server, id))));
        Cobblecopains.LOGGER.info("{} PNJ créés en jeu", ENTRIES.size());
        ENTRIES.keySet().forEach(id -> refreshAll(server, id));
    }

    public static void clear() {
        ENTRIES.clear();
    }

    public static ResourceLocation newId(MinecraftServer server, String name) {
        return FILES.newId(server, name, "pnj", id -> ENTRIES.containsKey(id) || NPCClasses.getByIdentifier(id) != null);
    }

    public static void save(MinecraftServer server, ResourceLocation id, NpcProfile profile, byte[] skin) throws IOException {
        Path skinFile = FILES.file(server, id, ".png");
        if (skin.length == 0) {
            Files.deleteIfExists(skinFile);
        } else {
            WorldFiles.write(skinFile, skin);
        }
        FILES.save(server, id, profile);
        ENTRIES.put(id, Entry.of(server, profile, skin));
        refreshAll(server, id);
    }

    /** Supprime le PNJ et tous ses exemplaires. Ceux qui sont loin disparaissent quand leur zone est chargée. */
    public static void delete(MinecraftServer server, ResourceLocation id) throws IOException {
        FILES.delete(server, id, ".json", ".png");
        ENTRIES.remove(id);
        placed(server, id).forEach(NPCEntity::discard);
    }

    public static boolean isDeleted(MinecraftServer server, ResourceLocation id) {
        return !ENTRIES.containsKey(id) && FILES.isDeleted(server, id);
    }

    /** L'identifiant utilisé par les quêtes. */
    public static ResourceLocation idOf(NPCEntity npc) {
        ResourceLocation profile = profileOf(npc);
        return profile != null ? profile : npc.getNpc().getId();
    }

    /** @return rien si le PNJ vient des fichiers du mod */
    @Nullable
    public static ResourceLocation profileOf(NPCEntity npc) {
        return npc.getInteraction() instanceof QuestNpcInteraction interaction ? interaction.profile() : null;
    }

    /** Place un exemplaire à l'endroit du joueur, tourné comme lui. */
    public static boolean place(ServerPlayer player, ResourceLocation id) {
        NPCClass base = NPCClasses.getByIdentifier(BASE);
        Entry entry = ENTRIES.get(id);
        if (base == null || entry == null) {
            return false;
        }
        NPCEntity npc = new NPCEntity(player.serverLevel());
        npc.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
        npc.setYHeadRot(player.getYRot());
        npc.setYBodyRot(player.getYRot());
        npc.setNpc(base);
        npc.initialize(1);
        apply(npc, id, entry);
        return player.serverLevel().addFreshEntity(npc);
    }

    /** Met à jour cet exemplaire si le PNJ a été modifié depuis. */
    public static void refresh(NPCEntity npc) {
        if (npc.getInteraction() instanceof QuestNpcInteraction interaction && interaction.profile() != null) {
            Entry entry = ENTRIES.get(interaction.profile());
            // Pendant un combat, changer l'équipe casserait le combat : ce sera fait au prochain clic
            if (entry != null && entry.version() != interaction.version() && !npc.isInBattle()) {
                apply(npc, interaction.profile(), entry);
            }
        }
    }

    private static void refreshAll(MinecraftServer server, ResourceLocation id) {
        placed(server, id).forEach(NpcProfiles::refresh);
    }

    private static List<NPCEntity> placed(MinecraftServer server, ResourceLocation id) {
        List<NPCEntity> found = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            found.addAll(level.getEntities(EntityTypeTest.forClass(NPCEntity.class), npc -> id.equals(profileOf(npc))));
        }
        return found;
    }

    private static void apply(NPCEntity npc, ResourceLocation id, Entry entry) {
        NpcProfile profile = entry.profile();
        npc.setCustomName(Component.literal(profile.name()));
        npc.setInteraction(QuestNpcInteraction.of(id, entry.version()));
        NpcSkin.apply(npc, profile.look().isEmpty() ? entry.skin() : NpcSkin.NONE, profile.slim());
        NpcLook.apply(npc, profile.look(), profile.size());
        equip(npc, profile);

        NPCBattleConfiguration battle = new NPCBattleConfiguration();
        battle.setCanChallenge(!profile.team().isEmpty());
        npc.setBattle(battle);
        npc.setParty(profile.team().isEmpty() ? null : party(npc, profile.team()));
    }

    /** Aussi utilisé par l'aperçu de l'atelier. */
    public static void equip(NPCEntity npc, NpcProfile profile) {
        npc.setLeftHanded(false);
        for (EquipmentSlot slot : NpcProfile.SLOTS) {
            npc.setItemSlot(slot, profile.equipment().getOrDefault(slot, ItemStack.EMPTY).copy());
            npc.setDropChance(slot, 0);
        }
    }

    private static NPCPartyStore party(NPCEntity npc, List<NpcProfile.Member> team) {
        NPCPartyStore party = new NPCPartyStore(npc);
        for (NpcProfile.Member member : team) {
            PokemonProperties properties = new PokemonProperties();
            properties.setSpecies(member.species().toString());
            properties.setLevel(member.level());
            party.add(properties.create());
        }
        return party;
    }

    private static byte[] readSkin(MinecraftServer server, ResourceLocation id) {
        Path file = FILES.file(server, id, ".png");
        if (!Files.exists(file)) {
            return NpcSkin.NONE;
        }
        try {
            byte[] png = Files.readAllBytes(file);
            if (NpcSkin.isValid(png)) {
                return png;
            }
            Cobblecopains.LOGGER.error("{} ignoré : il faut une image PNG de 64x64", file);
        } catch (IOException exception) {
            Cobblecopains.LOGGER.error("{} illisible", file, exception);
        }
        return NpcSkin.NONE;
    }
}
