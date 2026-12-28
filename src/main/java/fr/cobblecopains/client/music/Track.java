package fr.cobblecopains.client.music;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.cobblecopains.Cobblecopains;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Une musique qui tourne en boucle sans jamais s'arrêter, et qui peut commencer au milieu.
 * Avec des points de boucle, l'introduction ne se joue qu'une fois et le fondu de fin jamais :
 * la suite est préparée à l'avance, et un fondu très court cache la reprise.
 */
final class Track implements AudioStream {
    /** Les points de boucle, donnés par le pack de musiques. */
    private static final ResourceLocation LOOPS = Cobblecopains.id("music/loops.json");
    /** La durée de chaque fichier, apprise la première fois qu'on arrive au bout. */
    private static final Map<ResourceLocation, Double> LENGTHS = new ConcurrentHashMap<>();
    private static final double CROSSFADE = 0.12;
    /** On prépare la suite quand il reste moins que ça avant la fin de la boucle. */
    private static final double PREPARE = 20;

    private final ResourceLocation file;
    private final AudioFormat format;
    private final int frame;
    private final long loopStart;
    private final long loopEnd;
    private final long fade;
    private Source current;
    @Nullable
    private CompletableFuture<Source> upcoming;
    /** Les octets lus depuis le début du fichier. */
    private long read;
    private volatile boolean started;

    Track(ResourceLocation file, double from) throws IOException {
        this.file = file;
        double[] loop = loop(file);
        current = new Source(open(), 0);
        format = current.stream.getFormat();
        frame = format.getFrameSize();
        loopStart = bytes(loop[0]);
        loopEnd = loop[1] == Double.MAX_VALUE ? Long.MAX_VALUE : bytes(loop[1]);
        // Le fondu enchaîné prend la musique juste avant le début de la boucle : il ne peut pas être plus long que ce qui précède
        long wanted = bytes(loop[2] > 0 ? loop[2] : CROSSFADE);
        fade = Math.max(0, Math.min(Math.min(wanted, loopStart), (loopEnd - loopStart) / 4 / frame * frame));
        read = current.skip(bytes(wrap(file, from)));
        if (read < 0) {
            // Plus loin que la fin : maintenant qu'on connaît la durée, on revient dans la boucle
            LENGTHS.put(file, current.read / (double) bytes(1));
            current.close();
            current = new Source(open(), 0);
            read = current.skip(bytes(wrap(file, from)));
            read = Math.max(read, 0);
        }
    }

    /** Vrai dès que le joueur entend la musique. */
    boolean started() {
        return started;
    }

    /** Ramène un moment dans la musique, en secondes, à l'intérieur de la boucle. */
    static double wrap(ResourceLocation file, double seconds) {
        double[] loop = loop(file);
        double end = Math.min(loop[1], LENGTHS.getOrDefault(file, Double.MAX_VALUE));
        if (seconds < end || end == Double.MAX_VALUE || end <= loop[0]) {
            return seconds;
        }
        return loop[0] + (seconds - loop[0]) % (end - loop[0]);
    }

    /**
     * Le début et la fin de la boucle, en secondes. Le pack de musiques peut les donner dans
     * assets/cobblecopains/music/loops.json, par exemple { "music/battle/wild_1": { "start": 12.5, "end": 98 } }.
     * On peut y ajouter "fade", la durée du fondu enchaîné en secondes (0,12 s sinon).
     */
    private static double[] loop(ResourceLocation file) {
        String name = file.getPath().replaceFirst("^sounds/", "").replaceFirst("\\.ogg$", "");
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(LOOPS);
        if (resource.isPresent()) {
            try (Reader reader = resource.get().openAsReader()) {
                JsonElement json = JsonParser.parseReader(reader);
                if (json.isJsonObject() && json.getAsJsonObject().get(name) instanceof JsonObject points) {
                    double start = GsonHelper.getAsDouble(points, "start", 0);
                    double end = GsonHelper.getAsDouble(points, "end", Double.MAX_VALUE);
                    if (start >= 0 && end > start) {
                        return new double[]{start, end, GsonHelper.getAsDouble(points, "fade", 0)};
                    }
                }
            } catch (IOException | RuntimeException e) {
                Cobblecopains.LOGGER.warn("Points de boucle illisibles dans {}", LOOPS, e);
            }
        }
        return new double[]{0, Double.MAX_VALUE, 0};
    }

    private AudioStream open() throws IOException {
        return new JOrbisAudioStream(Minecraft.getInstance().getResourceManager().open(file));
    }

    private long bytes(double seconds) {
        return (long) (seconds * format.getSampleRate()) * frame;
    }

