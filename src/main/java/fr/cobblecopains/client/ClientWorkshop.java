package fr.cobblecopains.client;

import fr.cobblecopains.workshop.WorkshopPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

/** L'atelier, côté joueur : ouvre les écrans quand le serveur répond. */
public final class ClientWorkshop {
    /** Vrai quand on vient de placer un PNJ : on ferme l'atelier pour le voir. */
    private static boolean closeWhenDone;

    private ClientWorkshop() {
    }

    public static void open(WorkshopPayloads.Open payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (closeWhenDone) {
            closeWhenDone = false;
            minecraft.setScreen(null);
            payload.message().ifPresent(ClientWorkshop::showInGame);
            return;
        }
        WorkshopScreen workshop = new WorkshopScreen(payload);
        if (minecraft.screen instanceof FormScreen form && form.parent() instanceof WorkshopScreen before) {
            workshop.selectNew(before);
        }
        minecraft.setScreen(payload.edit().flatMap(workshop::npcForm).orElse(workshop));
    }

    public static void refused(WorkshopPayloads.Refused payload) {
        closeWhenDone = false;
        switch (Minecraft.getInstance().screen) {
            case FormScreen form -> form.refuse(payload.reason());
            case WorkshopScreen workshop -> workshop.refuse(payload.reason());
            case null, default -> showInGame(payload.reason());
        }
    }

    public static void skin(WorkshopPayloads.Skin payload) {
        if (Minecraft.getInstance().screen instanceof NpcFormScreen form) {
            form.receiveSkin(payload.id(), payload.png());
        }
    }

    static void place(ResourceLocation npc) {
        closeWhenDone = true;
        PacketDistributor.sendToServer(new WorkshopPayloads.PlaceNpc(npc));
    }

    static void saveAndPlace(WorkshopPayloads.SaveNpc payload) {
        closeWhenDone = true;
        PacketDistributor.sendToServer(payload);
    }

    /** La langue du jeu, comme {@code fr_fr}. */
    static String language() {
        return Minecraft.getInstance().getLanguageManager().getSelected();
    }

    static Component text(String key, Object... arguments) {
        return Component.translatable("cobblecopains.workshop." + key, arguments);
    }

    private static void showInGame(Component message) {
        if (Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.displayClientMessage(message, false);
        }
    }
}
