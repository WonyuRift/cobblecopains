package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * L'onde d'un champ ou d'une météo qui naît : elle part d'un point, court sur le sol en suivant ses marches
 * et couvre tout le terrain en moins d'une seconde. Ensuite, le champ ou la météo qui dure ({@link Weather}) prend le relais.
 */
final class FieldWave {
    /** Jusqu'où va l'onde : bien plus loin que le Pokémon d'en face, comme le champ qui dure. */
    static final double REACH = 10;
    /** Le temps qu'elle met à tout couvrir. */
    static final float SPREAD = 1.0F;
    /** Le temps que sa lueur reste au sol ensuite, le temps que le champ qui dure arrive. */
    static final float LINGER = 2.4F;

    enum Kind {
        ELECTRIC(0xFFE040, 0xFFF4A8), GRASSY(0x7CE050, 0xD8F8B8), MISTY(0xFF8CD8, 0xFFD4F2), PSYCHIC(0xB060F0, 0xF0C8FF),
        SUN(0xFF8A30, 0xFFD080), RAIN(0x60A8FF, 0xD0E8FF), SAND(0xD8A860, 0xF0DCA8), SNOW(0xB8E0FF, 0xFFFFFF);

        final int color;
        final int pale;

        Kind(int color, int pale) {
            this.color = color;
            this.pale = pale;
        }
    }

    private record Cell(int x, int z, double y) { }

    private final Kind kind;
    private final Level level;
    private final Vec3 from;
    private final float start;
    private final List<Cell> cells = new ArrayList<>();

    FieldWave(Level level, Vec3 from, float start, Kind kind) {
        this.kind = kind;
        this.level = level;
        this.from = from;
        this.start = start;
        for (int x = Mth.floor(from.x - REACH); x <= Mth.floor(from.x + REACH); x++) {
            for (int z = Mth.floor(from.z - REACH); z <= Mth.floor(from.z + REACH); z++) {
                if (Math.hypot(x + 0.5 - from.x, z + 0.5 - from.z) <= REACH + 0.7) {
                    double y = Attack.groundBelow(level, new Vec3(x + 0.5, from.y + 2, z + 0.5));
                    if (Math.abs(y - from.y) < 2.5) {
                        cells.add(new Cell(x, z, y));
                    }
                }
            }
        }
    }

    /** Quand tout a disparu. */
    float end() {
        return start + SPREAD + LINGER;
    }

    private double front(float time) {
        return REACH * Attack.ease((time - start) / SPREAD);
    }

    /** Sur le front de l'onde : brume, étincelles, feuilles, gouttes ou flocons. */
    void tick(float time, RandomSource random, Consumer<Bit> add) {
        if (time < start || time > start + SPREAD) {
            return;
        }
        double front = front(time);
        for (int i = 0; i < 9; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            Vec3 spot = from.add(Math.cos(angle) * front, 0, Math.sin(angle) * front);
            spot = new Vec3(spot.x, Attack.groundBelow(level, spot.add(0, 2, 0)) + 0.1, spot.z);
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            int shade = random.nextBoolean() ? kind.color : kind.pale;
            switch (kind) {
                case ELECTRIC -> add.accept(Bit.sprite(Ink.GLOW, spot, random.nextInt(10, 16), random).speed(out.scale(0.05).add(0, 0.14, 0)).fall(0.02, 0.95).color(shade, 1).size(0.2, 0.05));
                case GRASSY -> add.accept(Bit.flat(Ink.LEAF, spot, random.nextInt(20, 30), random).speed(out.scale(0.04).add(0, 0.09, 0)).fall(0.006, 0.96).size(0.26, 0.14));
                case PSYCHIC -> add.accept(Bit.sprite(Ink.GLOW, spot, random.nextInt(16, 24), random).speed(new Vec3(0, 0.07, 0)).color(shade, 1).size(0.22, 0.05));
                // Zénith : des braises et de la fumée chaude roulent avec l'onde
                case SUN -> add.accept(i < 3 ? Bit.sprite(Ink.PUFF, spot, random.nextInt(18, 28), random).speed(out.scale(0.06).add(0, 0.02, 0)).color(i == 0 ? 0x4E4642 : 0xFF8A40, 0.45).lit().size(0.8, 2)
                        : Bit.cube(Ink.FIRE_CUBE, spot.add(0, 0.1, 0), random.nextInt(14, 22), random).speed(out.scale(0.04).add(0, 0.08, 0)).size(0.08, 0.03));
                case SNOW -> add.accept(Bit.sprite(Ink.GLOW, spot.add(0, random.nextDouble() * 0.6, 0), random.nextInt(18, 26), random).speed(out.scale(0.03).add(0, 0.02, 0)).color(0xFFFFFF, 1).size(0.2, 0.06));
                default -> {
                    // Champ Brumeux, pluie, sable : un nuage bas qui roule avec l'onde
                    if (i < 3) {
                        add.accept(Bit.sprite(Ink.PUFF, spot, random.nextInt(18, 28), random).speed(out.scale(0.06).add(0, 0.01, 0)).color(shade, 0.5).lit().size(0.8, 2));
                    } else {
                        add.accept(Bit.sprite(Ink.GLOW, spot.add(0, 0.2, 0), random.nextInt(12, 18), random).speed(new Vec3(0, 0.05, 0)).color(shade, 1).size(0.18, 0.05));
                    }
                }
            }
        }
    }

