package fr.cobblecopains.client.attack;

import fr.cobblecopains.Cobblecopains;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/**
 * Nos sons pour une attaque, rangés par type dans {@code sounds.json} : {@code attack.<type>.<moment>}.
 * Ils s'ajoutent au son de Cobblemon que joue le fichier de l'attaque. Un son qui manque ne joue rien.
 */
final class Voice {
    static final Voice NONE = new Voice("", 1, false);
    /** Ticks pour s'éteindre à la fin d'un son qui suit. */
    private static final int FADE = 6;
    private static final RandomSource RANDOM = RandomSource.create();

    private final String type;
    /** 1 pour une attaque ordinaire, plus pour une attaque puissante. */
    final float loud;
    /** Une attaque de statut prend ses sons à part : {@code attack.<type>.status.<moment>}. */
    final boolean status;

    Voice(String type, float loud, boolean status) {
        this.type = type;
        this.loud = loud;
        this.status = status;
    }

    /** Vrai pour une attaque qui frappe : elle a un type, et ce n'est pas une attaque de statut. */
    boolean strikes() {
        return !type.isEmpty() && !status;
    }

    /** Vrai si ce type a un son pour ce moment. */
    boolean has(String moment) {
        return !type.isEmpty() && known(id(name(moment)));
    }

    /** Joue le son de ce moment, à cet endroit. Une attaque puissante sonne plus fort et plus grave. */
    void play(String moment, Vec3 at, float volume) {
        play(moment, at, volume, 1);
    }

    /** Pareil, joué plus vite si {@code speed} est plus grand que 1. */
    void play(String moment, Vec3 at, float volume, float speed) {
        if (has(moment)) {
            start(id(name(moment)), at, volume(volume), pitch() * speed);
        }
    }

    /** Un son qui suit un point qui bouge pendant {@code seconds}, puis s'éteint. En boucle si {@code loop}. */
    void follow(String moment, Supplier<Vec3> at, float seconds, boolean loop, float volume) {
        if (has(moment)) {
            Minecraft.getInstance().getSoundManager().play(new Follow(id(name(moment)), at, seconds, loop, volume(volume), pitch()));
        }
    }

    /** Un son commun à tous les types, comme le grondement du grand final : {@code attack.<nom>}. */
    static void common(String name, Vec3 at, float volume, float pitch) {
        ResourceLocation id = id(name);
        if (known(id)) {
            start(id, at, volume, pitch * (0.96F + 0.08F * RANDOM.nextFloat()));
        }
    }

    /**
     * Un son commun joué « dans la tête » du joueur, à plein volume, pour un coup qu'on doit sentir.
     * Il baisse seulement quand on est loin du combat, pour ne pas déranger les autres joueurs.
     */
    static void close(String name, Vec3 at, float volume, float pitch) {
        ResourceLocation id = id(name);
        Vec3 ear = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        float near = (float) Mth.clamp(1.2 - ear.distanceTo(at) / 40, 0, 1);
        if (known(id) && near > 0) {
            Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(id, SoundSource.NEUTRAL, volume * near, pitch * (0.96F + 0.08F * RANDOM.nextFloat()), RANDOM, false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
        }
    }

    private String name(String moment) {
        return type + (status ? ".status." : ".") + moment;
    }

    private float volume(float volume) {
        return Mth.clamp(volume * (0.7F + 0.3F * loud), 0, 1);
    }

    private float pitch() {
        return Mth.clamp(1.1F - 0.15F * loud, 0.7F, 1.2F) * (0.95F + 0.1F * RANDOM.nextFloat());
    }

    private static ResourceLocation id(String name) {
        return Cobblecopains.id("attack." + name);
    }

    private static boolean known(ResourceLocation id) {
        return Minecraft.getInstance().getSoundManager().getSoundEvent(id) != null;
    }

    private static void start(ResourceLocation id, Vec3 at, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(id, SoundSource.NEUTRAL, volume, pitch, RANDOM, false, 0, SoundInstance.Attenuation.LINEAR, at.x, at.y, at.z, false));
    }

    /** Un son qui se déplace avec l'attaque. */
    private static final class Follow extends AbstractTickableSoundInstance {
        private final Supplier<Vec3> at;
        private final int ticks;
        private final float full;
        private int age;

        Follow(ResourceLocation id, Supplier<Vec3> at, float seconds, boolean loop, float volume, float pitch) {
            super(SoundEvent.createVariableRangeEvent(id), SoundSource.NEUTRAL, RANDOM);
            this.at = at;
            this.ticks = Math.max(1, Math.round(seconds * 20));
            this.looping = loop;
            this.volume = volume;
            this.full = volume;
            this.pitch = pitch;
            move();
        }

        private void move() {
            Vec3 now = at.get();
            x = now.x;
            y = now.y;
            z = now.z;
        }

        @Override
        public void tick() {
            age++;
            move();
            int left = ticks - age;
            if (left < FADE) {
                volume = full * Math.max(0, left) / FADE;
            }
            if (left <= 0) {
                stop();
            }
        }
    }
}
