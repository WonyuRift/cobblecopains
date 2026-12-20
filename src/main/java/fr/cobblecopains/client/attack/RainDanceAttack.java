package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Danse Pluie : des gouttes montent vers le ciel, des nuages se forment et l'averse tombe sur tout le terrain. */
final class RainDanceAttack extends Attack {
    private static final float RAIN = 2.2F;
    private static final double REACH = 7;
    private static final double SKY = 6.5;

    RainDanceAttack(Setup setup) {
        super(setup);
    }

    @Override
    protected float end() {
        return charge + travel + RAIN;
    }

    /** Un point au hasard au-dessus du combat. */
    private Vec3 sky(double height) {
        double angle = between(0, Math.PI * 2);
        double far = REACH * Math.sqrt(between(0, 1));
        return body(attacker, 0).add(forward.scale(3)).add(Math.cos(angle) * far, height, Math.sin(angle) * far);
    }

    @Override
    protected void tick(float time) {
        Vec3 feet = body(attacker, 0);
        double far = girth(attacker);
        if (time > 0.2F && time < charge + travel) {
            for (int i = 0; i < 3; i++) {
                double angle = between(0, Math.PI * 2);
                add(shard(Look.WATER, feet.add(Math.cos(angle) * far, between(0, 0.5), Math.sin(angle) * far), 24).speed(new Vec3(0, 0.17, 0)).whirl(feet, 0.22).size(0.16 * breath, 0.1 * breath));
            }
        }
        if (time > charge && time < charge + 0.8F) {
            for (int i = 0; i < 2; i++) {
                add(Bit.sprite(Ink.PUFF, sky(SKY + between(0, 0.8)), 62, random).speed(new Vec3(between(-0.01, 0.01), 0, between(-0.01, 0.01))).color(i == 0 ? 0x5A6470 : 0x7A8692, 0.95).lit().size(2.2, 4));
            }
        }
        if (time > charge + travel && time < end() - 0.4F) {
            for (int i = 0; i < 16; i++) {
                Vec3 drop = sky(SKY);
                double fall = drop.y - groundBelow(level, drop);
                int life = (int) Math.clamp(fall / 0.75, 3, 12);
                add(Bit.sprite(Ink.RAIN, drop, life, random).speed(new Vec3(0, -0.75, 0)).lit().size(0.55, 0.55));
                if (i < 4) {
                    Vec3 ground = sky(0.5);
                    add(puff(Look.WATER, new Vec3(ground.x, groundBelow(level, ground.add(0, 1, 0)) + 0.1, ground.z), 7).size(0.12, 0.4));
                }
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        double shown = pulse(time, 0.2, 0.4, charge + travel + 0.4, 0.4);
        Vec3 feet = body(attacker, 0);
        double far = girth(attacker);
        brush.bright().color(Look.WATER.glow, 0.5 * shown).sprite(Ink.GLOW, 0, body(attacker, 0.5), far * 3.4, 0);
        for (int i = 0; i < 2; i++) {
            brush.color(0xFFFFFF, 0.7 * shown).band(Ink.STREAM, feet.add(0, attacker.getBbHeight() * (0.2 + 0.5 * i), 0), far, far * 1.1, 0.3 * breath, 5, time * (i == 0 ? 0.9 : -0.9));
        }
    }
}
