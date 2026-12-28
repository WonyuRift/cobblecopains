package fr.cobblecopains.client.attack;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** De vrais rochers faits de blocs du jeu, étirés et tournés : ils ont du volume et la texture de Minecraft. */
final class Rocks {
    private Rocks() { }

    static final BlockState[] STONES = {Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), Blocks.TUFF.defaultBlockState()};

    /** Un bloc de pierre pour la graine {@code seed}, toujours le même. */
    static BlockState stone(long seed) {
        return STONES[Math.floorMod(seed, STONES.length)];
    }

    static Vec3 turned(Quaternionf rotation, double x, double y, double z) {
        return new Vec3(rotation.transform(new Vector3f((float) x, (float) y, (float) z)));
    }

    /** Un pavé de {@code state} tourné de {@code rotation} : ses demi-côtés {@code x}, {@code y} et {@code z}. */
    static void slab(Brush brush, BlockState state, Vec3 center, Quaternionf rotation, double x, double y, double z) {
        brush.state(state, center, turned(rotation, x, 0, 0), turned(rotation, 0, y, 0), turned(rotation, 0, 0, z));
    }

    /** Un rocher bosselé de {@code size} blocs de large : un gros bloc et deux plus petits qui en dépassent. */
    static void boulder(Brush brush, BlockState state, Vec3 center, double size, Quaternionf rotation, long seed) {
        if (size <= 0.02) {
            return;
        }
        RandomSource random = RandomSource.create(seed);
        slab(brush, state, center, rotation, size * 0.5, size * 0.4, size * 0.45);
        for (int k = 0; k < 2; k++) {
            Vec3 out = new Vec3(random.nextDouble() - 0.5, random.nextDouble() * 0.6 - 0.1, random.nextDouble() - 0.5).normalize();
            Quaternionf lump = new Quaternionf(rotation).rotateXYZ(random.nextFloat() * 1.2F, random.nextFloat() * 1.6F, random.nextFloat() * 1.2F);
            double s = size * (0.3 + 0.08 * random.nextDouble());
            slab(brush, state, center.add(turned(rotation, out.x, out.y, out.z).scale(size * 0.24)), lump, s, s * 0.85, s * 0.9);
        }
    }

    /** Une lame de pierre pointue, de {@code base} à {@code tip} : un tuyau à cinq pans qui s'affine jusqu'à rien. */
    static void blade(Brush brush, Vec3 base, Vec3 tip, double width, double spin) {
        shard(brush, Ink.ROCK_CUBE, 0x9C969C, base, tip, width, spin, 5);
    }

    /** Pareil, avec l'image, la teinte et le nombre de pans qu'on veut : un cristal de glace à quatre pans, par exemple. */
    static void shard(Brush brush, Ink ink, int tint, Vec3 base, Vec3 tip, double width, double spin, int sides) {
        int points = 6;
        Vec3[] path = new Vec3[points];
        double[] radius = new double[points];
        for (int i = 0; i < points; i++) {
            double u = (double) i / (points - 1);
            path[i] = base.lerp(tip, u);
            radius[i] = width * (1 - u) * (1 - 0.15 * u);
        }
        brush.solid().litAt(base.lerp(tip, 0.3).add(0, 0.6, 0)).color(tint, 1).tube(ink, path, radius, sides, 1.2, 0, 2, spin);
    }
}
