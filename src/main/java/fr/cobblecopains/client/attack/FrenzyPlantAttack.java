package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Végé-Attaque : des racines géantes crèvent le sol autour de l'attaquant. Trois d'entre elles fouettent la cible,
 * pendant que trois autres jaillissent sous elle et se referment au-dessus de sa tête.
 * Grand spectacle : le monde verdit, le sol se fend et se soulève, puis les racines rentrent sous terre.
 */
final class FrenzyPlantAttack extends Attack {
    /** Combien de temps tout reste en place après le choc, puis le temps que les racines rentrent. */
    private static final float HOLD = 0.9F;
    private static final float SINK = 0.7F;
    private static final int GREEN = 0x6CFF3C;
    /** Les racines autour de l'attaquant : les trois premières fouettent la cible. */
    private static final int AROUND = 6;
    private static final int WHIPS = 3;

    private enum Kind { RISE, WHIP, CAGE }

    /** Une racine : une courbe qui part de sous le sol, en écorce, plus fine vers sa pointe. */
    private final class Root {
        final Kind kind;
        final Vec3 base;
        /** Vers l'extérieur, à plat. */
        final Vec3 out;
        final double height;
        final double radius;
        final float born;
        final float rise;
        final double phase = random.nextDouble() * Math.PI * 2;
        /** Les blocs du sol qu'elle soulève en sortant. */
        final List<BlockPos> lifted = new ArrayList<>();

        Root(Kind kind, Vec3 base, Vec3 out, double height, double radius, float born, float rise) {
            this.kind = kind;
            this.base = base;
            this.out = out;
            this.height = height;
            this.radius = radius;
            this.born = born;
            this.rise = rise;
            for (int k = 0; k < 3; k++) {
                Vec3 spot = base.add(out.yRot((float) (k * 2.1 + phase)).scale(0.75));
                BlockPos pos = BlockPos.containing(spot.x, base.y - 0.5, spot.z);
                if (!lifted.contains(pos)) {
                    lifted.add(pos);
                }
            }
        }

        /** Quelle part de la racine est sortie du sol, de 0 à 1. */
        double shown(float time) {
            double up = ease((time - born) / rise);
            return up * (1 - ease((time - arrive() - HOLD) / SINK));
        }

        /** Un point de la racine entière : {@code t} vaut 0 sous le sol et 1 à la pointe. */
        Vec3 at(double t, float time) {
            Vec3 a = base.add(0, -0.8, 0);
            Vec3 b;
            Vec3 c;
            Vec3 d;
            switch (kind) {
                case CAGE -> {
                    double h = target.getBbHeight() + 1.1;
                    // Après le choc, elles serrent la cible
                    double squeeze = pulse(time, arrive(), 0.12, arrive() + HOLD, 0.3) * (0.85 + 0.15 * Math.sin(time * 9 + phase));
                    Vec3 in = out.scale(-0.18 * squeeze);
                    b = base.add(out.scale(0.35)).add(0, 0.5 * h, 0);
                    c = base.add(out.scale(0.1)).add(in).add(0, h, 0);
                    d = there().add(out.scale(0.22)).add(in).add(0, 1.12 * h - 0.1 * squeeze, 0);
                }
                default -> {
                    Vec3 bend = Brush.across(out).scale((phase > Math.PI ? 1 : -1) * 0.22 * height);
                    b = base.add(out.scale(0.16 * height)).add(bend.scale(-0.5)).add(0, 0.42 * height, 0);
                    c = base.add(out.scale(0.4 * height)).add(bend).add(0, 0.85 * height, 0);
                    d = base.add(out.scale(0.18 * height)).add(bend.scale(0.3)).add(0, height, 0);
                    double swing = kind == Kind.WHIP ? whip(time) : 0;
                    if (swing != 0) {
                        // Elle se cabre en arrière, puis s'abat sur la cible
                        Vec3 spot = strikePoint();
                        Vec3 high = base.lerp(spot, 0.55).add(0, 0.9 * height + 1, 0);
                        b = b.lerp(base.add(0, 0.6 * height, 0), swing);
                        c = c.lerp(high, swing);
                        d = d.lerp(spot, swing);
                    }
                    // Les racines dressées ondulent doucement
                    double idle = (kind == Kind.RISE ? 1 : 1 - Math.min(1, Math.abs(swing))) * ease((time - born - rise) / 0.3);
                    Vec3 sway = Brush.across(out).scale(Math.sin(time * 2.3 + phase) * 0.06 * height * idle);
                    c = c.add(sway);
                    d = d.add(sway.scale(1.6));
                }
            }
            double u = 1 - t;
            return a.scale(u * u * u).add(b.scale(3 * u * u * t)).add(c.scale(3 * u * t * t)).add(d.scale(t * t * t));
        }

