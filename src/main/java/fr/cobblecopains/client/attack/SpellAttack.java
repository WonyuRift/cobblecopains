package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

/** Les sorts des spectres : hypnose, onde folie, regard noir, cauchemar, lien du destin et requiem. */
final class SpellAttack extends Attack {
    private static final int VIOLET = 0x9060E0;
    private static final int PALE = 0xE0C8FF;
    private static final int RED = 0xFF3040;

    enum Style {
        /** Hypnose : des anneaux violets partent de ses yeux, la cible se balance et s'endort. */
        HYPNOSIS(1.2F),
        /** Onde Folie : une lueur tremblante flotte jusqu'à la cible et tourne autour de sa tête. */
        CONFUSE_RAY(1.1F),
        /** Regard Noir : ses yeux rougeoient, un œil s'ouvre au-dessus de la cible, des anneaux sombres l'enchaînent. */
        MEAN_LOOK(1F),
        /** Regard Médusant : des yeux jaunes qui paralysent la cible. */
        GLARE(1F),
        /** Maléfice Sylvain : des yeux verts, et des runes de lierre l'entourent. */
        FORESTS_CURSE(1F),
        /** Cauchemar : un nuage noir plein de visages flotte au-dessus de la cible. */
        NIGHTMARE(1.2F),
        /** Lien du Destin : des flammes violettes l'entourent, son esprit sort de lui puis revient. */
        DESTINY_BOND(0.9F),
        /** Requiem : il chante, des notes sombres tombent sur la cible. */
        PERISH_SONG(1.2F);

        /** Combien de temps le sort reste après son arrivée. */
        private final float hold;

        Style(float hold) {
            this.hold = hold;
        }
    }

    private final Style style;
    private boolean reached;
    /** Le sort marque le sol : ombre, lierre, plantes fanées, fissure. */
    private final Garden garden = new Garden();
    private Spread spread;

    SpellAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    private float arrive() {
        return charge + travel;
    }

    @Override
    protected float end() {
        return arrive() + style.hold;
    }

