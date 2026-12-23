package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Zénith : des étincelles montent vers le ciel, un soleil s'allume au-dessus du combat et ses rayons tombent sur le terrain. */
final class SunnyDayAttack extends Attack {
    private static final float SHINE = 2;
    private static final double REACH = 6;
    private static final double SKY = 5;
    private static final int GOLD = 0xFFD860;

    private boolean lit;

    SunnyDayAttack(Setup setup) {
        super(setup);
    }

    @Override
    protected float end() {
        return charge + travel + SHINE;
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
        if (time > 0.2F && time < charge + travel) {
            for (int i = 0; i < 2; i++) {
                double angle = between(0, Math.PI * 2);
                add(Bit.sprite(Ink.SPARK, feet.add(Math.cos(angle) * far, between(0, 0.5), Math.sin(angle) * far), 26, random).speed(new Vec3(0, 0.2, 0)).whirl(feet, 0.2).color(i == 0 ? GOLD : 0xFFFFFF, 1).size(0.35 * breath, 0.1));
            }
        }
        if (!lit && time >= charge + travel) {
            lit = true;
            add(Bit.sprite(Ink.FLASH, sun(), 8, random).color(0xFFF4C0, 1).size(4, 1.5));
        }
        if (lit && time < end() - 0.4F) {
            // La chaleur fait briller le sol
            add(Bit.sprite(Ink.SPARK, field(), 16, random).speed(new Vec3(0, 0.03, 0)).color(random.nextBoolean() ? GOLD : 0xFFFFFF, 1).size(0.3, 0.08));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        Vec3 feet = shown(attacker, 0, brush);
        double far = girth(attacker);
        double calling = pulse(time, 0.2, 0.4, charge + travel + 0.3, 0.4);
        brush.bright().color(GOLD, 0.45 * calling).sprite(Ink.GLOW, 0, shown(attacker, 0.5, brush), far * 3.4, 0);
        for (int i = 0; i < 2; i++) {
            brush.color(0xFFF0B0, 0.7 * calling).band(Ink.BEAM, feet.add(0, attacker.getBbHeight() * (0.2 + 0.5 * i), 0), far, far * 1.1, 0.2 * breath, 5, time * (i == 0 ? 0.9 : -0.9));
        }
        double shown = pulse(time, charge + travel - 0.2, 0.4, end(), 0.5);
        if (shown <= 0) {
            return;
        }
        Vec3 sun = sun();
        brush.color(0xFFE890, 0.8 * shown).sprite(Ink.GLOW, 0, sun, 4.2 * shown, 0);
        brush.color(0xFFFFFF, 0.9 * shown).sprite(Ink.GLOW, 0, sun, 1.7 * shown, 0);
        brush.color(GOLD, 0.8 * shown).sprite(Ink.FLASH, 0, sun, 5.5 * shown, time * 0.6F);
        brush.color(0xFFF4C0, 0.6 * shown).sprite(Ink.FLASH, 0, sun, 4 * shown, -time * 0.4F + 0.785F);
        // Des rayons tombent du soleil jusqu'au sol
        for (int i = 0; i < 6; i++) {
            double angle = Math.PI * 2 * i / 6 + time * 0.3;
            Vec3 ground = sun.add(Math.cos(angle) * REACH * 0.7, 0, Math.sin(angle) * REACH * 0.7);
            ground = new Vec3(ground.x, groundBelow(level, ground.subtract(0, SKY - 2, 0)) + 0.05, ground.z);
            double flicker = 0.5 + 0.5 * Math.sin(time * 3 + i * 1.7);
            brush.color(0xFFE080, 0.45 * shown * flicker).crossed(Ink.RAY, 0, sun, ground, 1.1, i);
        }
    }
}