        void draw(Brush brush, float time) {
            double shown = shown(time);
            if (shown <= 0.01) {
                return;
            }
            int points = 22;
            Vec3[] path = new Vec3[points];
            double[] around = new double[points];
            for (int i = 0; i < points; i++) {
                double u = (double) i / (points - 1);
                path[i] = at(shown * u, time);
                // La pointe reste pointue même quand la racine sort à peine
                double flare = 1 + 0.55 * Math.max(0, 1 - u * shown / 0.14);
                around[i] = radius * (0.55 + 0.45 * shown) * Math.pow(1 - 0.86 * u, 0.85) * flare * (1 + 0.07 * Math.sin(u * 19 + phase));
            }
            int tiles = Math.max(1, (int) Math.round(Math.PI * 2 * radius));
            brush.solid().litAt(base.add(0, 1.2, 0)).color(0xFFFFFF, 1).tube(Ink.BARK, path, around, 10, 2, 0, tiles, phase / Math.PI);
            // Deux petites racines qui partent de la grande
            for (int k = 0; k < 2 && kind != Kind.CAGE; k++) {
                double from = 0.32 + 0.26 * k;
                if (shown <= from + 0.05) {
                    continue;
                }
                Vec3 start = at(from, time);
                Vec3 way = at(from + 0.05, time).subtract(start).normalize();
                Vec3 branch = Brush.across(way).scale(k == 0 ? 1 : -1).add(way.scale(0.6)).add(0, 0.3, 0).normalize();
                double grown = Math.min(1, (shown - from) / 0.25);
                double reach = 0.28 * height * grown;
                Vec3[] twig = {start.subtract(branch.scale(0.1)), start.add(branch.scale(reach * 0.5)).add(0, 0.1 * reach, 0), start.add(branch.scale(reach)).add(0, -0.15 * reach, 0)};
                double thick = radius * 0.32 * (0.6 + 0.4 * grown);
                brush.solid().litAt(start).color(0xFFFFFF, 1).tube(Ink.BARK, twig, new double[]{thick, thick * 0.6, thick * 0.12}, 7, 2, 0);
            }
            // Le sol se soulève autour d'elle
            if (kind != Kind.CAGE || hit) {
                for (BlockPos pos : lifted) {
                    Vec3 away = Vec3.atCenterOf(pos).subtract(base).multiply(1, 0, 1);
                    Vec3 flat = away.lengthSqr() < 1.0E-4 ? out : away.normalize();
                    double lift = 0.32 * Math.min(1, shown * 1.6);
                    Quaternionf tilt = new Quaternionf().rotationAxis((float) Math.toRadians(22 * Math.min(1, shown * 1.6)), (float) -flat.z, 0, (float) flat.x);
                    brush.block(pos, Vec3.atCenterOf(pos).add(flat.scale(0.12 * lift)).add(0, lift - 0.05, 0), tilt);
                }
            }
        }

        Vec3 tip(float time) {
            return at(shown(time), time);
        }
    }

    private final List<Root> roots = new ArrayList<>();
    private final Finale finale = new Finale(0x1E5A14, GREEN, 0xE8FFD0);
    private final Vec3 feet;
    private List<Vec3[]> home = List.of();
    private Vec3[] furrow;
    private boolean cracked;

