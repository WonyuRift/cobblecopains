package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Frappe Psy : le monde se teinte de violet, il s'élève, des éclats d'esprit encerclent la cible, la soulèvent, puis s'écrasent tous ensemble sur elle. */
final class PsystrikeAttack extends Attack {
    private static final int PINK = 0xFF70C8;
    private static final int VIOLET = 0xB080FF;
    private static final int BLUE = 0x8CB0FF;
    private static final int SHARDS = 12;
    /** Les éclats se referment sur elle en si peu de temps. */
    private static final float CLOSE = 0.22F;
    private static final float AFTER = 1.4F;

    private final Vec3 middle;
    /** La distance des éclats à la cible. */
    private final double far;
    private List<Vec3[]> cracks = List.of();
    private boolean struck;

    PsystrikeAttack(Setup setup) {
        super(setup);
        this.middle = hit ? body(target, 0.5) : aim();
        this.far = (hit ? girth(target) : 0.5) * 1.5 + 0.7 * power;
    }

    /** Le moment du choc. */
    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + AFTER;
    }

    /** Combien il est monté dans les airs. */
    private double rise(float time) {
        return 0.45 * breath * ease(time / 0.8) * (1 - ease((time - arrive() - 0.2) / 0.6));
    }

    /** Combien la cible est soulevée : de plus en plus, puis elle retombe d'un coup. */
    private double lifted(float time) {
        return time < arrive() ? 0.4 * power * ease((time - charge) / travel) : 0;
    }

    @Override
    protected void tick(float time) {
        if (time < arrive() + 0.8F) {
            Nudge.move(attacker, new Vec3(0, rise(time), 0));
        }
        if (lead && time > 0.1F && time < arrive()) {
            // L'esprit monte de lui
            Vec3 at = body(attacker, between(0, 1)).add(anywhere(-0.2).multiply(1, 0, 1).scale(girth(attacker) * 0.8)).add(0, rise(time), 0);
            add(Bit.sprite(Ink.SPARK, at, random.nextInt(10, 16), random).speed(new Vec3(0, between(0.04, 0.09), 0)).color(random.nextBoolean() ? PINK : BLUE, 1).size(0.28 * breath, 0.05));
        }
        if (hit && time > charge && time < arrive()) {
            Nudge.move(target, new Vec3(0, lifted(time), 0));
            shiver(0.015);
        }
        if (!struck && time >= arrive()) {
            struck = true;
            strike();
        }
        float since = time - arrive();
        if (since > 0 && since < 0.45F) {
            shiver(0.06);
        }
        if (since > 0.1F && since < AFTER - 0.3F && random.nextInt(2) == 0) {
            Vec3 at = ground(middle).add(anywhere(0).multiply(1, 0, 1).normalize().scale(between(0.3, 1.8) * power));
            add(Bit.sprite(Ink.SPARK, at, random.nextInt(14, 24), random).speed(new Vec3(0, between(0.03, 0.08), 0)).color(random.nextBoolean() ? PINK : VIOLET, 1).size(0.3 * power, 0.05));
        }
    }

    private void strike() {
        Vec3 ground = ground(middle);
        Shake.at(middle, hit ? 2.2 : 1.4);
        knock(0.3);
        add(Bit.sprite(Ink.FLASH, middle, 6, random).color(0xFFFFFF, 1).size(2.2 * power, 0.5));
        add(new Mark(level, Ink.CRACK, null, ground, 1.4 * power + (hit ? target.getBbWidth() * 0.4 : 0), 3, 100));
        debris(ground, 16, 0.32 * power);
        dust(ground, 1.6 * power, 18);
        for (int i = 0; i < 24; i++) {
            add(Bit.sprite(Ink.SPARK, middle, random.nextInt(10, 20), random).speed(anywhere(-0.4).scale(between(0.15, 0.35) * power)).fall(0.005, 0.9).color(i % 3 == 0 ? 0xFFFFFF : i % 2 == 0 ? PINK : BLUE, 1).size(0.36 * power, 0.06));
        }
        cracks = cracks(ground, 10, 2.8 * power);
    }

    @Override
    protected void draw(Brush brush, float time) {
        float since = time - arrive();
        double boom = pulse(since, -0.02, 0.03, 0.3, 0.2);
        dim(brush, 0x14062A, 0.5 * pulse(time, 0.1, 0.6, end(), 0.6) * (1 - 0.4 * boom));
        flash(brush, 0xFFE0FF, 0.35 * boom);
        mind(brush, time);
        shards(brush, time);
        if (since < 0) {
            return;
        }
        Vec3 ground = ground(middle);
        Vec3 center = brush.closer(hit ? shown(target, 0.5, brush) : middle, 0.2);
        // Une sphère d'esprit éclate et s'ouvre
        double grown = ease(since / 0.45);
        double fading = pulse(since, 0, 0.03, 0.8, 0.45);
        brush.bright().color(VIOLET, 0.45 * fading).bubble(Ink.HALO, center, far * (0.3 + 0.8 * grown), far * (0.3 + 0.8 * grown), 1, 4, time * 2);
        brush.color(PINK, 0.35 * fading * (1 - grown)).bubble(Ink.HALO, center, far * (0.2 + 0.6 * grown), far * (0.2 + 0.6 * grown), 1, 3, -time * 3);
        brush.color(0xFFE8FF, 0.8 * boom).sprite(Ink.GLOW, 0, center, far * 3, 0);
        for (int k = 0; k < 3; k++) {
            double tilt = k * 1.05 + 0.3;
            Vec3 a = new Vec3(Math.cos(tilt), 0, Math.sin(tilt));
            brush.color(k == 1 ? PINK : BLUE, 0.85 * fading * (1 - grown)).hoop(Ink.HALO, center, a, new Vec3(0, 1, 0).add(a.scale(0.3 * k)).normalize(), far * (0.4 + 1.3 * grown), 0.07 * power, 1.5, time * 4);
        }
        // Une colonne de lumière monte d'elle
        double pillar = pulse(since, 0, 0.05, 0.5, 0.3);
        if (pillar > 0) {
            brush.color(PINK, 0.6 * pillar).crossed(Ink.RAY, 0, ground, ground.add(0, 5 * power, 0), 1.6 * power * pillar, time * 2);
        }
        shockwave(brush, ground, since / 0.5, 4.5 * power, PINK);
        glowCracks(brush, cracks, since / 0.25, pulse(since, 0, 0.05, AFTER - 0.2, 0.5), VIOLET, 0.2 * power);
    }

    /** Son esprit : une aura, des ondes qui partent de lui, ses yeux qui brillent. */
    private void mind(Brush brush, float time) {
        double shown = pulse(time, 0.1, 0.4, arrive() + 0.3, 0.3);
        if (!lead || shown <= 0) {
            return;
        }
        aura(brush, VIOLET, shown, time);
        Vec3 body = shown(attacker, 0.5, brush);
        for (int k = 0; k < 2; k++) {
            double wave = (time * 2.2 + k * 0.5) % 1;
            double radius = girth(attacker) * (0.5 + 0.7 * wave);
            brush.bright().color(k == 0 ? PINK : BLUE, 0.3 * shown * (1 - wave)).bubble(Ink.HALO, body, radius, radius, 1, 3, time);
        }
        Vec3 eyes = brush.closer(mouth().add(0, rise(time), 0), 0.15);
        brush.bright().color(BLUE, 0.8 * shown).sprite(Ink.GLOW, 0, eyes, 0.9 * breath, 0);
        brush.color(0xFFFFFF, shown).sprite(Ink.FLASH, 0, eyes, 0.4 * breath, time * 6);
    }

    /** Les éclats apparaissent un à un autour d'elle, tournent, la tiennent, puis se referment sur elle. */
    private void shards(Brush brush, float time) {
        Vec3 center = hit ? shown(target, 0.5, brush) : middle;
        for (int i = 0; i < SHARDS; i++) {
            float born = charge - 0.15F + i * 0.06F;
            double shown = pulse(time, born, 0.12, arrive(), 0.02);
            if (shown <= 0) {
                continue;
            }
            double closing = ease((time - arrive() + CLOSE) / CLOSE);
            double spin = i * 2.39996 + time * (1.2 + 0.8 * ease((time - charge) / travel));
            double height = (i % 3 - 1) * 0.55 + 0.15 * Math.sin(time * 3 + i);
            double radius = far * (1.05 - 0.2 * ease((time - charge) / travel)) * (1 - closing);
            Vec3 at = center.add(Math.cos(spin) * radius * Math.sqrt(1 - Math.min(0.8, height * height)), height * far * (1 - closing), Math.sin(spin) * radius * Math.sqrt(1 - Math.min(0.8, height * height)));
            int rgb = i % 2 == 0 ? PINK : BLUE;
            if (time - born < 0.15) {
                // Il naît dans un petit anneau
                brush.bright().color(rgb, 0.8 * (1 - (time - born) / 0.15)).sprite(Ink.RING, 0, at, 0.9 * power * (time - born) / 0.15 + 0.2, 0);
            }
            brush.bright().color(rgb, 0.55 * shown).sprite(Ink.GLOW, 0, at, 1.1 * power, 0);
            brush.color(Limb.mix(rgb, 0xFFFFFF, 0.4), shown).bubble(Ink.BEAM_CORE, at, 0.15 * power * shown, 0.24 * power * shown, 1, 2, time * 3 + i);
            brush.color(0xFFFFFF, shown).sprite(Ink.FLASH, 0, at, 0.4 * power, (float) (time * 8 + i));
            // Un fil d'esprit la retient
            brush.color(rgb, 0.25 * shown * (1 - closing)).tube(Ink.HALO, new Vec3[]{at, at.lerp(center, 0.5), center}, new double[]{0.05 * power, 0.03 * power, 0.02 * power}, 5, 1, 0);
            if (closing > 0) {
                brush.color(rgb, 0.7 * shown).streak(Ink.HALO, at, at.add(at.subtract(center).normalize().scale(far * 0.6)), 0.3 * power);
            }
        }
        double grip = pulse(time, charge, 0.3, arrive(), 0.05);
        if (grip > 0) {
            brush.bright().color(PINK, 0.25 * grip).bubble(Ink.HALO, center, far * 0.55, far * 0.55, 1, 3, time * 2);
        }
    }
}
