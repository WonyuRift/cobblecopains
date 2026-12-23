package fr.cobblecopains.client.attack;

import java.util.Arrays;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** La foudre : des éclairs en zigzag qui changent de forme à chaque instant. */
final class Zap {
    static final int YELLOW = 0xFFE040;
    static final int PALE = 0xFFF8C8;

    private Zap() { }

    /** Un nombre qui change tous les deux ticks : l'éclair change de forme. {@code id} sépare les éclairs dessinés ensemble. */
    static long flicker(float time, int id) {
        return (long) (time * 10) * 7919L + id * 977L;
    }

    /** Un chemin en zigzag de {@code from} à {@code to}. Les deux bouts ne bougent pas. */
    static Vec3[] path(Vec3 from, Vec3 to, int steps, double spread, long seed) {
        RandomSource shape = RandomSource.create(seed);
        Vec3 axis = to.subtract(from);
        Vec3 a = Brush.across(axis);
        Vec3 b = a.cross(axis.normalize());
        Vec3[] path = new Vec3[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double room = i == 0 || i == steps ? 0 : spread;
            path[i] = from.add(axis.scale((double) i / steps)).add(a.scale((shape.nextDouble() * 2 - 1) * room)).add(b.scale((shape.nextDouble() * 2 - 1) * room));
        }
        return path;
    }

    /** Un éclair le long du chemin : un cœur blanc dans une lueur de couleur. */
    static void draw(Brush brush, Vec3[] path, double width, double shown, int tint) {
        if (shown <= 0.01 || width <= 0.001) {
            return;
        }
        double[] core = new double[path.length];
        double[] glow = new double[path.length];
        Arrays.fill(core, width * 0.3 * shown);
        Arrays.fill(glow, width * shown);
        brush.bright().color(tint, 0.6 * shown).tube(Ink.HALO, path, glow, 6, 1, 0);
        brush.color(0xFFFFFF, shown).tube(Ink.BEAM_CORE, path, core, 5, 1, 0);
    }

    /** Un éclair de {@code from} à {@code to}, avec une petite branche. */
    static void bolt(Brush brush, Vec3 from, Vec3 to, double width, double shown, int tint, long seed) {
        double length = from.distanceTo(to);
        if (length < 0.05) {
            return;
        }
        int steps = Mth.clamp((int) (length * 3), 3, 16);
        Vec3[] main = path(from, to, steps, Mth.clamp(0.1 * length, 0.05, 0.45), seed);
        draw(brush, main, width, shown, tint);
        if (steps >= 4) {
            // Une branche part du milieu
            RandomSource fork = RandomSource.create(seed * 31 + 7);
            Vec3 start = main[steps / 3 + fork.nextInt(steps / 3 + 1)];
            Vec3 way = to.subtract(from).normalize().add(fork.nextDouble() * 1.4 - 0.7, fork.nextDouble() * 1.4 - 0.7, fork.nextDouble() * 1.4 - 0.7).normalize();
            draw(brush, path(start, start.add(way.scale(length * 0.3)), 3, length * 0.05, seed + 1), width * 0.55, shown, tint);
        }
    }

    /** De petits éclairs qui crépitent autour d'un point. */
    static void crackle(Brush brush, Vec3 center, double radius, int count, double width, double shown, int tint, long seed) {
        RandomSource spot = RandomSource.create(seed);
        for (int i = 0; i < count; i++) {
            Vec3 a = center.add(round(spot).scale(radius * (0.4 + 0.6 * spot.nextDouble())));
            Vec3 b = a.add(round(spot).scale(radius * (0.5 + 0.5 * spot.nextDouble())));
            draw(brush, path(a, b, 3, radius * 0.2, spot.nextLong()), width, shown, tint);
        }
    }

    /** Un anneau électrique qui tremble, à plat autour d'un point. */
    static void ring(Brush brush, Vec3 center, double radius, double width, double shown, int tint, long seed) {
        RandomSource shape = RandomSource.create(seed);
        int steps = 16;
        Vec3[] path = new Vec3[steps + 1];
        for (int i = 0; i < steps; i++) {
            double angle = Math.PI * 2 * i / steps;
            double far = radius * (0.88 + 0.24 * shape.nextDouble());
            path[i] = center.add(Math.cos(angle) * far, (shape.nextDouble() - 0.5) * 0.2 * radius, Math.sin(angle) * far);
        }
        path[steps] = path[0];
        draw(brush, path, width, shown, tint);
    }

    private static Vec3 round(RandomSource random) {
        double y = random.nextDouble() * 2 - 1;
        double angle = random.nextDouble() * Math.PI * 2;
        double flat = Math.sqrt(1 - y * y);
        return new Vec3(Math.cos(angle) * flat, y, Math.sin(angle) * flat);
    }
}