    FrenzyPlantAttack(Setup setup) {
        super(setup);
        feet = floorAt(body(attacker, 0));
        double far = girth(attacker) + 0.7;
        // Devant sur les côtés et sur les côtés : jamais juste devant, qui cacherait la cible, ni derrière, où se tient souvent la caméra
        double[] angles = {44, -46, 98, -94, 70, -72};
        for (int i = 0; i < AROUND; i++) {
            Vec3 out = forward.yRot((float) Math.toRadians(angles[i] + between(-8, 8)));
            Vec3 base = floorAt(feet.add(out.scale(far * between(0.95, 1.15) * (i >= 4 ? 1.55 : 1))));
            boolean whip = i < WHIPS;
            double height = (3.0 + 1.6 * power) * between(0.85, 1.1) * (whip ? 1.05 : 1);
            double radius = (0.42 + 0.2 * power) * between(0.85, 1.12) * (whip ? 1.12 : 1);
            float born = charge * (0.4F + 0.09F * i);
            roots.add(new Root(whip ? Kind.WHIP : Kind.RISE, base, out, height, radius, born, 0.38F));
        }
        // Les trois qui enferment la cible sortent juste avant le choc
        Vec3 there = there();
        double ring = girth(target) * 0.85 + 0.25;
        for (int k = 0; k < 3; k++) {
            Vec3 out = forward.reverse().yRot((float) Math.toRadians(k * 120 + 60 + between(-10, 10)));
            Vec3 base = floorAt(there.add(out.scale(ring)));
            double radius = 0.36 + 0.12 * power + 0.1 * Math.min(2, target.getBbWidth());
            roots.add(new Root(Kind.CAGE, base, out, 0, radius, arrive() - 0.08F, 0.18F));
        }
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + HOLD + SINK + 0.1F;
    }

