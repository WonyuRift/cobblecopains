package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Frappe Atlas, Corps Perdu, Sacrifice et Force : l'attaquant attrape la cible et la jette. */
final class ThrowAttack extends RushAttack {
    enum Style {
        /** Frappe Atlas : ils montent très haut en tournant, puis il la précipite au sol. */
        SEISMIC_TOSS(1.25F, 0.95F, 2),
        /** Corps Perdu : il la fait passer par-dessus son épaule. */
        VITAL_THROW(1F, 0.38F, 1.7),
        /** Projection : il la fait tourner au-dessus de lui et la jette loin. */
        CIRCLE_THROW(1F, 0.38F, 1.8),
        /** Sacrifice : ils roulent ensemble au sol. Il se blesse aussi. */
        SUBMISSION(1.05F, 0.85F, 1.6),
        /** Force : il la soulève au-dessus de sa tête et la jette. */
        STRENGTH(1F, 0.8F, 1.8);

        /** Combien de temps il reste contre elle. */
        private final float stay;
        /** Quand elle touche le sol, après la prise. */
        private final float slam;
        private final double force;

        Style(float stay, float slam, double force) {
            this.stay = stay;
            this.slam = slam;
            this.force = force;
        }
    }

    private final Style style;
    /** La distance entre les deux quand il la tient. */
    private final double grip;
    private final double height;
    private boolean slammed;
    /** Le trou que laisse la cible en s'écrasant. */
    private Crater crater;

    ThrowAttack(Setup setup, Style style) {
        super(setup, setup.hit() ? style.stay : 0.15F);
        this.style = style;
        this.grip = (attacker.getBbWidth() + target.getBbWidth()) / 2 * 0.95 + 0.1;
        this.height = 2.4 + 1.2 * breath + target.getBbHeight() * 0.4;
    }

    @Override
    protected float end() {
        return super.end() + 0.15F + (hit ? 0.5F : 0);
    }

    /** Où elle est jetée. */
    private Vec3 fallen() {
        return style == Style.VITAL_THROW || style == Style.CIRCLE_THROW ? forward.scale(-2 * grip) : Vec3.ZERO;
    }

    @Override
    protected void land(Vec3 at) {
        if (hit) {
            burst(at, Look.FIGHT.glow, 0.8 * power);
            Shake.at(at, 0.5);
        } else {
            dust(ground(at), bulk * 0.6, 8);
        }
    }

    @Override
    protected void tick(float time) {
        super.tick(time);
        double since = time - strike();
        if (!hit || since < 0) {
            return;
        }
        switch (style) {
            case SEISMIC_TOSS -> toss(since);
            case VITAL_THROW, CIRCLE_THROW -> shoulder(since);
            case SUBMISSION -> wrestle(since);
            case STRENGTH -> lift(since, time);
        }
        if (!slammed && since >= style.slam) {
            slammed = true;
            slam();
        }
        if (slammed && since < style.slam + 0.3) {
            double squash = Math.sin(Math.PI * (since - style.slam) / 0.3);
            Nudge.swell(target, 0.22 * squash, -0.28 * squash);
        }
    }

    private void toss(double since) {
        double turned = 2 * Math.PI * 2 * ease(since / 0.8);
        if (since < 0.8) {
            // Ils tournent l'un autour de l'autre en montant
            Vec3 arm = forward.scale(grip / 2);
            Vec3 now = arm.yRot((float) turned);
            Vec3 up = new Vec3(0, height * ease(since / 0.55), 0);
            Nudge.move(attacker, up.add(arm).subtract(now));
            Nudge.move(target, up.subtract(arm).add(now));
            Nudge.turn(attacker, -Math.toDegrees(turned));
            Nudge.turn(target, -Math.toDegrees(turned));
            Nudge.tilt(target, side, 150 * ease((since - 0.55) / 0.25));
            Vec3 feet = body(target, 0).add(up);
            for (int i = 0; i < 2; i++) {
                double angle = between(0, Math.PI * 2);
                add(smoke(Look.WIND, feet.add(Math.cos(angle) * grip, between(0, 1), Math.sin(angle) * grip), 12).speed(new Vec3(0, -0.05, 0)).size(0.3 * power, 0.7 * power));
            }
            return;
        }
        // Elle tombe la tête la première, il redescend derrière
        double falling = Math.min(1, (since - 0.8) / (style.slam - 0.8));
        Nudge.move(target, new Vec3(0, height * (1 - falling * falling), 0));
        Nudge.tilt(target, side, 150 * (1 - ease((since - style.slam - 0.05) / 0.3)));
        double back = ease((since - 0.85) / 0.35);
        Nudge.move(attacker, new Vec3(0, height * (1 - back), 0));
    }