    void draw(Brush brush, float time) {
        if (time < start || time > end()) {
            return;
        }
        double front = front(time);
        double done = Mth.clamp((time - start) / SPREAD, 0, 1);
        // Le front : un anneau de lumière qui épouse le sol
        double ring = (1 - Attack.ease((time - start - SPREAD + 0.15) / 0.4)) * Attack.ease((time - start) / 0.12);
        double wash = 0.5 * (1 - 0.5 * Attack.ease((time - start - 0.3) / SPREAD)) * (1 - Attack.ease((time - start - SPREAD - LINGER + 1) / 1));
        for (Cell cell : cells) {
            double far = Math.hypot(cell.x + 0.5 - from.x, cell.z + 0.5 - from.z);
            if (far > front + 0.8) {
                continue;
            }
            brush.bright().color(kind.pale, 0.95 * ring).floor(Ink.RING, from, front + 0.6, cell.x, cell.z, cell.y + 0.04);
            // Derrière lui, le sol s'illumine puis se calme
            brush.color(kind.color, wash).floor(Ink.GLOW, from, Math.max(front, 0.5) * 1.15, cell.x, cell.z, cell.y + 0.03);
            switch (kind) {
                case PSYCHIC -> brush.color(kind.color, 0.75 * wash * 2).pattern(Ink.HEX_GLOW, from, Math.max(front, 0.5), REACH / 1.2, 0, cell.x, cell.z, cell.y + 0.035);
                case ELECTRIC -> brush.color(Zap.PALE, 0.45 * wash * 2).pattern(Ink.HEX_GLOW, from, Math.max(front, 0.5), REACH / 1.5, 0, cell.x, cell.z, cell.y + 0.035);
                case SNOW -> brush.color(0xFFFFFF, 0.8 * wash * 2).litAt(new Vec3(cell.x + 0.5, cell.y + 0.5, cell.z + 0.5)).floor(Ink.FROST, from, Math.max(front, 0.5), cell.x, cell.z, cell.y + 0.035);
                default -> { }
            }
        }
        // Un mur de lumière bas suit le front
        double wall = ring * (1 - 0.6 * done);
        brush.bright().color(kind.color, 0.55 * wall).band(Ink.HALO, from.add(0, 0.05, 0), front, front * 1.04 + 0.1, 0.35 + 0.5 * (1 - done), 28, time);
        brush.color(kind.pale, 0.8 * wall).band(Ink.BEAM, from.add(0, 0.05, 0), front * 0.98, front, 0.08, 28, -time);
        if (kind == Kind.ELECTRIC) {
            // Des éclairs courent sur le front
            for (int i = 0; i < 10; i++) {
                double angle = i * Math.PI / 5 + done * 2;
                Vec3 spot = from.add(Math.cos(angle) * front, 0.15, Math.sin(angle) * front);
                Zap.crackle(brush, spot, 0.9, 2, 0.05, wall, Zap.YELLOW, Zap.flicker(time, 80 + i));
            }
        }
    }
}