    private Vec3 floorAt(Vec3 spot) {
        return new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z);
    }

    /** Le sol sous la cible, ou là où l'attaque tombe si elle rate. */
    private Vec3 there() {
        return ground(aim());
    }

    /** Où les fouets s'abattent : sur la cible, ou au sol à côté d'elle. */
    private Vec3 strikePoint() {
        return hit ? body(target, 0.6).subtract(forward.scale(target.getBbWidth() * 0.3)) : aim().add(0, 0.2, 0);
    }

    /** De 0 (dressée) à 1 (sur la cible) ; un peu moins que 0 quand elle se cabre. */
    private double whip(float time) {
        double u = (time - charge) / Math.max(0.1, travel);
        if (u <= 0) {
            return 0;
        }
        if (u < 0.35) {
            return -0.18 * ease(u / 0.35);
        }
        double fall = Math.min(1, (u - 0.35) / 0.65);
        return -0.18 + 1.18 * fall * fall;
    }

    @Override
    protected void tick(float time) {
        if (lead && time < arrive() + HOLD + SINK) {
            // Les racines sont hautes : la caméra recule pour tout montrer
            BattleCamera.showSky(3.5 + 1.8 * power);
        }
        if (lead && time < charge) {
            // Le sol gronde, de plus en plus fort, et l'attaquant piétine
            Shake.at(feet, 0.1 + 0.3 * time / charge);
            double stomp = Math.max(pulse(time, 0.2F * charge, 0.06, 0.32F * charge, 0.08), pulse(time, 0.55F * charge, 0.06, 0.67F * charge, 0.08));
            Nudge.swell(attacker, 0.07 * stomp, -0.06 * stomp);
            gather(Look.GRASS, body(attacker, 0.6), breath);
            if (!cracked && time > 0.15F * charge) {
                cracked = true;
                home = cracks(feet, 8, girth(attacker) * 1.3 + 1.1 * power);
                add(new Mark(level, Ink.CRACK, null, feet, girth(attacker) * 1.4 + 0.4, 10, (int) (20 * end())));
                dust(feet, girth(attacker) + 0.4, 10);
            }
            // Une lueur verte monte des fissures
            if (!home.isEmpty()) {
                Vec3[] crack = home.get(random.nextInt(home.size()));
                Vec3 spot = crack[random.nextInt(crack.length)];
                add(Bit.sprite(Ink.GLOW, spot.add(0, 0.1, 0), random.nextInt(12, 20), random).color(GREEN, 0.75).size(0.2 * power, 0.02).speed(new Vec3(0, between(0.04, 0.08), 0)));
            }
        }
        if (lead && time >= charge && time < charge + 0.3F) {
            // Il s'élance vers la cible avec les fouets
            Nudge.tilt(attacker, side.reverse(), 9 * pulse(time, charge, 0.08, charge + 0.3, 0.15));
        }
        for (Root root : roots) {
            if (passed(root.born)) {
                born(root);
            }
            // Des feuilles poussent et tombent pendant qu'elle sort
            if (root.kind != Kind.CAGE && time > root.born && time < root.born + root.rise + 0.4F && random.nextInt(3) == 0) {
                add(Bit.sprite(Ink.LEAF, root.tip(time), random.nextInt(26, 40), random).speed(anywhere(0).scale(0.06)).fall(0.004, 0.9).turn(between(-0.3, 0.3)).size(0.22 * power, 0.18 * power).lit());
            }
        }
        if (passed(charge)) {
            furrow = furrow();
        }
        if (lead && furrow != null && time > charge && time < arrive()) {
            // La racine qui file sous terre : le sol éclate sur son passage
            Vec3 spot = along(furrow, (time - charge) / travel);
            add(Bit.cube(Ink.ROCK_CUBE, spot.add(0, 0.1, 0), random.nextInt(14, 24), random).speed(anywhere(0.6).scale(between(0.15, 0.25) * power)).fall(0.035, 0.97).floor(spot.y + 0.05).lit().size(between(0.1, 0.2) * power, 0.06));
            add(smoke(Look.NORMAL, spot.add(0, 0.15, 0), random.nextInt(10, 16)).speed(new Vec3(0, 0.04, 0)).size(0.35 * power, 0.8 * power));
            Shake.at(spot, 0.4);
        }
        if (passed(arrive())) {
            strike(time);
        }
        if (time > arrive() && time < arrive() + HOLD) {
            shiver(0.035);
        }
    }

    private void born(Root root) {
        if (root.kind == Kind.CAGE) {
            return;
        }
        debris(root.base, 7, 0.2 * power);
        dust(root.base, 0.7, 6);
        Shake.at(root.base, 0.6);
        add(new Mark(level, Ink.CRACK, null, root.base, 0.5 + root.radius, 4, (int) (20 * (end() - root.born))));
        if (root == roots.get(0) || root == roots.get(3)) {
            Voice.common("boom", root.base, 0.45F, 1.35F);
        }
    }

    private void strike(float time) {
        Vec3 spot = strikePoint();
        finale.strike(spot, time, 22);
        if (hit) {
            impact(Look.GRASS, spot, 2.2);
            knock(0.3);
        }
        Vec3 there = there();
        dust(there, girth(target) + 0.8, 14);
        for (int i = 0; i < 26; i++) {
            add(Bit.sprite(Ink.LEAF, spot.add(anywhere(-0.5).scale(0.4)), random.nextInt(24, 44), random).speed(anywhere(-0.2).scale(between(0.12, 0.3) * power)).fall(0.006, 0.9).turn(between(-0.4, 0.4)).size(0.26 * power, 0.2 * power).lit());
        }
        for (Root root : roots) {
            if (root.kind == Kind.CAGE) {
                debris(root.base, 6, 0.22 * power);
            }
        }
    }

    /** Le chemin de la racine qui file sous terre, de l'attaquant à la cible. */
    private Vec3[] furrow() {
        Vec3 from = feet.add(forward.scale(girth(attacker)));
        Vec3 to = there();
        Vec3[] path = new Vec3[8];
        for (int i = 0; i < path.length; i++) {
            double part = (double) i / (path.length - 1);
            Vec3 spot = from.lerp(to, part).add(side.scale(Math.sin(part * Math.PI * 2) * 0.35));
            path[i] = floorAt(spot).add(0, 0.04, 0);
        }
        return path;
    }

    private static Vec3 along(Vec3[] path, double part) {
        double at = Math.max(0, Math.min(0.999, part)) * (path.length - 1);
        int i = (int) at;
        return path[i].lerp(path[i + 1], at - i);
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (!lead) {
            return;
        }
        finale.draw(brush, time);
        // Les fissures sous l'attaquant brillent pendant qu'il appelle les racines
        glowCracks(brush, home, time / (0.6 * charge), 0.45 * pulse(time, 0.1, 0.3, charge + 0.3, 0.4), GREEN, 0.08 * power);
        if (furrow != null) {
            glowCracks(brush, List.<Vec3[]>of(furrow), (time - charge) / travel, 0.55 * pulse(time, charge, 0.05, arrive() + HOLD, 0.5), GREEN, 0.12 * power);
        }
        for (Root root : roots) {
            root.draw(brush, time);
        }
    }
}
