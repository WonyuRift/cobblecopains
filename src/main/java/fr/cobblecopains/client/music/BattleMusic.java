package fr.cobblecopains.client.music;

import com.cobblemon.mod.common.api.battles.model.actor.ActorType;
import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.battle.ClientBattle;
import com.cobblemon.mod.common.client.battle.ClientBattleActor;
import com.cobblemon.mod.common.client.battle.ClientBattleSide;
import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.client.ClientConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * La musique des combats. Chaque sorte de combat a une ou plusieurs musiques, tirées au hasard.
 * À la fin du combat la musique s'éteint doucement ; si un combat de la même sorte suit de peu, elle reprend là où elle s'était arrêtée.
 * Les fichiers ne sont pas dans le mod : c'est un pack de ressources qui les ajoute, dans sounds/music/battle
 * (wild_1.ogg, wild_2.ogg, trainer_1.ogg…).
 */
public final class BattleMusic {
    /** Les sortes de combat, chacune avec sa musique. */
    public enum Kind {
        WILD, TRAINER, PLAYERS, TOURNAMENT;

        ResourceLocation event() {
            return Cobblecopains.id("music.battle." + name().toLowerCase(Locale.ROOT));
        }

        /** Les musiques de cette sorte que le pack apporte. */
        List<ResourceLocation> tracks() {
            String prefix = name().toLowerCase(Locale.ROOT) + "_";
            List<ResourceLocation> tracks = new ArrayList<>();
            for (ResourceLocation file : Minecraft.getInstance().getResourceManager()
                    .listResources(FOLDER, id -> id.getPath().endsWith(".ogg")).keySet()) {
                String name = file.getPath().substring(FOLDER.length() + 1, file.getPath().length() - 4);
                if (file.getNamespace().equals(Cobblecopains.MOD_ID) && name.startsWith(prefix)) {
                    tracks.add(Cobblecopains.id("music/battle/" + name));
                }
            }
            tracks.sort(null);
            return tracks;
        }
    }

    /** Où une musique s'est arrêtée : laquelle, à quel moment (en secondes), et quand. */
    private record Place(ResourceLocation track, double seconds, long when) {}

    private static final String FOLDER = "sounds/music/battle";
    /** Un combat qui suit le précédent de moins de deux minutes reprend sa musique ; sinon on en tire une autre. */
    private static final long CHAIN = 2 * 60 * 1000;

    private static final int FADE_OUT = 50;
    private static final int FADE_IN = 10;
    /** Si le jeu refuse de jouer la musique, on réessaie plus tard, pas à chaque tick. */
    private static final long RETRY = 5000;

    private static final Map<Kind, Place> PLACES = new EnumMap<>(Kind.class);
    /** Les combats que le serveur annonce comme combats de tournoi. */
    private static final Set<UUID> TOURNAMENTS = new HashSet<>();
    private static final List<Playing> LEAVING = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();
    @Nullable
    private static Playing playing;
    private static long nextTry;

    private BattleMusic() {
    }