    @Override
    public AudioFormat getFormat() {
        return format;
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        int wanted = Math.max(frame, size / frame * frame);
        if (loopEnd == Long.MAX_VALUE) {
            ByteBuffer buffer = current.take(wanted);
            if (!buffer.hasRemaining()) {
                // Au bout du fichier : on repart au début de la boucle
                LENGTHS.put(file, read / (double) bytes(1));
                current.close();
                current = new Source(open(), 0);
                read = Math.max(0, current.skip(loopStart));
                buffer = current.take(wanted);
            }
            return count(buffer);
        }
        long fadeStart = loopEnd - fade;
        if (read > loopEnd - bytes(PREPARE) && upcoming == null) {
            // La suite se prépare à part, pour ne jamais faire attendre le son
            upcoming = CompletableFuture.supplyAsync(() -> {
                try {
                    Source next = new Source(open(), 0);
                    next.skip(loopStart - fade);
                    return next;
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }, Util.backgroundExecutor());
        }
        if (read < fadeStart) {
            ByteBuffer buffer = current.take((int) Math.min(wanted, fadeStart - read));
            if (buffer.hasRemaining()) {
                return count(buffer);
            }
        }
        // La fin de la boucle et le retour à son début se fondent l'un dans l'autre
        Source next = upcoming == null ? null : upcoming.join();
        if (next == null) {
            next = new Source(open(), 0);
            next.skip(loopStart - fade);
        }
        ByteBuffer mixed = mix(current.take((int) fade), next.take((int) fade));
        current.close();
        current = next;
        upcoming = null;
        // Le fondu se termine au début de la boucle : on y sera une fois ces octets joués
        read = loopStart - mixed.remaining();
        return count(mixed);
    }

    /** Mélange deux morceaux de même longueur, le premier s'efface pendant que le second arrive. */
    private ByteBuffer mix(ByteBuffer leaving, ByteBuffer coming) {
        int length = Math.min(leaving.remaining(), coming.remaining()) / frame * frame;
        ByteBuffer out = ByteBuffer.allocateDirect(Math.max(length, coming.remaining() / frame * frame)).order(ByteOrder.LITTLE_ENDIAN);
        leaving.order(ByteOrder.LITTLE_ENDIAN);
        coming.order(ByteOrder.LITTLE_ENDIAN);
        int samples = length / 2;
        int channels = Math.max(1, frame / 2);
        for (int i = 0; i < samples; i++) {
            float w = (float) (i / channels) / Math.max(1, samples / channels);
            float value = leaving.getShort(leaving.position() + 2 * i) * (1 - w) + coming.getShort(coming.position() + 2 * i) * w;
            out.putShort((short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(value))));
        }
        // Si la fin était plus courte que prévu, le reste du début passe tel quel
        for (int i = length; i + 1 < coming.remaining() / frame * frame; i += 2) {
            out.putShort(coming.getShort(coming.position() + i));
        }
        return out.flip();
    }

    private ByteBuffer count(ByteBuffer buffer) {
        read += buffer.remaining();
        if (buffer.hasRemaining()) {
            started = true;
        }
        return buffer;
    }

    @Override
    public void close() throws IOException {
        current.close();
        if (upcoming != null) {
            upcoming.thenAccept(Source::closeQuietly);
        }
    }

    /** Un décodeur, qui rend exactement le nombre d'octets demandé (sauf à la fin du fichier). */
    private static final class Source {
        private final AudioStream stream;
        private ByteBuffer left = ByteBuffer.allocate(0);
        private long read;

        Source(AudioStream stream, long read) {
            this.stream = stream;
            this.read = read;
        }

        /** Lit et jette jusqu'à cet octet. Rend la place atteinte, ou -1 si le fichier est plus court. */
        long skip(long target) throws IOException {
            while (read < target) {
                if (!left.hasRemaining()) {
                    left = stream.read((int) Math.min(Math.max(target - read, 4096), 1 << 16));
                    if (!left.hasRemaining()) {
                        return -1;
                    }
                }
                int n = (int) Math.min(left.remaining(), target - read);
                left.position(left.position() + n);
                read += n;
            }
            return read;
        }

        ByteBuffer take(int size) throws IOException {
            ByteBuffer out = ByteBuffer.allocateDirect(size).order(ByteOrder.LITTLE_ENDIAN);
            while (out.hasRemaining()) {
                if (!left.hasRemaining()) {
                    left = stream.read(Math.max(out.remaining(), 4096));
                    if (!left.hasRemaining()) {
                        break;
                    }
                }
                int n = Math.min(out.remaining(), left.remaining());
                out.put(left.slice(left.position(), n));
                left.position(left.position() + n);
            }
            out.flip();
            read += out.remaining();
            return out;
        }

        void close() throws IOException {
            stream.close();
        }

        static void closeQuietly(Source source) {
            try {
                source.close();
            } catch (IOException ignored) {
                // Déjà fermé
            }
        }
    }
}
