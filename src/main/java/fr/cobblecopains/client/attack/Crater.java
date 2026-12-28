package fr.cobblecopains.client.attack;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Des vrais blocs du sol qui se soulèvent, penchés vers l'extérieur, tremblent, puis retombent.
 * En anneau autour d'un choc (un cratère), ou un par un le long d'un chemin (une tranchée).
 */
final class Crater {
    /** Un bloc soulevé : quand il se lève, et quand il retombe. */
    private record Slab(BlockPos pos, Vec3 center, Vec3 out, double lift, double tilt, double seed, float born, float settle, float up) { }

    private final List<Slab> slabs = new ArrayList<>();
    private final Set<BlockPos> seen = new HashSet<>();

    /** Vide : les blocs viennent ensuite avec {@link #heave}. */
    Crater() { }

    /**
     * Un cratère : {@code inner} et {@code outer} : l'anneau, en blocs depuis le choc ; {@code strength} : 1 pour un gros choc ;
     * {@code at} : l'instant du choc ; {@code hold} : combien de temps les blocs restent levés.
     */
    Crater(Level level, RandomSource random, Vec3 ground, double inner, double outer, double strength, float at, float hold) {
        int range = (int) Math.ceil(outer + 1);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                double cx = Math.floor(ground.x) + x + 0.5;
                double cz = Math.floor(ground.z) + z + 0.5;
                double far = Math.hypot(cx - ground.x, cz - ground.z);
                if (far < inner || far > outer) {
                    continue;
                }
                Vec3 out = new Vec3(cx - ground.x, 0, cz - ground.z).normalize();
                double near = 1 - (far - inner) / Math.max(outer - inner, 0.1);
                double lift = (0.2 + 0.55 * near) * (0.7 + 0.6 * random.nextDouble()) * strength;
                double tilt = (12 + 32 * near) * (0.7 + 0.6 * random.nextDouble()) * Math.min(1.2, strength);
                heave(level, random, new Vec3(cx, ground.y, cz), out, lift, tilt, at, at + hold);
            }
        }
    }

    /**
     * Une vague dans le sol : les blocs montent et retombent l'un après l'autre en partant de {@code ground},
     * entre {@code inner} et {@code radius}, à {@code pace} secondes par bloc. {@code lift} : la hauteur au centre.
     */
    static Crater wave(Level level, RandomSource random, Vec3 ground, Vec3 forward, double inner, double radius, double lift, float at, double pace) {
        Crater wave = new Crater();
        int range = (int) Math.ceil(radius);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                Vec3 spot = new Vec3(Math.floor(ground.x) + x + 0.5, ground.y, Math.floor(ground.z) + z + 0.5);
                Vec3 out = new Vec3(spot.x - ground.x, 0, spot.z - ground.z);
                double far = out.length();
                if (far > radius || far < inner) {
                    continue;
                }
                float born = at + (float) (far * pace);
                wave.heave(level, random, spot, far < 1.0E-3 ? forward : out.normalize(), lift * (1 - 0.6 * far / radius), 10 * (1 - far / radius), born, born + 0.14F);
            }
        }
        return wave;
    }

    /** Soulève le bloc du sol sous {@code spot}, penché vers {@code out}, de {@code born} à {@code settle}. */
    void heave(Level level, RandomSource random, Vec3 spot, Vec3 out, double lift, double tilt, float born, float settle) {
        double top = Attack.groundBelow(level, spot.add(0, 2, 0));
        if (Math.abs(top - spot.y) >= 2) {
            return;
        }
        BlockPos pos = BlockPos.containing(spot.x, top - 0.01, spot.z);
        if (seen.add(pos)) {
            slabs.add(new Slab(pos, Vec3.atCenterOf(pos), out, lift, tilt, random.nextDouble(), born, settle, 0.07F));
        }
    }

    /** Arrache le bloc sous {@code spot} : il monte lentement de {@code lift}, flotte en tournant, puis retombe à {@code settle}. */
    void levitate(Level level, RandomSource random, Vec3 spot, double lift, float born, float settle) {
        double top = Attack.groundBelow(level, spot.add(0, 2, 0));
        if (Math.abs(top - spot.y) >= 2) {
            return;
        }
        BlockPos pos = BlockPos.containing(spot.x, top - 0.01, spot.z);
        if (seen.add(pos)) {
            double angle = random.nextDouble() * Math.PI * 2;
            slabs.add(new Slab(pos, Vec3.atCenterOf(pos), new Vec3(Math.cos(angle), 0, Math.sin(angle)), lift, 15 + 25 * random.nextDouble(), random.nextDouble(), born, settle, 0.45F));
        }
    }

    void draw(Brush brush, float time) {
        for (Slab slab : slabs) {
            double since = time - slab.born;
            double rise = Attack.ease(since / slab.up) * (1 - Attack.ease((time - slab.settle) / (slab.up > 0.2F ? 0.22 : 0.3)));
            if (since < 0 || rise <= 0.01) {
                continue;
            }
            boolean floating = slab.up > 0.2F;
            // Un bloc soulevé tremble ; un bloc qui flotte ondule et tourne doucement
            double shake = floating ? 0.06 * Math.sin(since * 5 + slab.seed * 9) * rise : since < 0.35 ? 0.03 * Math.sin(since * 70 + slab.seed * 9) : 0;
            double turn = floating ? slab.tilt * rise + since * (slab.seed - 0.5) * 60 : slab.tilt * rise;
            Quaternionf tilt = new Quaternionf().rotationAxis((float) Math.toRadians(turn), (float) -slab.out.z, 0, (float) slab.out.x);
            brush.block(slab.pos, slab.center.add(0, slab.lift * rise + shake, 0), tilt);
        }
    }
}
