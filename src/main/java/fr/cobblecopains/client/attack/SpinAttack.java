package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Tour Rapide et Danse Fleurs : l'attaquant tourne comme une toupie et emporte sa cible dans le tourbillon. */
final class SpinAttack extends RushAttack {
    /** Degrés par seconde. */
    private static final double SPEED = 1100;
    private static final float START = 0.35F;

    private final Look look;
    private final int hits;
    private int struck;
    /** Danse Fleurs, grand spectacle : le monde rosit, et le dernier coup fend le sol. Null pour les autres. */
    private final Finale finale;

    SpinAttack(Setup setup, Look look, int hits) {
        super(setup, hits * 0.16F);
        this.look = look;
        this.hits = hits;
        this.finale = look == Look.PETAL ? new Finale(0x140410, 0xFF9CD8, 0xFFF0FA) : null;
    }

    private boolean petals() {
        return look == Look.PETAL;
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        float stop = end() - 0.05F;
        if (time > START && time < stop) {
            // Il prend de la vitesse, et finit face à sa cible
            double turns = Math.round(SPEED / 360 * (stop - START));
            Nudge.turn(attacker, turns * 360 * Math.pow((time - START) / (stop - START), 1.4) + 0.01);
            Vec3 feet = attacker.position();
            for (int i = 0; i < (petals() ? 4 : 1); i++) {
                double angle = between(0, Math.PI * 2);
                Vec3 spot = feet.add(Math.cos(angle) * bulk * 0.8, between(0, 1.1) * attacker.getBbHeight(), Math.sin(angle) * bulk * 0.8);
                Bit bit = petals() ? shard(look, spot, random.nextInt(12, 22)).size(0.34 * breath, 0.22 * breath) : smoke(look, spot, 10).size(0.2 * breath, 0.5 * breath);
                add(bit.speed(new Vec3(0, petals() ? 0.04 : 0.01, 0)).whirl(feet, 0.45));
            }
        }
        if (struck < hits && time >= strike() + struck * 0.16F) {
            struck++;
            if (hit) {
                Vec3 at = aim().add(side.scale(between(-0.3, 0.3) * target.getBbWidth())).add(0, between(-0.25, 0.25) * target.getBbHeight(), 0);
                impact(look, at, struck == hits ? 1.4 : 0.7);
                if (struck == hits && finale != null) {
                    finale.strike(at, time, 0);
                }
            }
        }
    }

    @Override
    protected void land(Vec3 at) {
        dust(new Vec3(at.x, attacker.getY(), at.z), bulk * 0.6, 8);
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (finale != null) {
            finale.draw(brush, time);
        }
        double shown = pulse(time, START, 0.3, end() - 0.05F, 0.25);
        if (shown <= 0) {
            return;
        }
        Vec3 feet = shown(attacker, 0, brush);
        double height = attacker.getBbHeight();
        double turn = time * SPEED / 360;
        for (int i = 0; i < 3; i++) {
            double radius = bulk * (0.62 + 0.14 * i) * (0.6 + 0.4 * shown);
            Vec3 bottom = feet.add(0, height * (0.08 + 0.3 * i) + 0.05 * Math.sin(time * 14 + i * 2), 0);
            brush.bright().color(petals() ? 0xFFB8E0 : 0xFFFFFF, 0.8 * shown).band(Ink.WIND, bottom, radius, radius * 1.12, height * 0.3, 3, turn * (1 + 0.25 * i));
        }
        if (petals()) {
            brush.color(look.glow, 0.45 * shown).sprite(Ink.GLOW, 0, feet.add(0, height * 0.5, 0), bulk * 3, 0);
        }
    }
}
