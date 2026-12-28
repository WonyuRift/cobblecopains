package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/**
 * Zénith : la chaleur monte autour de lui, un soleil blanc et écrasant s'allume au-dessus du combat et ses rayons brûlants tombent,
 * puis une onde de chaleur balaie le terrain. L'air ondule, la lave jaillit du sol, des braises montent et la terre se fend.
 * Ensuite, le grand soleil qui dure prend le relais ({@link Weather}).
 */
final class SunnyDayAttack extends Attack {
    private static final float SHINE = 2.2F;
    private static final double REACH = 7;
    private static final double SKY = 7;
    private static final int ORANGE = 0xFF8A30;
    private static final int HOT = 0xFFC060;

    private boolean lit;
    private FieldWave wave;

    SunnyDayAttack(Setup setup) {
        super(setup);
    }

    private float shine() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return shine() + SHINE;
    }

    /** Le soleil, au-dessus du milieu du combat. */
    private Vec3 sun() {
        return body(attacker, 0).add(forward.scale(3)).add(0, SKY, 0);
    }

    /** Un point au sol au hasard, sous le soleil. */
    private Vec3 field() {
        double angle = between(0, Math.PI * 2);
        double far = REACH * Math.sqrt(between(0, 1));
        Vec3 spot = body(attacker, 0).add(forward.scale(3)).add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
        return new Vec3(spot.x, groundBelow(level, spot.add(0, 2, 0)) + 0.05, spot.z);
    }

    @Override
    protected void tick(float time) {
        Vec3 feet = body(attacker, 0);
        double far = girth(attacker);
        if (time > 0.2F && time < shine()) {
            // L'air brûle autour de lui : des braises montent en tournant
            for (int i = 0; i < 2; i++) {
                double angle = between(0, Math.PI * 2);
                add(Bit.cube(Ink.FIRE_CUBE, feet.add(Math.cos(angle) * far, between(0, 0.5), Math.sin(angle) * far), 26, random).speed(new Vec3(0, 0.2, 0)).whirl(feet, 0.2).size(0.1 * breath, 0.03));
            }
            add(Bit.sprite(Ink.AURA, feet.add(between(-far, far), 0, between(-far, far)), 20, random).speed(new Vec3(0, 0.03, 0)).color(ORANGE, 0.3).size(0.8 * breath, 1.4 * breath));
        }
        if (!lit && time >= shine()) {
            lit = true;
            add(Bit.sprite(Ink.GLOW, sun(), 10, random).color(0xFFF0D0, 1).size(9, 3));
            if (lead) {
                // Une onde de chaleur part de ses pieds et balaie tout le terrain
                wave = new FieldWave(level, new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z), shine(), FieldWave.Kind.SUN);
                for (int i = 0; i < 6; i++) {
                    Vec3 spot = field();
                    add(new Mark(level, i % 2 == 0 ? Ink.SCORCH : Ink.CRACK, i % 2 == 0 ? Ink.SCORCH_GLOW : null, spot, between(0.8, 1.5), 16, (int) (20 * SHINE)));
                    if (i < 3) {
                        // La lave jaillit des fissures
                        for (int k = 0; k < 5; k++) {
                            add(Bit.cube(Ink.MAGMA_CUBE, spot.add(0, 0.2, 0), 30, random).speed(new Vec3(between(-0.08, 0.08), between(0.25, 0.4), between(-0.08, 0.08))).fall(0.035, 0.98).floor(spot.y + 0.05).size(between(0.1, 0.2), 0.08));
                        }
                        add(Bit.fire(Ink.FLAME, spot, 20, random).size(0.7, 0.3));
                        add(Bit.sprite(Ink.PUFF, spot.add(0, 0.4, 0), 40, random).speed(new Vec3(0, 0.07, 0)).color(0x3A3430, 0.7).lit().size(0.8, 2.6));
                    }
                }
            }
        }
        if (wave != null) {
            wave.tick(time, random, this::add);
        }
        if (lit && lead && time < end() - 0.5F) {
            // La chaleur ondule au-dessus du sol, et des braises montent
            add(Bit.sprite(Ink.AURA, field().add(0, between(-0.1, 0.2), 0), random.nextInt(20, 30), random).speed(new Vec3(0, 0.02, 0)).color(random.nextBoolean() ? ORANGE : HOT, 0.2).size(1.1, 2));
            add(Bit.cube(Ink.FIRE_CUBE, field(), random.nextInt(20, 32), random).speed(new Vec3(between(-0.01, 0.01), between(0.04, 0.07), between(-0.01, 0.01))).size(0.07, 0.02));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (wave != null) {
            wave.draw(brush, time);
        }
        Vec3 feet = shown(attacker, 0, brush);
        double far = girth(attacker);
        double calling = pulse(time, 0.2, 0.4, shine() + 0.3, 0.4);
        brush.bright().color(ORANGE, 0.45 * calling).sprite(Ink.GLOW, 0, shown(attacker, 0.5, brush), far * 3.4, 0);
        for (int i = 0; i < 2; i++) {
            brush.color(HOT, 0.7 * calling).band(Ink.BEAM, feet.add(0, attacker.getBbHeight() * (0.2 + 0.5 * i), 0), far, far * 1.1, 0.2 * breath, 5, time * (i == 0 ? 0.9 : -0.9));
        }
        double shown = pulse(time, shine() - 0.2, 0.4, end(), 0.5);
        if (shown <= 0) {
            return;
        }
        // Le monde rougit d'un coup quand le soleil s'allume, puis reste brûlant
        double flash = Math.max(0, 1 - (time - shine()) / 0.6);
        brush.veil(ORANGE, (0.12 + 0.2 * flash) * shown);
        // Un soleil blanc, écrasant, et ses rayons brûlants qui tombent sur le terrain
        Vec3 sun = sun();
        brush.bright().color(ORANGE, 0.75 * shown).sprite(Ink.GLOW, 0, sun, 8 * shown, 0);
        brush.color(0xFFF8EC, 0.95 * shown).sprite(Ink.GLOW, 0, sun, 2.6 * shown, 0);
        for (int i = 0; i < 6; i++) {
            double angle = Math.PI * 2 * i / 6 + time * 0.2;
            Vec3 ground = sun.add(Math.cos(angle) * REACH * 0.7, 0, Math.sin(angle) * REACH * 0.7);
            ground = new Vec3(ground.x, groundBelow(level, ground.subtract(0, SKY - 2, 0)) + 0.05, ground.z);
            double flicker = 0.75 + 0.25 * Math.sin(time * 3 + i * 1.7);
            brush.color(0xFF7A28, 0.45 * shown * flicker).crossed(Ink.RAY, 0, sun, ground, 1.6, i);
        }
    }
}
