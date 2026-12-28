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
    /** La toupie creuse le sol où elle frappe, ou le couvre de glace, de poison. */
    private Crater crater;
    private Spread spread;

    SpinAttack(Setup setup, Look look, int hits) {
        super(setup, hits * 0.16F);
        this.look = look;
        this.hits = hits;
        this.finale = look == Look.PETAL ? new Finale(0x140410, 0xFF9CD8, 0xFFF0FA) : null;
    }

    private boolean petals() {
        return look == Look.PETAL;
    }

    /** La fin de la toupie ; le sol garde ses traces un peu plus. */
    private float spun() {
        return super.end();
    }

    @Override
    protected float end() {
        return super.end() + (finale == null ? 0.6F : 0);
    }

    /** La marque que la toupie laisse derrière elle. */
    private Ink trace() {
        return look == Look.ICE ? Ink.FROST : look == Look.STEEL ? Ink.SCORCH : Ink.CRACK;
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        float stop = spun() - 0.05F;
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
            if (finale == null && lead && time > charge && time < strike() + 0.1F && random.nextInt(5) < 3) {
                // La toupie marque le sol en filant
                Vec3 under = placed(time, 0);
                Vec3 floor = new Vec3(under.x, groundBelow(level, under.add(0, 1, 0)), under.z);
                add(new Mark(level, trace(), look == Look.STEEL ? Ink.SCORCH_GLOW : null, floor, bulk * 0.7, 4, 50));
            }
        }
        if (struck < hits && time >= strike() + struck * 0.16F) {
            struck++;
            if (hit) {
                Vec3 at = aim().add(side.scale(between(-0.3, 0.3) * target.getBbWidth())).add(0, between(-0.25, 0.25) * target.getBbHeight(), 0);
                impact(look, at, struck == hits ? 1.4 : 0.7);
                if (struck == 1 && finale == null && lead) {
                    spinGround(time);
                }
                if (struck == hits && finale != null) {
                    finale.strike(at, time, 0);
                }
            }
        }
    }

    /** Là où elle frappe, la toupie creuse un anneau dans le sol, ou le couvre. */
    private void spinGround(float time) {
        Vec3 under = placed(time, 0);
        Vec3 floor = new Vec3(under.x, groundBelow(level, under.add(0, 1, 0)), under.z);
        double inner = bulk * 0.5 + 0.2;
        double wide = bulk * 0.6 + 1.5 * Math.min(1.4, power);
        float gone = end() - 0.25F;
        if (look == Look.ICE) {
            spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.ICE.defaultBlockState(), net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState()}, time, gone, 0.07);
        } else if (look == Look.POISON) {
            spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.MYCELIUM.defaultBlockState()}, time, gone, 0.07);
        } else {
            crater = new Crater(level, random, floor, inner, inner + 1.4 * Math.min(1.4, power), look == Look.DARK ? 0.85 : 0.7, time, 0.45F);
        }
        add(new Mark(level, trace(), look == Look.STEEL ? Ink.SCORCH_GLOW : null, floor, inner + 0.8 * power, 4, 70));
        dust(floor, wide * 0.6, 8);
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
        if (crater != null) {
            crater.draw(brush, time);
        }
        if (spread != null) {
            spread.draw(brush, time);
        }
        double shown = pulse(time, START, 0.3, spun() - 0.05F, 0.25);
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