    public static void register(IEventBus bus) {
        bus.addListener((ClientTickEvent.Post event) -> tick());
        // Pas de musique de Minecraft par-dessus celle du combat
        bus.addListener((SelectMusicEvent event) -> {
            if (playing != null || !LEAVING.isEmpty()) {
                event.setMusic(null);
            }
        });
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            playing = null;
            LEAVING.clear();
            TOURNAMENTS.clear();
        });
    }

    /** Pour le futur système de tournois : ce combat jouera la musique des tournois. */
    public static void markTournament(UUID battle) {
        TOURNAMENTS.add(battle);
    }

    /** Le volume choisi par le joueur, de 0 à 1. */
    public static float volume() {
        return ClientConfig.BATTLE_MUSIC.get() / 100F;
    }

    private static void tick() {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        // Une musique que le jeu a coupée (fin du fondu, changement de monde…) garde sa place pour la prochaine fois
        LEAVING.removeIf(music -> {
            boolean gone = music.isStopped() || !sounds.isActive(music);
            if (gone) {
                music.remember();
            }
            return gone;
        });
        if (playing != null && (playing.isStopped() || !sounds.isActive(playing))) {
            playing.remember();
            playing = null;
        }

        ClientBattle battle = CobblemonClient.INSTANCE.getBattle();
        // Le jeu refuse les sons quand le volume général est à zéro : inutile d'insister
        boolean heard = volume() > 0 && Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.MASTER) > 0;
        Kind wanted = battle == null || !heard ? null : kindOf(battle);
        if (playing != null && playing.kind != wanted) {
            playing.leave();
            LEAVING.add(playing);
            playing = null;
        }
        if (playing == null && wanted != null) {
            // Un nouveau combat juste après le précédent : la musique qui s'éteignait revient
            for (Playing music : LEAVING) {
                if (music.kind == wanted) {
                    music.comeBack();
                    LEAVING.remove(music);
                    playing = music;
                    return;
                }
            }
            List<ResourceLocation> tracks = Util.getMillis() >= nextTry ? wanted.tracks() : List.of();
            if (!tracks.isEmpty()) {
                Minecraft.getInstance().getMusicManager().stopPlaying();
                Playing music = choose(wanted, tracks);
                Cobblecopains.LOGGER.debug("Musique de combat {} : {} depuis {} s", wanted, music.track, music.from);
                sounds.play(music);
                if (sounds.isActive(music)) {
                    playing = music;
                } else {
                    nextTry = Util.getMillis() + RETRY;
                }
            }
        }
    }

    /** Reprend la musique du combat d'avant s'il vient de finir ; sinon en tire une au hasard, autre que la dernière. */
    private static Playing choose(Kind kind, List<ResourceLocation> tracks) {
        Place last = PLACES.get(kind);
        if (last != null && tracks.contains(last.track()) && Util.getMillis() - last.when() < CHAIN) {
            return new Playing(kind, last.track(), last.seconds());
        }
        List<ResourceLocation> others = new ArrayList<>(tracks);
        if (last != null && others.size() > 1) {
            others.remove(last.track());
        }
        return new Playing(kind, others.get(RANDOM.nextInt(others.size())), 0);
    }

    /** Contre qui on se bat : un dresseur, un Pokémon sauvage ou d'autres joueurs. */
    private static Kind kindOf(ClientBattle battle) {
        if (TOURNAMENTS.contains(battle.getBattleId())) {
            return Kind.TOURNAMENT;
        }
        UUID me = Minecraft.getInstance().player == null ? null : Minecraft.getInstance().player.getUUID();
        ClientBattleSide mine = null;
        for (ClientBattleSide side : battle.getSides()) {
            for (ClientBattleActor actor : side.getActors()) {
                if (actor.getUuid().equals(me)) {
                    mine = side;
                }
            }
        }
        boolean wild = false;
        boolean trainer = false;
        for (ClientBattleSide side : battle.getSides()) {
            if (side != mine) {
                for (ClientBattleActor actor : side.getActors()) {
                    wild |= actor.getType() == ActorType.WILD;
                    trainer |= actor.getType() == ActorType.NPC;
                }
            }
        }
        return trainer ? Kind.TRAINER : wild ? Kind.WILD : Kind.PLAYERS;
    }

    /**
     * Une musique de combat qui joue. Elle ne suit pas le réglage Musique de Minecraft, seulement le volume général
     * et son propre réglage : on peut couper l'une et garder l'autre.
     */
    public static final class Playing extends AbstractTickableSoundInstance {
        private final Kind kind;
        /** La musique choisie, par exemple cobblecopains:music/battle/wild_2. */
        private final ResourceLocation track;
        private final double from;
        @Nullable
        private volatile Track stream;
        private volatile double start;
        /** Les ticks entendus depuis le début. */
        private int heard;
        private float gain;
        private boolean leaving;

        private Playing(Kind kind, ResourceLocation track, double from) {
            super(SoundEvent.createVariableRangeEvent(kind.event()), SoundSource.MASTER, SoundInstance.createUnseededRandom());
            this.kind = kind;
            this.track = track;
            this.from = from;
            looping = false;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0;
        }

        /** Le moment demandé pour le début, en secondes : pour vérifier que la musique reprend au bon endroit. */
        public double from() {
            return from;
        }

        /** La musique choisie. */
        public ResourceLocation track() {
            return track;
        }

        @Override
        public WeighedSoundEvents resolve(SoundManager manager) {
            WeighedSoundEvents events = new WeighedSoundEvents(getLocation(), null);
            sound = new Sound(track, ConstantFloat.of(1), ConstantFloat.of(1), 1, Sound.Type.FILE, true, false, 16);
            events.addSound(sound);
            return events;
        }

        public Kind kind() {
            return kind;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
            ResourceLocation path = sound.getPath();
            return CompletableFuture.supplyAsync(() -> {
                try {
                    Track opened = new Track(path, from);
                    start = Track.wrap(path, from);
                    stream = opened;
                    return opened;
                } catch (IOException e) {
                    throw new CompletionException(e);
                }
            }, Util.backgroundExecutor());
        }

        @Override
        public void tick() {
            Track current = stream;
            if (current != null && current.started()) {
                heard++;
            }
            gain = leaving ? gain - 1F / FADE_OUT : Math.min(1, gain + 1F / FADE_IN);
            if (gain <= 0) {
                stop();
                return;
            }
            volume = gain * BattleMusic.volume();
        }

        private void leave() {
            leaving = true;
        }

        private void comeBack() {
            leaving = false;
        }

        /** Garde l'endroit où la musique s'est arrêtée. */
        private void remember() {
            if (stream != null) {
                ResourceLocation path = track.withPath(name -> "sounds/" + name + ".ogg");
                PLACES.put(kind, new Place(track, Track.wrap(path, start + heard / 20.0), Util.getMillis()));
            }
        }
    }
}
