package fr.cobblecopains.npc;

import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.cobblemon.mod.common.entity.npc.NPCPlayerModelType;
import com.cobblemon.mod.common.entity.npc.NPCPlayerTexture;
import net.minecraft.util.PngInfo;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/** Le skin d'un PNJ : une image PNG de 64x64, comme pour un joueur. */
public final class NpcSkin {
    public static final int SIZE = 64;
    /** Une image de 64x64 sans compression fait 16 Ko. */
    public static final int MAX_BYTES = 32 * 1024;
    /** Pas de skin : le PNJ garde l'apparence de Cobblemon. */
    public static final byte[] NONE = new byte[0];

    private NpcSkin() {
    }

    /** Une image abîmée ferait planter les joueurs qui voient le PNJ : on la lit en entier avant de l'accepter. */
    public static boolean isValid(byte[] png) {
        if (png.length == 0 || png.length > MAX_BYTES) {
            return false;
        }
        try {
            // ImageIO accepte d'autres formats, mais le jeu ne sait lire que le PNG
            PngInfo info = PngInfo.fromBytes(png);
            return info.width() == SIZE && info.height() == SIZE && ImageIO.read(new ByteArrayInputStream(png)) != null;
        } catch (IOException | RuntimeException exception) {
            return false;
        }
    }

    /** Même effet que {@code NPCEntity.loadTexture}, sans passer par un fichier. */
    public static void apply(NPCEntity npc, byte[] png, boolean slim) {
        if (png.length == 0) {
            npc.unloadTexture();
            return;
        }
        NPCPlayerModelType model = slim ? NPCPlayerModelType.SLIM : NPCPlayerModelType.DEFAULT;
        npc.getAppliedAspects().remove("model-default");
        npc.getAppliedAspects().remove("model-slim");
        npc.getAppliedAspects().add(slim ? "model-slim" : "model-default");
        npc.getEntityData().set(NPCEntity.Companion.getNPC_PLAYER_TEXTURE(), new NPCPlayerTexture(png, model));
        npc.updateAspects();
    }
}
