package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Explosion et Destruction : il se met à briller, tremble, gonfle, puis explose ; Destruction est plus petite. Explo-Brume : la même, en brume rose. */
final class ExplosionAttack extends Attack {
    private static final float SHOW = 1.1F;
    private static final int STEPS = 12;

    /** Le rayon de la boule de feu. */
    private final double wide;
    /** Explo-Brume : brume rose, pétales et étoiles, sans feu ni brûlure. */
    private final boolean misty;
    private boolean blown;
    private boolean reached;
    /** Grand spectacle : le monde s'assombrit, puis l'explosion fend le sol. */
    private final Finale finale;

    ExplosionAttack(Setup setup) {
        this(setup, 1);
    }

    /** scale : 1 pour Explosion, moins pour Destruction. */
    ExplosionAttack(Setup setup, double scale) {
        this(setup, scale, false);
    }

    ExplosionAttack(Setup setup, double scale, boolean misty) {
        super(setup);
        this.wide = (Math.min(body(attacker, 0).distanceTo(body(target, 0)) * 0.75, 4.5) + girth(attacker) * 0.4) * scale;
        this.misty = misty;
        this.finale = misty ? new Finale(0x1C0816, 0xFF9CD8, 0xFFF0FA) : new Finale(0x200800, 0xFF7A20, 0xFFF0C8);
    }

    private Look look() {
        return misty ? Look.PETAL : Look.FIRE;
    }

    @Override
    protected float end() {
        return charge + SHOW;
    }

    @Override
    protected void tick(float time) {
        Vec3 middle = body(attacker, 0.5);
        if (lead && time > 0.15F && time < charge) {
            // Il gonfle par à-coups, de plus en plus vite
            double near = time / charge;
            double beat = 0.5 + 0.5 * Math.sin(time * time * 26);
            Nudge.swell(attacker, 0.3 * near * near + 0.06 * beat * near, 0.2 * near * near + 0.06 * beat * near);
            Nudge.move(attacker, side.scale((random.nextBoolean() ? 1 : -1) * 0.05 * breath * near));
            Shake.at(middle, 0.4 * near);
            gather(look(), middle, 1.5 * breath);
            if (random.nextInt(2) == 0) {
                add(Bit.sprite(misty ? Ink.STAR : Ink.SPARK, middle.add(anywhere(-0.5).scale(girth(attacker))), 10, random).speed(anywhere(0).scale(0.1)).color(misty ? 0xFFD0F0 : 0xFFF0A0, 1).size(0.36 * breath, 0.1));
            }
        }
        if (lead && !blown && time >= charge) {
            blown = true;
            boom(middle);
            finale.strike(body(attacker, 0), time, misty ? 0 : 18);
        }
        if (lead && blown && time < charge + 0.7F) {
            // Un champignon de fumée (ou de brume) monte
            for (int i = 0; i < 3; i++) {
                double angle = between(0, Math.PI * 2);
                Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                add(smoke(look(), middle.add(out.scale(wide * between(0, 0.5))), random.nextInt(24, 38)).speed(out.scale(0.03).add(0, between(0.08, 0.2), 0)).fall(-0.001, 0.95).size(0.9 * power, 2.4 * power));
            }
        }
        if (!reached && time >= charge + travel) {
            reached = true;
            if (hit) {
                impact(look(), aim(), 2.2);
            }
        }
        if (reached && hit && time < charge + travel + 0.5F) {
            shiver(0.07);
        }
    }

