package fr.cobblecopains.client.attack;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Danse Pluie : des gouttes montent vers le ciel, de lourds nuages noirs se forment, un éclair claque et une averse battante tombe sur tout le terrain. */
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

    private boolean soaked;
    /** L'éclair qui ouvre l'averse. */
    private Vec3 bolt;
    private float boltAt;
    private long boltSeed;

    @Override
    protected void tick(float time) {
        if (lead && !soaked && time > charge + travel + 0.4F) {
            // Des flaques se forment sur le terrain
            soaked = true;
            for (int i = 0; i < 7; i++) {
                Vec3 spot = sky(0);
                Vec3 floor = new Vec3(spot.x, groundBelow(level, spot.add(0, 2, 0)), spot.z);
                add(new Mark(level, Ink.PUDDLE, null, floor, between(0.8, 1.6), 10, (int) (20 * (end() - time)) + 10));
            }
        }
        Vec3 feet = body(attacker, 0);
        double far = girth(attacker);
        if (time > 0.2F && time < charge + travel) {
            for (int i = 0; i < 3; i++) {
                double angle = between(0, Math.PI * 2);
                add(shard(Look.WATER, feet.add(Math.cos(angle) * far, between(0, 0.5), Math.sin(angle) * far), 24).speed(new Vec3(0, 0.17, 0)).whirl(feet, 0.22).size(0.16 * breath, 0.1 * breath));
            }
        }
        if (time > charge && time < charge + 0.9F) {
            // De lourds nuages noirs roulent au-dessus du combat
            for (int i = 0; i < 3; i++) {
                add(Bit.sprite(Ink.PUFF, sky(SKY + between(0, 0.8)), 62, random).speed(side.scale(0.04).add(between(-0.01, 0.01), 0, between(-0.01, 0.01))).color(i == 0 ? 0x3A424C : 0x5A6470, 0.95).lit().size(2.2, 4.5));
            }
        }
        if (lead && bolt == null && time >= charge + travel + 0.15F) {
            // Un éclair claque et ouvre l'averse
            Vec3 spot = sky(0);
            bolt = new Vec3(spot.x, groundBelow(level, spot.add(0, 2, 0)) + 0.05, spot.z);
            boltAt = time;
            boltSeed = random.nextLong();
            add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, bolt, 1.3, 4, (int) (20 * (end() - time)) + 20));
            for (int i = 0; i < 10; i++) {
                add(Bit.cube(Ink.DUST_CUBE, bolt.add(0, 0.1, 0), 24, random).speed(new Vec3(between(-0.12, 0.12), between(0.2, 0.35), between(-0.12, 0.12))).fall(0.04, 0.97).floor(bolt.y + 0.05).color(0x5A4A3A, 1).lit().size(0.1, 0.08));
            }
            add(Bit.sprite(Ink.PUFF, bolt.add(0, 0.4, 0), 30, random).speed(new Vec3(0, 0.05, 0)).color(0x5A5A60, 0.6).lit().size(0.8, 2.6));
            Shake.at(bolt, 1.4);
            level.playLocalSound(bolt.x, bolt.y, bolt.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.WEATHER, 0.6F, 0.9F, false);
            level.playLocalSound(bolt.x, bolt.y, bolt.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 0.4F, 0.9F, false);
        }
        if (time > charge + travel && time < end() - 0.4F) {
            // Une averse battante, penchée par le vent
            Vec3 slant = side.scale(0.2);
            for (int i = 0; i < 34; i++) {
                Vec3 drop = sky(SKY);
                double fall = drop.y - groundBelow(level, drop);
                int life = (int) Math.clamp(fall / 1.2, 3, 10);
                add(Bit.sprite(Ink.RAIN, drop.subtract(slant.scale(life)), life, random).speed(new Vec3(slant.x, -1.2, slant.z)).lit().size(0.6, 0.6));
                if (i < 8) {
                    Vec3 ground = sky(0.5);
                    add(puff(Look.WATER, new Vec3(ground.x, groundBelow(level, ground.add(0, 1, 0)) + 0.1, ground.z), 7).size(0.12, 0.45));
                }
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (bolt != null && time - boltAt < 0.45F) {
            // L'éclair et son flash
            double flash = 1 - (time - boltAt) / 0.45;
            Vec3 top = bolt.add(side.scale(-1.5)).add(0, SKY + 0.6, 0);
            Zap.bolt(brush, top, bolt, 0.35, flash, 0xE8F0FF, boltSeed);
            brush.bright().color(0xD8E8FF, 0.8 * flash).sprite(Ink.GLOW, 0, bolt.add(0, 0.3, 0), 4, 0);
            brush.color(0xD8E8FF, 0.5 * flash).sprite(Ink.GLOW, 0, top, 8, 0);
            brush.veil(0xEEF4FF, 0.45 * flash);
        }
        double shown = pulse(time, 0.2, 0.4, charge + travel + 0.4, 0.4);
        Vec3 feet = body(attacker, 0);
        double far = girth(attacker);
        brush.bright().color(Look.WATER.glow, 0.5 * shown).sprite(Ink.GLOW, 0, body(attacker, 0.5), far * 3.4, 0);
        for (int i = 0; i < 2; i++) {
            brush.color(0xFFFFFF, 0.7 * shown).band(Ink.STREAM, feet.add(0, attacker.getBbHeight() * (0.2 + 0.5 * i), 0), far, far * 1.1, 0.3 * breath, 5, time * (i == 0 ? 0.9 : -0.9));
        }
    }
}
