package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Un petit morceau d'effet qui vole : étincelle, goutte, feuille, fumée. */
final class Bit {
    private enum Shape { SPRITE, CUBE, FLAT, FIRE, SPIKE }

    private final Ink ink;
    private final Shape shape;
    private final int life;
    private final float spin;
    private float turn;
    private Vec3 pos;
    private Vec3 old;
    private Vec3 speed = Vec3.ZERO;
    private double gravity;
    private double drag = 1;
    private double floor = Double.NEGATIVE_INFINITY;
    /** Pour un pic : de sa base à sa pointe. */
    private Vec3 way = Vec3.ZERO;
    /** Le milieu du tourbillon, ou null. */
    private Vec3 whirl;
    private double whirlTurn;
    private double startSize = 0.3;
    private double endSize = 0.3;
    private int rgb = 0xFFFFFF;
    private double alpha = 1;
    private boolean lit;
    private int age;

    private Bit(Ink ink, Shape shape, Vec3 pos, int life, RandomSource random) {
        this.ink = ink;
        this.shape = shape;
        this.pos = pos;
        this.old = pos;
        this.life = life;
        this.turn = random.nextFloat() * Mth.TWO_PI;
        this.spin = (random.nextFloat() - 0.5F) * 0.7F;
    }

    /** Une image tournée vers la caméra. */
    static Bit sprite(Ink ink, Vec3 pos, int life, RandomSource random) {
        return new Bit(ink, Shape.SPRITE, pos, life, random);
    }

    static Bit cube(Ink ink, Vec3 pos, int life, RandomSource random) {
        return new Bit(ink, Shape.CUBE, pos, life, random);
    }

    /** Une image qui tourne dans tous les sens : feuille, étoile, morceau de carapace. */
    static Bit flat(Ink ink, Vec3 pos, int life, RandomSource random) {
        return new Bit(ink, Shape.FLAT, pos, life, random);
    }

    /** Une flamme debout, posée en {@code pos}. */
    static Bit fire(Ink ink, Vec3 pos, int life, RandomSource random) {
        return new Bit(ink, Shape.FIRE, pos, life, random);
    }

    /** Un pic qui sort du sol, puis y rentre. */
    static Bit spike(Ink ink, Vec3 pos, Vec3 way, int life, RandomSource random) {
        Bit bit = new Bit(ink, Shape.SPIKE, pos, life, random);
        bit.way = way;
        return bit;
    }

    Bit speed(Vec3 speed) {
        this.speed = speed;
        return this;
    }

    /** {@code gravity} en blocs par tick², négatif pour monter. {@code drag} : la part de vitesse gardée à chaque tick. */
    Bit fall(double gravity, double drag) {
        this.gravity = gravity;
        this.drag = drag;
        return this;
    }

    /** Rebondit à cette hauteur. */
    Bit floor(double floor) {
        this.floor = floor;
        return this;
    }

    /** Tourne autour de ce point, de {@code turn} radians par tick. */
    Bit whirl(Vec3 center, double turn) {
        this.whirl = center;
        this.whirlTurn = turn;
        return this;
    }

    Bit size(double start, double end) {
        this.startSize = start;
        this.endSize = end;
        return this;
    }

    Bit color(int rgb, double alpha) {
        this.rgb = rgb;
        this.alpha = alpha;
        return this;
    }

    /** L'angle de l'image à l'écran, au lieu d'un angle au hasard. */
    Bit turn(double turn) {
        this.turn = (float) turn;
        return this;
    }

    /** Reçoit la lumière du monde au lieu de briller. */
    Bit lit() {
        this.lit = true;
        return this;
    }

    /** Renvoie faux quand c'est fini. */
    boolean tick() {
        old = pos;
        speed = speed.scale(drag).subtract(0, gravity, 0);
        if (whirl != null) {
            speed = speed.yRot((float) whirlTurn);
            pos = whirl.add(pos.subtract(whirl).yRot((float) whirlTurn));
        }
        pos = pos.add(speed);
        if (pos.y < floor && speed.y < 0) {
            pos = new Vec3(pos.x, floor, pos.z);
            speed = new Vec3(speed.x * 0.6, speed.y * -0.35, speed.z * 0.6);
        }
        return ++age < life;
    }

    void draw(Brush brush) {
        float time = age + brush.partialTick;
        float done = Math.min(1, time / life);
        Vec3 at = old.lerp(pos, brush.partialTick);
        double size = Mth.lerp(done, startSize, endSize);
        // La fumée défile une seule fois et se troue d'elle-même, le feu tourne en boucle
        int frame = ink == Ink.PUFF ? (int) (done * (ink.frames - 0.01F)) : (int) (time / 2 + turn * 4);
        brush.color(rgb, alpha * Math.min(1, (1 - done) * 3));
        if (lit) {
            // La base d'un pic est dans le sol, où il fait noir
            brush.litAt(shape == Shape.SPIKE ? at.add(0, 0.5, 0) : at);
        } else {
            brush.bright();
        }
        Quaternionf rotation = new Quaternionf().rotationXYZ(turn + time * spin, turn * 2 + time * spin * 1.3F, time * spin * 0.6F);
        switch (shape) {
            case SPRITE -> brush.sprite(ink, frame, at, size, ink.upright() ? 0 : turn);
            case CUBE -> brush.cube(ink, at, size * Math.min(1, (1 - done) * 4), rotation);
            case FLAT -> brush.tumbling(ink, at, size * Math.min(1, (1 - done) * 4), rotation);
            case FIRE -> {
                double height = size * Math.min(1, time / 3) * Math.min(1, (1 - done) * 2.5);
                brush.crossed(ink, frame, at, at.add(0, height, 0), size * 0.85, turn);
            }
            case SPIKE -> {
                double grown = Math.min(1, time / 3) * Math.min(1, (1 - done) * 5);
                brush.crossed(ink, 0, at, at.add(way.scale(grown)), way.length() * 0.45 * Math.min(1, grown * 1.5), turn);
            }
        }
    }
}