    private void boom(Vec3 middle) {
        Vec3 feet = body(attacker, 0);
        Shake.at(middle, 2.6);
        burst(middle, misty ? 0xFFD0EC : 0xFFE0A0, wide * 1.6);
        add(Bit.sprite(Ink.RING, middle, 11, random).color(misty ? 0xFFE8F6 : 0xFFFFFF, 1).size(wide * 0.6, wide * 4));
        if (misty) {
            // Des pétales et des étoiles volent partout
            for (int i = 0; i < 30; i++) {
                add(Bit.flat(Ink.PETAL, middle, random.nextInt(30, 46), random).speed(anywhere(0).scale(between(0.15, 0.35) * power)).fall(0.004, 0.95).floor(feet.y + 0.05).lit().size(between(0.2, 0.36) * power, 0.12));
            }
            for (int i = 0; i < 14; i++) {
                add(Bit.sprite(Ink.STAR, middle, random.nextInt(14, 24), random).speed(anywhere(0).scale(between(0.12, 0.3) * power)).fall(0.005, 0.9).color(i % 2 == 0 ? 0xFFFFFF : 0xFFB0E0, 1).size(0.4 * power, 0.08));
            }
            return;
        }
        add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, feet, wide * 0.8, 5, 120));
        add(new Mark(level, Ink.CRACK, null, feet, wide * 0.95, 4, 120));
        dust(feet, wide * 0.9, 18);
        dust(feet, wide * 1.6, 18);
        for (int i = 0; i < 26; i++) {
            add(Bit.cube(i % 3 == 0 ? Ink.FIRE_CUBE : i % 3 == 1 ? Ink.ROCK_CUBE : Ink.MUD_CUBE, middle, random.nextInt(24, 40), random).speed(anywhere(0).scale(between(0.2, 0.45) * power)).fall(0.03, 0.97).floor(feet.y + 0.05).lit().size(between(0.18, 0.4) * power, 0.06));
        }
        fires(Ink.FLAME, feet, wide * 0.6, 12);
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (!lead) {
            return;
        }
        finale.draw(brush, time);
        Vec3 middle = shown(attacker, 0.5, brush);
        if (time < charge) {
            // Il devient blanc (ou rose), par éclairs
            double near = ease(time / charge);
            double beat = 0.5 + 0.5 * Math.sin(time * time * 26);
            brush.bright().color(misty ? 0xFFD8F0 : 0xFFF4D0, near * (0.3 + 0.7 * beat)).sprite(Ink.GLOW, 0, brush.closer(middle, girth(attacker)), girth(attacker) * (2 + 2 * near), 0);
            brush.color(0xFFFFFF, near * beat).sprite(Ink.FLASH, 0, brush.closer(middle, girth(attacker)), girth(attacker) * 1.6 * near, time * 3);
            return;
        }
        double since = time - charge;
        Vec3 heart = body(attacker, 0.5);
        double size = wide * ease(since / 0.16) * ease((0.75 - since) / 0.45);
        if (size > 0.05) {
            if (misty) {
                // Une boule de brume, blanche au cœur, rose autour
                ball(brush, Ink.BEAM_CORE, 0xFFF4FA, heart, size * 0.8, time);
                ball(brush, Ink.HALO, 0xFF9CD8, heart, size, -time);
            } else {
                // Une boule de feu, dorée au cœur
                ball(brush, Ink.FIRE_CORE, 0xFFE8B0, heart, size * 0.8, time);
                ball(brush, Ink.FIRE_STREAM, 0xFFFFFF, heart, size, -time);
            }
        }
        for (int i = 0; i < 3; i++) {
            double done = (since - i * 0.09) / 0.55;
            if (done > 0 && done < 1) {
                double radius = wide * (0.4 + 1.6 * ease(done));
                brush.bright().color(i == 0 ? 0xFFFFFF : misty ? 0xFFA8DC : 0xFFB060, 1 - done).band(Ink.BEAM, body(attacker, 0).add(0, 0.06, 0), radius, radius * 1.05, 0.6 * power * (1 - done), 10, 0);
            }
        }
    }

    private static void ball(Brush brush, Ink ink, int rgb, Vec3 heart, double size, float time) {
        Vec3[] path = new Vec3[STEPS + 1];
        double[] radius = new double[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double angle = Math.PI * i / STEPS;
            path[i] = heart.add(0, -Math.cos(angle) * size, 0);
            radius[i] = Math.sin(angle) * size * (1 + 0.05 * Math.sin(i * 2.3 + time * 26));
        }
        radius[0] = 0;
        radius[STEPS] = 0;
        brush.bright().color(rgb, 0.85).tube(ink, path, radius, 14, 3, -time * 3, 4, time);
    }
}
