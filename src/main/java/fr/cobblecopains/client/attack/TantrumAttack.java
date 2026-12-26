package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Trépignement : fou de rage, il court jusqu'à la cible et piétine le sol, trois fois de plus en plus fort. */
final class TantrumAttack extends RushAttack {
    private static final int STOMPS = 3;
    private static final float GAP = 0.24F;

    private int stomped;

    TantrumAttack(Setup setup) {
        super(setup, STOMPS * GAP);
    }

    private float stomp(int i) {
        return strike() + i * GAP;
    }

    @Override
    protected void windup(float time) {
        super.windup(time);
        if (time < 0.2F) {
            return;
        }
        // Il trépigne sur place, la fumée lui sort de la tête
        Nudge.move(attacker, new Vec3(0, 0.18 * breath * Math.abs(Math.sin(time * 14)), 0));
        Nudge.tilt(attacker, forward, 9 * Math.sin(time * 14));
        Vec3 head = body(attacker, 1).add(side.scale((random.nextBoolean() ? 1 : -1) * 0.25 * breath));
        add(smoke(Look.RAGE, head, 14).speed(new Vec3(0, 0.08, 0)).size(0.28 * breath, 0.75 * breath));
    }

    @Override
    protected void land(Vec3 at) { }

    @Override
    protected void tick(float time) {
        super.tick(time);
        if (time < strike()) {
            return;
        }
        double part = (time - strike()) / GAP;
        if (part < STOMPS - 1) {
            // Un petit bond entre deux coups de pied
            Nudge.move(attacker, new Vec3(0, (0.55 + 0.2 * Math.floor(part)) * breath * Math.sin(Math.PI * (part % 1)), 0));
            Nudge.tilt(attacker, forward, ((int) part % 2 == 0 ? 12 : -12) * Math.sin(Math.PI * (part % 1)));
        }
        while (stomped < STOMPS && time >= stomp(stomped)) {
            stomped++;
            boolean last = stomped == STOMPS;
            Vec3 feet = placed(time, 0).add(forward.scale(attacker.getBbWidth() * 0.4));
            Vec3 ground = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
            Shake.at(ground, 0.6 + 0.35 * stomped);
            dust(ground, (0.6 + 0.3 * stomped) * power, 12);
            add(new Mark(level, Ink.CRACK, null, ground, (0.5 + 0.35 * stomped) * power, 4, 80));
            for (int i = 0; i < 5 + 3 * stomped; i++) {
                add(Bit.cube(i % 2 == 0 ? Ink.MUD_CUBE : Ink.ROCK_CUBE, ground.add(0, 0.15, 0), random.nextInt(18, 30), random).speed(anywhere(0.3).scale(between(0.12, 0.24) * power)).fall(0.035, 0.97).floor(ground.y + 0.05).lit().size(between(0.14, 0.28) * power, 0.06));
            }
            if (hit) {
                impact(Look.MUD, body(target, 0.35), last ? 1.7 : 0.8);
            }
        }
        if (hit && time < stomp(STOMPS - 1) + 0.3F) {
            // La cible saute à chaque secousse
            Nudge.move(target, new Vec3(0, 0.3 * power * Math.abs(Math.sin(Math.PI * part)), 0));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        aura(brush, 0xFF5038, pulse(time, 0.2, 0.3, stomp(STOMPS - 1) + 0.2, 0.2), time);
        for (int i = 0; i < STOMPS; i++) {
            double done = (time - stomp(i)) / 0.4;
            if (done > 0 && done < 1) {
                Vec3 feet = placed(stomp(i), 0).add(forward.scale(attacker.getBbWidth() * 0.4));
                double radius = 0.4 + (1 + 0.6 * i) * ease(done) * power;
                brush.bright().color(0xF0C890, 1 - done).band(Ink.BEAM, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)) + 0.06, feet.z), radius, radius * 1.08, 0.3 * power * (1 - done), 8, 0);
            }
        }
    }
}
