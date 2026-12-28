package fr.cobblecopains.client.attack;

import fr.cobblecopains.client.BattleCamera;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Tonnerre : il se ramasse, l'électricité l'enveloppe tout entier et des anneaux crépitent à ses pieds.
 * Puis il se redresse d'un coup : un gros éclair ramifié file vers la cible, d'autres le suivent,
 * et la cible reste prise dans une boule d'arcs électriques qui tournent autour d'elle.
 * Grand spectacle : le monde s'assombrit et le sol brûlé fume sous elle.
 */
final class ThunderboltAttack extends Attack {
    /** Combien de temps l'éclair reste, et la cible électrocutée après lui. */
    private static final float LAST = 0.6F;
    private static final float AFTER = 0.5F;

    private final Finale finale = new Finale(0x1A1A40, Zap.YELLOW, Zap.PALE);
    private boolean struck;

    ThunderboltAttack(Setup setup) {
        super(setup);
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + LAST + AFTER + 0.1F;
    }

    /** Ses joues, d'où part l'électricité. */
    private Vec3 cheek(int which) {
        return mouth().subtract(forward.scale(0.1 * breath)).add(side.scale(which * 0.16 * breath));
    }

    /** À quel point il est chargé, de 0 à 1. */
    private double charged(float time) {
        return ease((time - 0.15) / (charge - 0.25)) * (1 - ease((time - arrive() - 0.1) / 0.2));
    }