    private void shoulder(double since) {
        double over = Math.PI * ease(since / style.slam);
        if (since < 0.62) {
            Vec3 way = forward.scale(Math.cos(over) - 1).scale(grip).add(0, Math.sin(over) * (grip + attacker.getBbHeight() * 0.7), 0);
            Nudge.move(target, way);
            Nudge.tilt(target, side, 170 * over / Math.PI);
            Nudge.tilt(attacker, side, 25 * Math.sin(over));
            return;
        }
        // Elle se relève et revient d'un bond
        double back = Math.min(1, (since - 0.62) / 0.45);
        Nudge.move(target, fallen().scale(1 - ease(back)).add(0, (1 + attacker.getBbHeight()) * Math.sin(Math.PI * back), 0));
        Nudge.tilt(target, side, 170 * (1 - ease(back)));
    }

    private void wrestle(double since) {
        if (since < style.slam) {
            // Ils roulent l'un sur l'autre, comme une roue
            double turned = 2 * Math.PI * 2 * ease(since / style.slam);
            double arm = grip / 2;
            double high = Math.abs(Math.sin(turned)) * arm;
            Vec3 mine = forward.scale(-Math.cos(turned) * arm).add(0, -Math.sin(turned) * arm + high, 0);
            Nudge.move(attacker, mine.add(forward.scale(arm)));
            Nudge.move(target, mine.scale(-1).subtract(forward.scale(arm)).add(0, 2 * high, 0));
            Nudge.tilt(attacker, side.reverse(), Math.toDegrees(turned));
            Nudge.tilt(target, side.reverse(), Math.toDegrees(turned));
            Vec3 middle = body(target, 0).subtract(forward.scale(arm));
            Shake.at(middle, 0.3);
            for (int i = 0; i < 2; i++) {
                add(smoke(Look.NORMAL, middle.add(anywhere(-1).multiply(1, 0, 1).scale(grip)).add(0, 0.2, 0), 14).speed(anywhere(0).scale(0.04)).size(0.4 * power, power));
            }
            if (random.nextInt(2) == 0) {
                add(Bit.sprite(Ink.STAR, middle.add(anywhere(0).scale(grip)), 14, random).speed(anywhere(0.2).scale(0.06)).color(0xFFE070, 1).size(0.32 * power, 0.1));
            }
        }
    }

    private void lift(double since, float time) {
        double up = ease(since / 0.28);
        double thrown = ease((since - 0.55) / (style.slam - 0.55));
        if (since < style.slam) {
            // Au-dessus de sa tête, à bout de bras, puis jetée devant lui
            double high = attacker.getBbHeight() * 1.05 + 0.1;
            Nudge.move(target, forward.scale(-grip * up * (1 - thrown)).add(0, high * up * (1 - thrown * thrown) + 0.7 * Math.sin(Math.PI * thrown), 0));
            Nudge.tilt(target, side, 80 * up);
            Nudge.move(attacker, side.scale(0.03 * breath * Math.sin(time * 70) * up * (1 - thrown)));
            Nudge.tilt(attacker, side.reverse(), 30 * thrown - 12 * up * (1 - thrown));
        } else {
            Nudge.tilt(target, side, 80 * (1 - ease((since - style.slam - 0.05) / 0.25)));
        }
    }

