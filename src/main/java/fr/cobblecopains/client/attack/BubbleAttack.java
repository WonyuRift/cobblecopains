package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Écume : un nuage de bulles flotte jusqu'à la cible et éclate. Bulles d'O : un flot serré de bulles, plus vite. */
final class BubbleAttack extends VolleyAttack {
    /** Bulles d'O plutôt qu'Écume. */
    private final boolean beam;

    BubbleAttack(Setup setup, boolean beam) {
        super(setup, beam ? 30 : 18, beam ? 0.028F : 0.045F);
        this.beam = beam;
    }

    @Override
    protected void tick(float time) {
        if (time > 0.25F && time < charge) {
            gather(Look.WATER, mouth(), breath);
        }
        super.tick(time);
    }

    @Override
    protected Shot launch(int index) {
        Vec3 from = mouth();
        add(puff(Look.WATER, from, 8).speed(forward.scale(0.12).add(anywhere(-1).scale(0.05))).size(0.25 * power, 0.5 * power));
        return beam ? shot(index, from, between(0, 0.06), between(-0.02, 0.05)) : shot(index, from, between(0.02, 0.2), between(-0.02, 0.2));
    }

    @Override
    protected void trail(Shot shot, Vec3 at) {
        if (random.nextInt(4) == 0) {
            add(Bit.sprite(Ink.BUBBLE, at, 12, random).speed(new Vec3(0, 0.02, 0)).size(0.12 * power, 0.08 * power));
        }
    }

    @Override
    protected void land(Shot shot) {
        if (last(shot)) {
            impact(Look.WATER, shot.to, 1.2);
            return;
        }
        add(Bit.sprite(Ink.RING, shot.to, 5, random).color(0xD8F4FF, 1).size(0.4 * power, 0.9 * power));
        scatter(Look.WATER, shot.to, 2, 0.12 * power, 0.1 * power);
        knock(0.05);
    }

    @Override
    protected void draw(Brush brush, Shot shot, Vec3 at, Vec3 way, float time) {
        double wobble = (beam ? 0.06 : 0.12) * power;
        Vec3 place = at.add(side.scale(Math.sin(time * 9 + shot.index) * wobble)).add(0, Math.cos(time * 7 + shot.index * 2) * wobble, 0);
        double size = (0.4 + 0.28 * (shot.index * 7 % 5) / 4) * power;
        brush.bright().color(0x58B8FF, 0.35).sprite(Ink.GLOW, 0, place, size * 1.5, 0);
        brush.color(0xFFFFFF, 1).sprite(Ink.BUBBLE, 0, place, size * (1 + 0.08 * Math.sin(time * 16 + shot.index)), 0);
    }
}