    @Override
    protected void tick(float time) {
        if (lead && time < end()) {
            BattleCamera.showSky(target.getBbHeight() + 1.5);
        }
        double charged = charged(time);
        if (lead && time < charge) {
            // Il se ramasse sur lui-même, l'électricité monte de ses pieds
            Nudge.swell(attacker, 0.06 * charged, -0.08 * charged);
            Nudge.move(attacker, side.scale(((int) (time * 20) % 2 == 0 ? 1 : -1) * 0.015 * breath * charged));
            if (random.nextInt(2) == 0) {
                Vec3 at = body(attacker, between(0, 1)).add(anywhere(-1).multiply(1, 0, 1).scale(girth(attacker) * 0.7));
                add(Bit.sprite(Ink.SPARK, at, random.nextInt(6, 10), random).speed(new Vec3(0, between(0.04, 0.1), 0)).color(random.nextBoolean() ? Zap.YELLOW : 0xFFFFFF, 1).size(0.25 * breath, 0.05));
            }
            Shake.at(body(attacker, 0), 0.08 + 0.15 * charged);
        }
        if (lead && time >= charge && time < arrive() + LAST) {
            // Il se redresse d'un coup et tremble sous la décharge
            double up = 1 - ease((time - charge) / 0.25);
            Nudge.move(attacker, new Vec3(0, 0.18 * breath * up, 0).add(side.scale(((int) (time * 20) % 2 == 0 ? 1 : -1) * 0.02 * breath)));
            Nudge.swell(attacker, -0.04 * up, 0.08 * up);
        }
        if (passed(charge)) {
            Shake.at(body(attacker, 0), 0.5);
            burst(cheek(0).lerp(mouth(), 0.5), Zap.YELLOW, 0.6 * breath);
        }
        if (!struck && time >= arrive()) {
            struck = true;
            Vec3 at = aim();
            Vec3 feet = ground(at);
            if (lead) {
                finale.strike(feet, time, 0);
            }
            if (hit) {
                impact(Look.ELECTRIC, at, 2.0);
                knock(0.15);
                add(new Mark(level, Ink.SCORCH, null, feet, girth(target) * 0.9 + 0.6 * power, 4, 90));
            } else {
                burst(at, Zap.YELLOW, 0.9 * power);
                add(new Mark(level, Ink.SCORCH, null, feet, 0.6 * power, 4, 70));
            }
            for (int i = 0; i < 20; i++) {
                add(Bit.sprite(Ink.SPARK, at, random.nextInt(8, 18), random).speed(anywhere(-0.3).scale(between(0.12, 0.3) * power)).fall(0.02, 0.9).color(i % 3 == 0 ? 0xFFFFFF : Zap.YELLOW, 1).size(0.32 * power, 0.06));
            }
        }
        if (time > arrive() && time < end() - 0.1F) {
            if (hit && time < arrive() + LAST + AFTER * 0.6F) {
                shiver(0.05);
            }
            if (random.nextInt(3) == 0) {
                // Le sol brûlé fume
                Vec3 feet = ground(aim());
                add(smoke(Look.ELECTRIC, feet.add(anywhere(-1).multiply(1, 0, 1).scale(girth(target) * 0.8)).add(0, 0.1, 0), random.nextInt(20, 30)).color(0x3A3A48, 0.7).speed(new Vec3(0, 0.03, 0)).size(0.4 * power, 0.9 * power));
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (lead) {
            finale.draw(brush, time);
        }
        double charged = charged(time);
        if (lead && charged > 0) {
            // L'électricité l'enveloppe : une lueur, des arcs sur tout son corps, des anneaux à ses pieds
            Vec3 middle = shown(attacker, 0.5, brush);
            Vec3 feet = shown(attacker, 0, brush);
            double size = girth(attacker);
            brush.bright().color(Zap.YELLOW, 0.22 * charged).sprite(Ink.GLOW, 0, brush.closer(middle, size * 0.6), size * 2.2 + 0.2 * Math.sin(time * 40), 0);
            brush.color(Zap.PALE, 0.22 * charged).bubble(Ink.HALO, middle, size * 0.95, attacker.getBbHeight() * 0.7, 1, 3, time * 4);
            Zap.crackle(brush, middle, size * 0.8, 3, 0.05 * breath, charged, Zap.YELLOW, Zap.flicker(time, 1));
            for (int i = 0; i < 2; i++) {
                double far = size * (0.9 + 0.5 * i) * (0.6 + 0.4 * charged);
                Zap.ring(brush, feet.add(0, 0.08 + 0.1 * i, 0), far, 0.06 * breath, charged, Zap.YELLOW, Zap.flicker(time, 10 + i));
            }
            for (int which = -1; which <= 1; which += 2) {
                Vec3 cheek = brush.closer(cheek(which), 0.1);
                brush.bright().color(Zap.YELLOW, 0.7 * charged).sprite(Ink.GLOW, 0, cheek, 0.6 * breath, 0);
            }
        }
        double shown = pulse(time, charge, 0.04, arrive() + LAST, 0.12);
        if (shown > 0) {
            // Le gros éclair, deux plus fins autour, et des branches qui partent vers le sol
            Vec3 from = mouth();
            Vec3 to = from.lerp(aim(), ease((time - charge) / Math.max(travel, 0.05)));
            double length = from.distanceTo(to);
            RandomSource shape = RandomSource.create(Zap.flicker(time, 40));
            Vec3[] main = Zap.path(from, to, Math.max(4, (int) (length * 3)), Math.min(0.5, 0.12 * length), shape.nextLong());
            Zap.draw(brush, main, 0.34 * power, shown, Zap.YELLOW);
            for (int k = 0; k < 2; k++) {
                Zap.bolt(brush, from, to, 0.14 * power, shown, Zap.YELLOW, Zap.flicker(time, 41 + k));
            }
            for (int k = 0; k < 3 && main.length > 4; k++) {
                Vec3 start = main[1 + shape.nextInt(main.length - 2)];
                Vec3 way = new Vec3(shape.nextDouble() - 0.5, -0.6 - 0.4 * shape.nextDouble(), shape.nextDouble() - 0.5).normalize();
                Zap.bolt(brush, start, start.add(way.scale((0.6 + 0.6 * shape.nextDouble()) * power)), 0.1 * power, shown, Zap.YELLOW, shape.nextLong());
            }
            brush.bright().color(Zap.YELLOW, 0.5 * shown).sprite(Ink.GLOW, 0, brush.closer(from, 0.2), 1.2 * breath, 0);
        }
        double caught = pulse(time, arrive(), 0.05, end() - 0.1, 0.25);
        if (caught > 0 && hit) {
            // La cible est prise dans une boule d'arcs qui tournent
            Vec3 middle = shown(target, 0.5, brush);
            double size = girth(target) * 0.9 + 0.3;
            brush.bright().color(Zap.YELLOW, 0.4 * caught).sprite(Ink.GLOW, 0, brush.closer(middle, size * 0.5), size * 3, 0);
            brush.color(Zap.PALE, 0.18 * caught).bubble(Ink.HALO, middle, size, Math.max(size, target.getBbHeight() * 0.6), 1, 3, -time * 5);
            for (int i = 0; i < 3; i++) {
                double tilt = time * (4 + i) + i * 2.1;
                Vec3 center = shown(target, 0.2 + 0.3 * i, brush);
                Zap.ring(brush, center.add(Math.cos(tilt) * 0.05, 0, Math.sin(tilt) * 0.05), size * (1 - 0.15 * Math.abs(i - 1)), 0.07 * power, caught, Zap.YELLOW, Zap.flicker(time, 50 + i));
            }
            Zap.crackle(brush, middle, size * 0.8, 4, 0.06 * power, caught, Zap.YELLOW, Zap.flicker(time, 60));
        }
    }
}
