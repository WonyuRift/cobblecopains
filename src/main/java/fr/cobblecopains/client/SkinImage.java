package fr.cobblecopains.client;

import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.blaze3d.platform.NativeImage;
import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.npc.NpcSkin;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.world.level.block.entity.SkullBlockEntity;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Un skin prêt à être envoyé au serveur, lu dans un fichier ou sur le compte d'un joueur. */
record SkinImage(byte[] png, boolean slim) {
    private static final int MAX_FILE_BYTES = 1024 * 1024;

    /** Un skin inutilisable, avec la raison à montrer. */
    static final class SkinException extends Exception {
        private final Component reason;

        private SkinException(String key, Object... arguments) {
            super(key);
            reason = ClientWorkshop.text("skin." + key, arguments);
        }

        Component reason() {
            return reason;
        }
    }

    static SkinImage read(Path file) throws SkinException {
        try (InputStream stream = Files.newInputStream(file)) {
            return read(stream.readNBytes(MAX_FILE_BYTES));
        } catch (IOException exception) {
            throw new SkinException("not_png");
        }
    }

    /** Réécrit l'image, pour enlever tout ce qui n'est pas le dessin. */
    static SkinImage read(byte[] bytes) throws SkinException {
        try (NativeImage image = NativeImage.read(bytes)) {
            boolean old = image.getHeight() == NpcSkin.SIZE / 2;
            if (image.getWidth() != NpcSkin.SIZE || image.getHeight() != NpcSkin.SIZE && !old) {
                throw new SkinException("wrong_size", image.getWidth(), image.getHeight());
            }
            try (NativeImage skin = old ? convertOldSkin(image) : image.mappedCopy(pixel -> pixel)) {
                // Avec des bras fins, cette colonne du bras droit n'est pas dessinée
                boolean slim = !old && isTransparent(skin, 54, 20) && isTransparent(skin, 55, 31);
                return new SkinImage(skin.asByteArray(), slim);
            }
        } catch (IOException exception) {
            throw new SkinException("not_png");
        }
    }

    /** Télécharge le skin d'un compte Minecraft. Si ça échoue, la cause est une {@link SkinException}. */
    static CompletableFuture<SkinImage> ofPlayer(String name) {
        if (name.isBlank() || !StringUtil.isValidPlayerName(name)) {
            return CompletableFuture.failedFuture(new SkinException("unknown_player", name));
        }
        return SkullBlockEntity.fetchGameProfile(name).thenApplyAsync(found -> {
            try {
                MinecraftProfileTexture skin = found
                        .map(profile -> Minecraft.getInstance().getMinecraftSessionService().getTextures(profile).skin())
                        .orElseThrow(() -> new SkinException("unknown_player", name));
                URLConnection connection = URI.create(skin.getUrl().replaceFirst("^http:", "https:")).toURL()
                        .openConnection(Minecraft.getInstance().getProxy());
                connection.setConnectTimeout(10_000);
                connection.setReadTimeout(10_000);
                try (InputStream stream = connection.getInputStream()) {
                    return new SkinImage(read(stream.readNBytes(MAX_FILE_BYTES)).png(), "slim".equals(skin.getMetadata("model")));
                }
            } catch (SkinException exception) {
                throw new CompletionException(exception);
            } catch (IOException | RuntimeException exception) {
                Cobblecopains.LOGGER.warn("Skin de {} impossible à télécharger", name, exception);
                throw new CompletionException(new SkinException("download"));
            }
        }, Util.ioPool());
    }

    private static boolean isTransparent(NativeImage image, int x, int y) {
        return image.getPixelRGBA(x, y) >>> 24 == 0;
    }

    /** Les skins d'avant 2014 font 64x32 : comme Minecraft, on recopie la jambe et le bras droits à gauche. */
    private static NativeImage convertOldSkin(NativeImage old) {
        NativeImage skin = new NativeImage(NpcSkin.SIZE, NpcSkin.SIZE, true);
        skin.copyFrom(old);
        skin.fillRect(0, 32, 64, 32, 0);
        skin.copyRect(4, 16, 16, 32, 4, 4, true, false);
        skin.copyRect(8, 16, 16, 32, 4, 4, true, false);
        skin.copyRect(0, 20, 24, 32, 4, 12, true, false);
        skin.copyRect(4, 20, 16, 32, 4, 12, true, false);
        skin.copyRect(8, 20, 8, 32, 4, 12, true, false);
        skin.copyRect(12, 20, 16, 32, 4, 12, true, false);
        skin.copyRect(44, 16, -8, 32, 4, 4, true, false);
        skin.copyRect(48, 16, -8, 32, 4, 4, true, false);
        skin.copyRect(40, 20, 0, 32, 4, 12, true, false);
        skin.copyRect(44, 20, -8, 32, 4, 12, true, false);
        skin.copyRect(48, 20, -16, 32, 4, 12, true, false);
        skin.copyRect(52, 20, -8, 32, 4, 12, true, false);
        // Leur chapeau est souvent rempli de noir au lieu d'être transparent
        if (!hasTransparentHat(skin)) {
            skin.fillRect(32, 0, 32, 16, 0);
        }
        return skin;
    }

    private static boolean hasTransparentHat(NativeImage skin) {
        for (int x = 32; x < 64; x++) {
            for (int y = 0; y < 16; y++) {
                if (skin.getPixelRGBA(x, y) >>> 24 < 128) {
                    return true;
                }
            }
        }
        return false;
    }
}