    /** Elle s'écrase au sol. */
    private void slam() {
        Vec3 feet = body(target, 0).add(fallen());
        Vec3 ground = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
        Vec3 at = ground.add(0, target.getBbHeight() * 0.35, 0);
        burst(at, Look.FIGHT.glow, style.force * power);
        Shake.at(at, 0.8 * style.force);
        scatter(Look.FIGHT, at, 12, 0.2 * power, 0.16 * power);
        dust(ground, power, 16);
        dust(ground, 1.8 * power, 12);
        add(new Mark(level, Ink.CRACK, null, ground, target.getBbWidth() * 0.6 + (style == Style.SEISMIC_TOSS ? 1.5 : 0.9) * power, 4, 90));
        if (lead) {
            // Le sol se creuse sous le choc
            double inner = girth(target) * 0.5 + 0.2;
            boolean big = style == Style.SEISMIC_TOSS || style == Style.STRENGTH;
            crater = new Crater(level, random, ground, inner, inner + (big ? 1.9 : 1.4) * Math.min(1.4, power), big ? 1.0 : 0.8, now(), 0.45F);
        }
        if (style == Style.SEISMIC_TOSS) {
            // Des mottes de terre sautent tout autour
            for (int i = 0; i < 16; i++) {
                add(Bit.cube(i % 2 == 0 ? Ink.MUD_CUBE : Ink.ROCK_CUBE, ground.add(0, 0.2, 0), random.nextInt(20, 34), random).speed(anywhere(0.3).scale(between(0.15, 0.32) * power)).fall(0.035, 0.97).floor(ground.y + 0.05).lit().size(between(0.15, 0.32) * power, 0.06));
            }
        }
        if (style == Style.SUBMISSION) {
            // Le choc lui revient aussi
            for (int i = 0; i < 10; i++) {
                add(Bit.sprite(Ink.SPARK, placed(strike(), 0.6), 12, random).speed(anywhere(-0.2).scale(between(0.1, 0.22) * breath)).fall(0.01, 0.9).color(0xFFD870, 1).size(0.4 * breath, 0.1));
            }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (crater != null) {
            crater.draw(brush, time);
        }
        if (!hit) {
            return;
        }
        double since = time - strike();
        if (style == Style.STRENGTH || style == Style.SUBMISSION) {
            aura(brush, 0xFF9048, pulse(time, 0.25, 0.3, strike() + style.slam, 0.15), time);
        }
        if (style == Style.SEISMIC_TOSS && since > 0 && since < style.slam) {
            // Un tourbillon les emporte, puis l'air siffle derrière elle
            double rising = ease(since / 0.2) * ease((0.85 - since) / 0.15);
            Vec3 pair = shown(target, 0, brush).lerp(shown(attacker, 0, brush), 0.5);
            for (int i = 0; i < 3 && rising > 0; i++) {
                double wide = (grip + 0.3) * (0.7 + 0.3 * i);
                brush.bright().color(0xFFE8C8, 0.7 * rising).band(Ink.WIND, pair.add(0, -0.9 * i * power, 0), wide * 0.8, wide, 0.9 * power, 4, time * 5 + i);
            }
            double falling = ease((since - 0.8) / 0.06);
            Vec3 back = shown(target, 0.6, brush);
            for (int i = 0; i < 6 && falling > 0; i++) {
                double angle = Math.PI * i / 3;
                Vec3 head = back.add(Math.cos(angle) * girth(target) * 0.7, 0, Math.sin(angle) * girth(target) * 0.7);
                brush.bright().color(i % 2 == 0 ? 0xFFFFFF : 0xFFC070, falling).streak(Ink.BEAM, head, head.add(0, 2.2 * power, 0), 0.16 * power);
            }
        }
        Vec3 ground = ground(aim()).add(fallen()).add(0, 0.06, 0);
        for (int i = 0; i < 2; i++) {
            double done = (since - style.slam - i * 0.1) / 0.45;
            if (done > 0 && done < 1) {
                double radius = target.getBbWidth() * 0.5 + (0.4 + 1.3 * style.force * ease(done)) * power;
                brush.bright().color(0xFFD8A8, 1 - done).band(Ink.BEAM, ground, radius, radius * 1.08, 0.3 * power * (1 - done), 8, 0);
            }
        }
    }
}