    /** Le sort arrive : le sol sous celui qu'il touche en garde la marque. */
    private void curse(float time) {
        boolean self = style == Style.DESTINY_BOND;
        if (!self && !hit) {
            return;
        }
        Vec3 feet = body(self ? attacker : target, 0);
        Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
        double girth = girth(self ? attacker : target);
        double inner = girth * 0.5;
        double wide = girth * 0.6 + 1.2 * Math.min(1.4, power);
        float gone = end() - 0.2F;
        int life = (int) (20 * (gone - time));
        switch (style) {
            case MEAN_LOOK, NIGHTMARE, DESTINY_BOND -> spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, time, gone, 0.07).thin(random, 0.75);
            // Requiem : les plantes fanent autour de la cible
            case PERISH_SONG -> {
                spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, time, gone, 0.07).thin(random, 0.45);
                garden.sprout(level, random, floor, inner, wide, 8, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.DEAD_BUSH.defaultBlockState()}, 0.8 * Math.min(1.4, power), time + 0.1F, 0.4F, gone);
            }
            // Maléfice Sylvain : le lierre et les racines prennent le sol
            case FORESTS_CURSE -> {
                spread = new Spread(level, random, floor, wide, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.ROOTED_DIRT.defaultBlockState()}, time, gone, 0.07).thin(random, 0.65);
                garden.sprout(level, random, floor, inner, wide, 9, Garden.GRASS, 0.85 * Math.min(1.4, power), time + 0.1F, 0.35F, gone);
            }
            case GLARE -> add(new Mark(level, Ink.CRACK, null, floor, inner + 0.7 * power, 4, life));
            default -> { }
        }
    }

    /** Le milieu de la cible, ou un point à côté si le sort rate. */
    private Vec3 spot() {
        return hit ? body(target, 0.6) : aim().add(0, 0.3, 0);
    }

    private Vec3 eyes() {
        return mouth().add(0, 0.12 * breath, 0);
    }

    @Override
    protected void tick(float time) {
        double acting = pulse(time, 0.2, 0.15, arrive() + 0.1, 0.15);
        if (lead && acting > 0) {
            switch (style) {
                case PERISH_SONG -> Nudge.tilt(attacker, forward, 10 * Math.sin((time - 0.2) * 5) * acting);
                case HYPNOSIS -> Nudge.turn(attacker, 12 * Math.sin((time - 0.2) * 6) * acting);
                case DESTINY_BOND -> {
                    if (random.nextInt(2) == 0) {
                        add(smoke(Look.GHOST, body(attacker, between(0, 0.8)).add(anywhere(-1).multiply(1, 0, 1).scale(girth(attacker) * 0.8)), 16).speed(new Vec3(0, 0.05, 0)).size(0.3 * breath, 0.8 * breath));
                    }
                }
                default -> { }
            }
        }
        if (!reached && time >= arrive()) {
            reached = true;
            if (lead) {
                curse(time);
            }
            if (style == Style.DESTINY_BOND) {
                burst(body(attacker, 0.5), VIOLET, 1.2 * breath);
            } else if (hit) {
                burst(spot(), switch (style) {
                    case CONFUSE_RAY -> 0xFFC860;
                    case MEAN_LOOK -> RED;
                    case GLARE -> 0xFFE040;
                    case FORESTS_CURSE -> 0x80E050;
                    case NIGHTMARE -> 0x6A40B0;
                    default -> VIOLET;
                }, power);
                knock(0.05);
            }
        }
        if (!hit || style == Style.DESTINY_BOND || time < arrive() || time > end() - 0.15F) {
            return;
        }
        double since = time - arrive();
        Vec3 head = body(target, 1).add(0, 0.1, 0);
        switch (style) {
            case HYPNOSIS -> {
                // Elle se balance, puis s'endort : des bulles montent de sa tête
                Nudge.tilt(target, forward, 10 * Math.sin(since * 4) * Math.min(1, since * 3));
                if (random.nextInt(3) == 0) {
                    add(Bit.sprite(Ink.BUBBLE, head.add(anywhere(-1).scale(0.2 * power)), 22, random).speed(new Vec3(0, 0.03, 0)).color(0xE8D8FF, 1).size(0.16 * power, 0.32 * power));
                }
            }
            case CONFUSE_RAY -> Nudge.tilt(target, side, 9 * Math.sin(since * 7) * Math.min(1, since * 4));
            case MEAN_LOOK -> shiver(0.015);
            case FORESTS_CURSE -> shiver(0.015);
            case GLARE -> {
                shiver(0.02);
                if (random.nextInt(2) == 0) {
                    add(Bit.sprite(Ink.SPARK, body(target, between(0.2, 1)).add(anywhere(-1).scale(girth(target) * 0.7)), 7, random).speed(anywhere(-1).scale(0.05)).color(Zap.YELLOW, 1).size(0.28 * power, 0.05));
                }
            }
            case NIGHTMARE -> {
                // Elle se tord dans son sommeil
                shiver(0.03);
                if (random.nextInt(2) == 0) {
                    add(smoke(Look.DARK, head.add(anywhere(-1).scale(girth(target) * 0.5)), 18).speed(new Vec3(0, 0.02, 0)).size(0.3 * power, 0.8 * power));
                }
            }
            case PERISH_SONG -> {
                if (random.nextInt(3) == 0) {
                    add(smoke(Look.GHOST, body(target, 0).add(anywhere(-1).multiply(1, 0, 1).scale(girth(target))), 18).speed(new Vec3(0, 0.04, 0)).size(0.3 * power, 0.8 * power));
                }
            }
            default -> { }
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        garden.draw(brush, time);
        if (spread != null) {
            spread.draw(brush, time);
        }
        switch (style) {
            case HYPNOSIS -> hypnosis(brush, time);
            case CONFUSE_RAY -> confuse(brush, time);
            case MEAN_LOOK, GLARE, FORESTS_CURSE -> meanLook(brush, time);
            case NIGHTMARE -> nightmare(brush, time);
            case DESTINY_BOND -> bond(brush, time);
            case PERISH_SONG -> song(brush, time);
        }
    }

    /** Ses yeux s'allument. */
    private void glare(Brush brush, float time, int rgb, double shown) {
        if (!lead || shown <= 0) {
            return;
        }
        Vec3 face = brush.closer(eyes(), 0.2 * breath);
        for (int eye = -1; eye <= 1; eye += 2) {
            Vec3 at = brush.slide(face, eye * 0.13 * breath, 0);
            brush.bright().color(rgb, 0.6 * shown).sprite(Ink.GLOW, 0, at, 0.45 * breath * shown, 0);
            brush.color(0xFFFFFF, shown).sprite(Ink.FLASH, 0, at, 0.22 * breath * shown, time * 4 + eye);
        }
    }

    /** Une traînée d'ombre qui ondule de ses yeux jusqu'à la cible. */
    private void wisp(Brush brush, float time, int rgb) {
        double head = ease((time - charge) / Math.max(travel, 0.05));
        double gone = ease((time - arrive() - 0.15) / 0.25);
        if (head < 0.02 || gone >= 1) {
            return;
        }
        Vec3 from = eyes();
        Vec3 to = spot();
        int steps = 12;
        Vec3[] path = new Vec3[steps + 1];
        double[] radius = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double part = head * i / steps;
            double wave = Math.sin(part * Math.PI * 4 - time * 10) * Math.sin(Math.PI * part);
            path[i] = from.lerp(to, part).add(side.scale(0.2 * power * wave)).add(0, 0.12 * power * Math.cos(part * Math.PI * 3 - time * 8), 0);
            radius[i] = (0.06 + 0.12 * part) * power * (1 - gone);
        }
        brush.bright().color(rgb, 0.4).tube(Ink.HALO, path, radius, 8, 2, -time * 4);
        brush.color(0xFFFFFF, 0.8).tube(Ink.DARK_STREAM, path, radius, 8, 1.2, -time * 6, 2, time);
    }

    /** Hypnose : des anneaux partent l'un après l'autre de ses yeux. */
    private void hypnosis(Brush brush, float time) {
        glare(brush, time, VIOLET, pulse(time, 0.25, 0.2, arrive(), 0.15));
        Vec3 from = eyes();
        Vec3 to = spot();
        Vec3 way = to.subtract(from).normalize();
        Vec3 up = way.cross(side).normalize();
        for (int i = 0; i < 6; i++) {
            double done = (time - charge + 0.3 - i * 0.1) / (travel + 0.3);
            if (done <= 0 || done >= 1) {
                continue;
            }
            double alpha = Math.min(1, (1 - done) * 4) * Math.min(1, done * 5);
            double radius = (0.15 + 0.35 * done) * power;
            brush.bright().color(i % 2 == 0 ? VIOLET : 0xFF80E0, 0.9 * alpha).hoop(Ink.BEAM, from.lerp(to, done), side, up, radius, 0.04 * power, 1, time * 3);
        }
        if (hit) {
            // Des anneaux tournent doucement au-dessus de sa tête
            double asleep = pulse(time, arrive(), 0.2, end(), 0.25);
            Vec3 head = shown(target, 1, brush).add(0, 0.2 * power, 0);
            for (int k = 0; k < 2 && asleep > 0; k++) {
                brush.bright().color(PALE, 0.7 * asleep).hoop(Ink.BEAM, head.add(0, 0.15 * k * power, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), girth(target) * (0.45 + 0.2 * k) * asleep, 0.03 * power, 1, time * (k == 0 ? 2 : -2));
            }
        }
    }

    /** Onde Folie : la lueur se forme, flotte en zigzag jusqu'à la cible, puis tourne autour de sa tête. */
    private void confuse(Brush brush, float time) {
        Vec3 start = mouth().add(forward.scale(0.4 * breath));
        double going = (time - charge) / travel;
        if (going < 0) {
            double grown = ease((time - 0.3) / (charge - 0.3));
            if (lead && grown > 0) {
                light(brush, start, grown * breath, time);
            }
            return;
        }
        if (going < 1) {
            Vec3 at = start.lerp(spot(), going).add(side.scale(0.4 * power * Math.sin(going * Math.PI * 4))).add(0, 0.25 * power * Math.sin(going * Math.PI * 3) + 0.3 * power * Math.sin(Math.PI * going), 0);
            light(brush, at, power, time);
            return;
        }
        double shown = 1 - ease((time - end() + 0.3) / 0.3);
        if (shown <= 0) {
            return;
        }
        Vec3 head = hit ? shown(target, 1, brush).add(0, 0.2 * power, 0) : spot();
        double angle = (time - arrive()) * 9;
        double far = hit ? girth(target) * 0.6 : 0.4;
        light(brush, head.add(Math.cos(angle) * far, 0.1 * Math.sin(angle * 2), Math.sin(angle) * far), power * shown, time);
        for (int k = 0; k < 3 && hit; k++) {
            double turn = -time * 4 + k * 2.1;
            Vec3 at = head.add(Math.cos(turn) * far * 1.3, 0.25 * power, Math.sin(turn) * far * 1.3);
            brush.bright().color(0xFFE070, shown).sprite(Ink.QUESTION, 0, at, 0.3 * power * shown, 0);
        }
    }

    /** La lueur d'Onde Folie, qui tremble. */
    private void light(Brush brush, Vec3 at, double size, float time) {
        double flicker = 0.8 + 0.2 * Math.sin(time * 37) * Math.sin(time * 23);
        brush.bright().color(0xFFC860, 0.6 * flicker).sprite(Ink.GLOW, 0, at, 1.1 * size * flicker, 0);
        brush.color(0xFFF4D0, flicker).sprite(Ink.FLASH, 0, at, 0.45 * size, time * 5);
        brush.color(0xFF9040, 0.5).sprite(Ink.RING, 0, at, 0.7 * size * (1 + 0.2 * Math.sin(time * 15)), 0);
    }

    /** Regard Noir : un œil rouge s'ouvre au-dessus de la cible, des anneaux de signes la serrent. */
    private void meanLook(Brush brush, float time) {
        boolean yellow = style == Style.GLARE;
        boolean green = style == Style.FORESTS_CURSE;
        int eyes = yellow ? 0xFFD830 : green ? 0x70D040 : RED;
        glare(brush, time, eyes, pulse(time, 0.25, 0.2, arrive() + 0.3, 0.2));
        wisp(brush, time, eyes);
        double open = pulse(time, arrive() - 0.1, 0.2, end(), 0.25);
        if (open <= 0) {
            return;
        }
        Vec3 over = brush.closer(hit ? body(target, 1).add(0, 0.5 * power, 0) : spot().add(0, 1, 0), 0.3);
        brush.bright().color(yellow ? 0x806010 : green ? 0x2E5A18 : 0xA01020, 0.5 * open).sprite(Ink.GLOW, 0, over, 1.6 * power, 0);
        brush.color(yellow ? 0xFFE860 : green ? 0xA8F070 : 0xFF5060, open).sprite(Ink.EYE, 0, over, 0.9 * power * open, 0);
        if (!hit) {
            return;
        }
        Vec3 feet = shown(target, 0, brush);
        double far = girth(target) * (1.3 - 0.35 * ease((time - arrive()) / 0.3));
        for (int i = 0; i < 2; i++) {
            double level = target.getBbHeight() * (0.3 + 0.35 * i);
            brush.color(yellow ? 0xE8C020 : green ? 0x58B030 : 0x8048C0, 0.85 * open).band(Ink.RUNE, feet.add(0, level, 0), far, far, 0.25 * power, 10, time * (i == 0 ? 1.5 : -1.5));
        }
    }

    /** Cauchemar : un nuage noir au-dessus de la cible, des visages y grimacent. */
    private void nightmare(Brush brush, float time) {
        glare(brush, time, VIOLET, pulse(time, 0.25, 0.2, arrive(), 0.15));
        wisp(brush, time, VIOLET);
        double shown = pulse(time, arrive() - 0.15, 0.25, end(), 0.25);
        if (shown <= 0) {
            return;
        }
        Vec3 over = hit ? shown(target, 1, brush).add(0, 0.55 * power, 0) : spot().add(0, 0.8, 0);
        for (int i = 0; i < 6; i++) {
            double angle = i * 1.05 + time * 1.2;
            Vec3 at = over.add(Math.cos(angle) * 0.45 * power, 0.12 * Math.sin(i * 2.3 + time * 3) * power, Math.sin(angle) * 0.45 * power);
            brush.bright().color(0x2A2040, 0.85 * shown).sprite(Ink.PUFF, i, at, 0.8 * power * shown, (float) (i + time));
        }
        Vec3 front = brush.closer(over, 0.5 * power);
        for (int k = 0; k < 3; k++) {
            double life = (time * 1.4 + k / 3.0) % 1;
            double grown = Math.sin(Math.PI * life) * shown;
            brush.color(0xD0B0FF, grown).sprite(Ink.FACE, 0, brush.slide(front, (k - 1) * 0.4 * power, (life - 0.5) * 0.4 * power), 0.5 * power * grown, (float) (0.3 * Math.sin(time * 5 + k)));
        }
    }

    /** Lien du Destin : un cercle de signes à ses pieds, des flammes violettes, et son esprit qui sort de lui. */
    private void bond(Brush brush, float time) {
        double shown = pulse(time, 0.2, 0.3, end(), 0.3);
        if (!lead || shown <= 0) {
            return;
        }
        glare(brush, time, VIOLET, shown);
        Vec3 feet = shown(attacker, 0, brush).add(0, 0.04, 0);
        double far = girth(attacker);
        brush.bright().color(VIOLET, 0.8 * shown).band(Ink.BEAM, feet, far, far * 1.06, 0.08, 12, time * 2);
        brush.color(PALE, 0.8 * shown).band(Ink.RUNE, feet, far * 0.95, far * 0.95, 0.3 * breath, 12, -time * 1.5);
        for (int i = 0; i < 5; i++) {
            double angle = time * 2 + i * Math.PI * 2 / 5;
            Vec3 base = feet.add(Math.cos(angle) * far * 0.9, 0, Math.sin(angle) * far * 0.9);
            double size = (0.5 + 0.1 * Math.sin(time * 9 + i)) * breath * shown;
            brush.color(0xE0C0FF, 0.9).crossed(Ink.GHOST_FLAME, (int) (time * 14) + i, base, base.add(0, size * 1.4, 0), size, angle);
        }
        double out = pulse(time, charge - 0.1, 0.3, end() - 0.1, 0.3);
        if (out > 0) {
            Vec3 spirit = brush.closer(shown(attacker, 0.6, brush).add(0, 0.9 * breath * out, 0), 0.2 * breath);
            brush.bright().color(VIOLET, 0.5 * out).sprite(Ink.GLOW, 0, spirit, 1.4 * breath, 0);
            brush.color(0xD8C0FF, 0.8 * out).sprite(Ink.FACE, 0, spirit, 0.7 * breath, (float) (0.2 * Math.sin(time * 4)));
        }
    }

    /** Requiem : des notes sombres sortent de sa bouche, puis tombent en tournant sur la cible. */
    private void song(Brush brush, float time) {
        double singing = pulse(time, 0.25, 0.2, arrive(), 0.2);
        if (lead && singing > 0) {
            Vec3 mouth = mouth().add(forward.scale(0.3 * breath));
            for (int k = 0; k < 4; k++) {
                double life = (time * 1.2 + k / 4.0) % 1;
                Vec3 at = brush.closer(mouth.add(side.scale(0.3 * breath * Math.sin(life * 6 + k))).add(0, life * 0.9 * breath, 0), 0.2);
                brush.bright().color(0xA080E0, singing * Math.sin(Math.PI * life)).sprite(Ink.NOTE, 0, at, 0.35 * breath, (float) (0.3 * Math.sin(time * 5 + k)));
            }
        }
        if (!hit) {
            return;
        }
        double falling = pulse(time, arrive() - 0.2, 0.2, end(), 0.3);
        if (falling <= 0) {
            return;
        }
        Vec3 feet = shown(target, 0, brush);
        Vec3 head = shown(target, 1, brush);
        double far = girth(target) * 0.7;
        for (int k = 0; k < 5; k++) {
            double life = (time * 0.9 + k / 5.0) % 1;
            double angle = k * 1.26 + time;
            Vec3 at = head.add(Math.cos(angle) * far, (1 - life) * 1.2 * power, Math.sin(angle) * far);
            brush.bright().color(0x8060C8, falling * Math.sin(Math.PI * life)).sprite(Ink.NOTE, 0, at, 0.4 * power, (float) angle);
        }
        brush.color(0x6A48B0, 0.5 * falling).band(Ink.HALO, feet.add(0, 0.04, 0), far * 1.3, far * 1.5, 0.4 * power, 10, 0);
    }
}
