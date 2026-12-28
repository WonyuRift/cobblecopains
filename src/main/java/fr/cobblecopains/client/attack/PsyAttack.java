package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Les pouvoirs de l'esprit : soulever la cible, la fixer d'un œil, voir l'avenir, changer le terrain, copier, échanger, entraver, frapper, se transformer. */
final class PsyAttack extends Attack {
    private static final int PINK = 0xFF70C8;
    private static final int VIOLET = 0xB080FF;

    enum Style {
        /** Psyko : la cible est soulevée et secouée dans des anneaux roses. */
        PSYCHIC(1),
        /** Renversement : la cible est soulevée et retournée tête en bas. */
        TOPSY_TURVY(1),
        /** Extrasenseur : un grand œil s'ouvre sur la cible. */
        EXTRASENSORY(0.6F),
        /** Prescience : une boule de lumière monte vers le ciel. Le coup tombera plus tard. */
        FUTURE_SIGHT(0.9F),
        /** Zone Magique : une grande pièce de lumière enferme le combat. */
        MAGIC_ROOM(1.4F),
        /** Zone Étrange : comme Zone Magique, en orange. */
        WONDER_ROOM(1.4F),
        /** Gravité : comme Zone Magique, en violet sombre, tout est plaqué au sol. */
        GRAVITY(1.4F),
        /** Distorsion : une pièce violette aux murs qui se tordent, les plus lents y passent devant. */
        TRICK_ROOM(1.4F),
        /** Échange Psy : ce qui le gênait part en bulles violettes sur la cible. */
        PSYCHO_SHIFT(0.8F),
        /** Imitation : le visage de la cible vole jusqu'à lui. */
        ROLE_PLAY(0.8F),
        /** Passe-Passe : deux paquets lumineux se croisent. */
        SWITCHEROO(0.7F),
        /** Tour de Magie : un tour de magicien, les objets s'échangent dans un nuage de fumée. */
        TRICK(0.8F),
        /** Copie-Type : une lueur de toutes les couleurs vole de la cible jusqu'à lui, il prend ses couleurs. */
        REFLECT_TYPE(0.8F),
        /** Choc Mental : des ondes roses, la cible tangue dans deux anneaux. */
        CONFUSION(0.6F),
        /** Vague Psy : des anneaux roses et bleus ondulent jusqu'à la cible. */
        PSYWAVE(0.5F),
        /** Permuforce : deux boules rouges se croisent, l'attaque s'échange. */
        POWER_SWAP(0.7F),
        /** Permugarde : deux boules bleues se croisent, la défense s'échange. */
        GUARD_SWAP(0.7F),
        /** Échange : deux boules violettes se croisent, chacun prend le talent de l'autre. */
        SKILL_SWAP(0.7F),
        /** Boost : des anneaux tournent sur la cible, et ses forces sont copiées sur lui. */
        PSYCH_UP(0.9F),
        /** Entrave : un sceau se referme autour de la cible, puis une croix rouge. */
        DISABLE(0.8F),
        /** Morphing : des anneaux le parcourent, un éclair, puis il a la forme de la cible. */
        TRANSFORM(1F),
        /** Possessif : un sceau de runes se forme autour de lui, puis s'étend sur tout le terrain. */
        IMPRISON(0.9F),
        /** Anti-Soin : un cercle de runes vertes se resserre sur la cible, une croix de soin y apparaît, puis elle est barrée. */
        HEAL_BLOCK(0.9F);

        /** Combien de temps l'effet dure après le trajet. */
        private final float hold;

        Style(float hold) {
            this.hold = hold;
        }
    }

    private final Style style;
    private boolean done;

    PsyAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
    }

    /** Quand l'effet arrive sur la cible. */
    private float arrive() {
        return charge + travel;
    }

    /** La fin des effets : la lumière, l'œil, les anneaux. */
    private float close() {
        return arrive() + style.hold;
    }

    @Override
    protected float end() {
        // Les blocs soulevés restent un peu après la fin des effets
        boolean hovers = hit && (style == Style.EXTRASENSORY || style == Style.CONFUSION || style == Style.TOPSY_TURVY);
        return close() + (hovers ? 0.6F : 0);
    }

    private Vec3 eyes() {
        return mouth().add(0, 0.12 * breath, 0);
    }

    /** Le milieu de la cible, ou le sol à côté si l'attaque rate. */
    private Vec3 spot() {
        return hit ? body(target, 0.5) : aim().add(0, 0.3, 0);
    }

    @Override
    protected void tick(float time) {
        if (time > 0.2F && time < charge && random.nextInt(2) == 0) {
            // Ses yeux s'allument, l'énergie se rassemble
            Vec3 away = anywhere(-0.5).scale(girth(attacker) * 1.2);
            add(Bit.sprite(Ink.SPARK, eyes().add(away), 10, random).speed(away.scale(-1 / 10.5)).color(random.nextBoolean() ? PINK : VIOLET, 1).size(0.25 * breath, 0.08));
        }
        if (!done && time >= arrive()) {
            done = true;
            arrived();
        }
        if (time < arrive() || time > close()) {
            return;
        }
        double since = time - arrive();
        switch (style) {
            case PSYCHIC, TOPSY_TURVY -> {
                if (hit) {
                    // Soulevée, elle tourne un peu et tremble
                    double lift = Math.sin(Math.PI * Math.min(1, since / style.hold));
                    Nudge.move(target, new Vec3(0, 0.35 * power * lift, 0));
                    if (style == Style.TOPSY_TURVY) {
                        // Retournée tête en bas, puis remise à l'endroit
                        Nudge.tilt(target, forward, 180 * lift);
                    }
                    Nudge.turn(target, 18 * Math.sin(since * 14) * lift);
                    shiver(0.03);
                }
                Vec3 spot = spot().add(anywhere(-1).scale(girth(target) * 1.1));
                add(Bit.sprite(Ink.SPARK, spot, 14, random).speed(new Vec3(0, 0.05, 0)).whirl(spot(), 0.3).color(random.nextBoolean() ? PINK : VIOLET, 1).size(0.3 * power, 0.08));
            }
            case FUTURE_SIGHT -> {
                Vec3 orb = sky(since);
                add(Bit.sprite(Ink.SPARK, orb, 12, random).speed(anywhere(0).scale(0.03)).color(VIOLET, 1).size(0.3 * breath, 0.08));
            }
            case MAGIC_ROOM, TRICK_ROOM, WONDER_ROOM, GRAVITY -> {
                if (random.nextInt(2) == 0) {
                    Vec3 middle = room();
                    Vec3 spot = middle.add(between(-1, 1) * reach(), between(-0.4, 0), between(-1, 1) * reach());
                    add(Bit.sprite(Ink.SPARK, new Vec3(spot.x, groundBelow(level, spot.add(0, 2, 0)) + 0.1, spot.z), 24, random).speed(new Vec3(0, 0.04, 0)).color(random.nextBoolean() ? roomTint() : PINK, 1).size(0.3, 0.08));
                }
            }
            case PSYCHO_SHIFT -> {
                if (hit) {
                    shiver(0.02);
                    if (random.nextInt(2) == 0) {
                        add(Bit.sprite(Ink.BUBBLE, body(target, between(0.3, 1)).add(anywhere(-1).scale(girth(target) * 0.6)), 14, random).speed(new Vec3(0, 0.04, 0)).color(0xC070FF, 1).size(0.16 * power, 0.28 * power));
                    }
                }
            }
            case CONFUSION -> {
                if (hit) {
                    // Elle tangue et tremble
                    double fade = 1 - since / style.hold;
                    Nudge.turn(target, 12 * Math.sin(since * 30) * fade);
                    shiver(0.02);
                }
            }
            case TRANSFORM -> {
                if (hit && since < 0.4 && random.nextInt(2) == 0) {
                    Vec3 at = body(attacker, between(0, 1)).add(anywhere(-1).multiply(1, 0, 1).scale(girth(attacker)));
                    add(Bit.sprite(Ink.SPARK, at, 14, random).speed(new Vec3(0, 0.05, 0)).color(random.nextBoolean() ? PINK : 0xFFFFFF, 1).size(0.25 * breath, 0.08));
                }
            }
            default -> { }
        }
    }

    /** Psyko : des blocs arrachés au sol flottent autour de la cible. */
    private Crater lifted;

    /** Les autres attaques psy soulèvent aussi quelques blocs : moins, et moins haut. */
    private void hover(Style style) {
        int count;
        double lift;
        Vec3 center;
        double inner;
        switch (style) {
            case TOPSY_TURVY -> { count = hit ? 11 : 0; lift = 2.2; center = body(target, 0); inner = girth(target) * 0.5 + 0.5; }
            case EXTRASENSORY -> { count = hit ? 7 : 0; lift = 1.4; center = body(target, 0); inner = girth(target) * 0.5 + 0.4; }
            case CONFUSION -> { count = hit ? 5 : 0; lift = 0.9; center = body(target, 0); inner = girth(target) * 0.5 + 0.4; }
            // Les zones : des blocs flottent sur le bord de la pièce
            case MAGIC_ROOM, WONDER_ROOM, TRICK_ROOM -> { count = 10; lift = 1.3; center = room(); inner = 2.6; }
            default -> { return; }
        }
        if (count == 0) {
            return;
        }
        Vec3 floor = new Vec3(center.x, groundBelow(level, center.add(0, 1.5, 0)), center.z);
        lifted = new Crater();
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI * 2 / count + between(-0.25, 0.25);
            double out = inner + between(0, 1.4) * Math.min(1.3, power);
            Vec3 spot = floor.add(Math.cos(angle) * out, 0, Math.sin(angle) * out);
            lifted.levitate(level, random, spot, between(0.5, 1) * lift * Math.min(1.3, power), arrive() + (float) between(0, 0.2), end() - (float) between(0.25, 0.35));
        }
    }

    /** L'effet arrive. */
    private void arrived() {
        if (lead) {
            hover(style);
        }
        if ((style == Style.PSYCHIC || style == Style.GRAVITY) && lead) {
            Vec3 center = style == Style.PSYCHIC ? body(target, 0) : room();
            Vec3 floor = new Vec3(center.x, groundBelow(level, center.add(0, 1.5, 0)), center.z);
            if (style == Style.PSYCHIC && hit) {
                lifted = new Crater();
                double inner = girth(target) * 0.5 + 0.5;
                for (int i = 0; i < 15; i++) {
                    double angle = i * Math.PI * 2 / 15 + between(-0.2, 0.2);
                    double out = inner + between(0, 2.0) * Math.min(1.3, power);
                    Vec3 spot = floor.add(Math.cos(angle) * out, 0, Math.sin(angle) * out);
                    lifted.levitate(level, random, spot, between(1.1, 2.8) * Math.min(1.3, power), arrive() + (float) between(0, 0.2), close() - (float) between(0.3, 0.4));
                }
                add(new Mark(level, Ink.CRACK, null, floor, inner + 1.2 * power, 4, (int) (20 * style.hold) + 10));
                dust(floor, 1.0 * power, 10);
            } else if (style == Style.GRAVITY) {
                // Gravité : le sol est écrasé par plaques
                for (int i = 0; i < 6; i++) {
                    double angle = between(0, Math.PI * 2);
                    double out = Math.sqrt(between(0.05, 1)) * 3.5;
                    Vec3 spot = floor.add(Math.cos(angle) * out, 0, Math.sin(angle) * out);
                    spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1.5, 0)), spot.z);
                    add(new Mark(level, Ink.CRACK, null, spot, between(0.7, 1.3), 4, (int) (20 * style.hold) + 10));
                    dust(spot, 0.6, 4);
                }
            }
        }
        switch (style) {
            case PSYCHIC, EXTRASENSORY, TOPSY_TURVY -> {
                burst(spot(), style == Style.PSYCHIC ? PINK : 0xFFB0FF, (hit ? 1.4 : 0.8) * power);
                if (hit) {
                    knock(style == Style.PSYCHIC ? 0.05 : 0.15);
                    Shake.at(spot(), 0.5);
                }
            }
            case FUTURE_SIGHT -> burst(eyes(), VIOLET, 1.1 * breath);
            case MAGIC_ROOM, TRICK_ROOM, WONDER_ROOM, GRAVITY -> {
                Shake.at(room(), 0.4);
                burst(room(), roomTint(), 1.6);
            }
            case PSYCHO_SHIFT -> {
                burst(spot(), 0xA040C0, (hit ? 1.1 : 0.6) * power);
                if (hit) {
                    knock(0.05);
                }
            }
            case REFLECT_TYPE -> {
                burst(body(attacker, 0.6), 0xFFFFFF, 1.2 * breath);
                add(Bit.sprite(Ink.RING, body(attacker, 0.5), 10, random).color(0xD0F0FF, 1).size(girth(attacker), girth(attacker) * 3));
            }
            case ROLE_PLAY -> {
                burst(body(attacker, 0.6), PINK, 1.2 * breath);
                add(Bit.sprite(Ink.RING, body(attacker, 0.5), 10, random).color(0xFFD0F0, 1).size(girth(attacker), girth(attacker) * 3));
            }
            case SWITCHEROO -> {
                burst(body(attacker, 0.5), 0xFFE070, 0.9 * breath);
                burst(spot(), PINK, 0.9 * power);
            }
            case TRICK -> {
                // Pouf : un nuage de fumée de chaque côté
                for (Vec3 at : new Vec3[]{body(attacker, 0.5), spot()}) {
                    burst(at, VIOLET, 0.9 * power);
                    for (int i = 0; i < 8; i++) {
                        add(smoke(Look.NORMAL, at, random.nextInt(14, 22)).speed(anywhere(-0.2).scale(between(0.04, 0.1))).color(0xF0E8FF, 0.8).size(0.4 * power, 0.9 * power));
                    }
                }
            }
            case CONFUSION, PSYWAVE -> {
                burst(spot(), style == Style.PSYWAVE ? 0x90B0FF : PINK, (hit ? 1.1 : 0.7) * power);
                if (hit) {
                    knock(0.1);
                    Shake.at(spot(), 0.5);
                }
            }
            // Les éclats de Frappe Psy apparaissent autour de la cible
            case POWER_SWAP, GUARD_SWAP, SKILL_SWAP -> {
                burst(body(attacker, 0.5), swapTint(), 0.9 * breath);
                burst(spot(), swapTint(), 0.9 * power);
            }
            case DISABLE, HEAL_BLOCK -> {
                if (hit) {
                    burst(spot(), style == Style.HEAL_BLOCK ? 0x70E080 : 0xFF5868, 0.9 * power);
                    Shake.at(spot(), 0.3);
                }
            }
            case PSYCH_UP -> burst(spot(), PINK, (hit ? 1 : 0.6) * power);
            case IMPRISON -> {
                burst(body(attacker, 0.5), VIOLET, 1.1 * breath);
                Shake.at(body(attacker, 0), 0.4);
            }
            case TRANSFORM -> {
                burst(body(attacker, 0.6), 0xFFFFFF, 1.3 * breath);
                add(Bit.sprite(Ink.RING, body(attacker, 0.5), 10, random).color(0xFFD0F0, 1).size(girth(attacker), girth(attacker) * 3));
            }
        }
    }

    /** Prescience : où est la boule qui monte. */
    private Vec3 sky(double since) {
        return eyes().add(forward.scale(0.4 * breath)).add(0, ease(since / style.hold) * 5, 0);
    }

    /** Zone Magique : le milieu du combat, devant lui. L'attaque vise tout le terrain, pas la cible. */
    private Vec3 room() {
        return body(attacker, 0).add(forward.scale(3));
    }

    private double reach() {
        return 2.6;
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (lifted != null) {
            lifted.draw(brush, time);
        }
        // Ses yeux brillent, une aura rose l'entoure
        double charging = pulse(time, 0.2, 0.3, arrive(), 0.25);
        if (charging > 0) {
            aura(brush, PINK, charging * 0.8, time);
            brush.bright().color(PINK, 0.8 * charging).sprite(Ink.GLOW, 0, eyes(), 0.9 * breath, 0);
            brush.color(0xFFFFFF, charging).sprite(Ink.FLASH, 0, eyes(), 0.35 * breath, time * 4);
        }
        switch (style) {
            case PSYCHIC, TOPSY_TURVY -> psychic(brush, time);
            case EXTRASENSORY -> eye(brush, time);
            case FUTURE_SIGHT -> future(brush, time);
            case MAGIC_ROOM, TRICK_ROOM, WONDER_ROOM, GRAVITY -> room(brush, time);
            case PSYCHO_SHIFT -> shift(brush, time);
            case ROLE_PLAY -> copy(brush, time);
            case REFLECT_TYPE -> reflect(brush, time);
            case SWITCHEROO, TRICK, POWER_SWAP, GUARD_SWAP, SKILL_SWAP -> swap(brush, time);
            case PSYCH_UP -> psychUp(brush, time);
            case CONFUSION -> confusion(brush, time);
            case PSYWAVE -> psywave(brush, time);
            case DISABLE, HEAL_BLOCK -> disable(brush, time);
            case TRANSFORM -> transform(brush, time);
            case IMPRISON -> imprison(brush, time);
        }
    }

    private int roomTint() {
        return style == Style.TRICK_ROOM ? 0xB070FF : style == Style.WONDER_ROOM ? 0xFFB050 : style == Style.GRAVITY ? 0x7050C8 : 0x80D0FF;
    }

    /** Échange Psy : quatre bulles sombres passent de lui à la cible. */
    private void shift(Brush brush, float time) {
        Vec3 mine = shown(attacker, 0.6, brush);
        Vec3 theirs = hit ? shown(target, 0.6, brush) : spot();
        for (int i = 0; i < 4; i++) {
            double done = (time - charge + 0.05 - i * 0.05) / travel;
            if (done <= 0 || done >= 1) {
                continue;
            }
            double angle = i * Math.PI / 2 + done * 6;
            double wide = 0.45 * power * Math.sin(Math.PI * done);
            Vec3 at = mine.lerp(theirs, ease(done)).add(side.scale(Math.cos(angle) * wide)).add(0, Math.sin(angle) * wide, 0);
            brush.bright().color(0x9040C0, 0.7).sprite(Ink.GLOW, 0, at, 0.9 * power, 0);
            brush.color(0x7030A0, 1).bubble(Ink.BEAM_CORE, at, 0.13 * power, 0.13 * power, 1, 2, time * 3);
            brush.color(0xE0B0FF, 0.9).sprite(Ink.BUBBLE, 0, brush.closer(at, 0.2 * power), 0.4 * power, 0);
        }
    }

    /** Des ondes roses vont vers la cible, puis des anneaux la tiennent en l'air. */
    private void psychic(Brush brush, float time) {
        waves(brush, time, PINK);
        double held = pulse(time, arrive(), 0.12, close(), 0.25);
        if (held <= 0) {
            return;
        }
        Vec3 middle = hit ? shown(target, 0.5, brush) : spot();
        double far = (hit ? girth(target) : 0.5) * 1.2;
        brush.bright().color(PINK, 0.35 * held).sprite(Ink.GLOW, 0, brush.closer(middle, far * 0.6), far * 3, 0);
        for (int i = 0; i < 3; i++) {
            double tilt = i * 1.05 + time * 2;
            Vec3 a = new Vec3(Math.cos(tilt), 0, Math.sin(tilt));
            Vec3 b = new Vec3(0, 1, 0).scale(Math.cos(i * 0.7)).add(a.cross(new Vec3(0, 1, 0)).scale(Math.sin(i * 0.7)));
            brush.color(i == 1 ? VIOLET : PINK, 0.9 * held).hoop(Ink.BEAM, middle, a, b.normalize(), far, 0.04 * power, 1.5, time * 4);
            brush.color(PINK, 0.4 * held).hoop(Ink.HALO, middle, a, b.normalize(), far, 0.12 * power, 2, time * 4);
        }
    }

    /** Extrasenseur : un grand œil s'ouvre devant la cible et la fixe. */
    private void eye(Brush brush, float time) {
        waves(brush, time, 0xFFB0FF);
        double open = pulse(time, arrive() - 0.1, 0.15, close(), 0.2);
        if (open <= 0) {
            return;
        }
        Vec3 middle = (hit ? shown(target, 0.6, brush) : spot()).add(0, 0.6 * power, 0);
        double size = (hit ? girth(target) : 0.5) * 1.6 + 0.6 * power;
        brush.bright().color(VIOLET, 0.5 * open).sprite(Ink.GLOW, 0, brush.closer(middle, size * 0.3), size * 2.2, 0);
        brush.color(0xFFD8FF, open).sprite(Ink.EYE, 0, brush.closer(middle, size * 0.4), size * open, 0);
        brush.color(0xFFFFFF, 0.45 * open).sprite(Ink.RAY, 0, brush.closer(middle, size * 0.3), size * 1.6, time * 2);
    }

    /** Prescience : la boule monte et disparaît dans le ciel. */
    private void future(Brush brush, float time) {
        double grown = ease((time - 0.3) / (charge - 0.3));
        if (time < arrive() && grown > 0) {
            brush.bright().color(VIOLET, 0.7).sprite(Ink.GLOW, 0, eyes(), 1.4 * breath * grown, 0);
            brush.color(0xFFE8FF, 1).bubble(Ink.BEAM_CORE, eyes(), 0.14 * breath * grown, 0.14 * breath * grown, 1, 2, time * 2);
        }
        double shown = pulse(time, arrive(), 0.05, close(), 0.2);
        if (shown <= 0) {
            return;
        }
        double since = time - arrive();
        Vec3 orb = sky(since);
        brush.bright().color(VIOLET, 0.7 * shown).sprite(Ink.GLOW, 0, orb, 1.6 * breath, 0);
        brush.color(0xFFE8FF, shown).bubble(Ink.BEAM_CORE, orb, 0.16 * breath, 0.16 * breath, 1, 2, time * 2);
        brush.color(PINK, 0.7 * shown).streak(Ink.HALO, orb, eyes().add(0, ease(since / style.hold) * 2, 0), 0.12 * breath);
        double flash = pulse(time, close() - 0.25, 0.08, close() - 0.12, 0.1);
        if (flash > 0) {
            brush.color(0xFFFFFF, flash).sprite(Ink.FLASH, 0, orb, 2.5 * breath, time * 3);
        }
    }

    /** Zone Magique : une grande boîte de lumière s'élève autour du combat. */
    private void room(Brush brush, float time) {
        double shown = pulse(time, charge, 0.4, close(), 0.4);
        if (shown <= 0) {
            return;
        }
        Vec3 middle = room();
        double far = reach();
        double tall = 2.2 * ease((time - charge) / 0.5);
        Vec3 bottom = new Vec3(middle.x, groundBelow(level, middle.add(0, 1, 0)) + 0.05, middle.z);
        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            // Distorsion : le haut tourne dans un sens, le bas dans l'autre
            double twist = style == Style.TRICK_ROOM ? 0.3 * Math.sin((time - charge) * 2.4) * ((i & 4) == 0 ? 1 : -1) : 0;
            corners[i] = bottom.add(new Vec3((i & 1) == 0 ? -far : far, (i & 4) == 0 ? 0 : tall, (i & 2) == 0 ? -far : far).yRot((float) twist));
        }
        int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] edge : edges) {
            Vec3[] path = {corners[edge[0]], corners[edge[1]]};
            brush.bright().color(style == Style.TRICK_ROOM ? 0xE4B8FF : 0xD8F0FF, 0.9 * shown).tube(Ink.BEAM_CORE, path, new double[]{0.03, 0.03}, 6, 1, time);
            brush.color(roomTint(), 0.5 * shown).tube(Ink.HALO, path, new double[]{0.1, 0.1}, 6, 1, -time);
        }
        if (style == Style.TRICK_ROOM) {
            // Des carrés montent et descendent entre les murs
            for (int k = 0; k < 3; k++) {
                double part = 0.5 + 0.45 * Math.sin(time * 2.2 + k * 2.1);
                int[] round = {0, 1, 3, 2, 0};
                Vec3[] path = new Vec3[5];
                for (int i = 0; i < 5; i++) {
                    path[i] = corners[round[i]].lerp(corners[round[i] + 4], part);
                }
                brush.color(k == 1 ? PINK : 0xB070FF, 1).tube(Ink.BEAM_CORE, path, new double[]{0.02, 0.02, 0.02, 0.02, 0.02}, 5, 1, time);
            }
        }
        brush.color(PINK, 0.5 * shown).band(Ink.RUNE, bottom, far * 0.7, far * 0.7, 0.4, 16, time * 2);
    }

    /** Imitation : le visage de la cible part vers lui. */
    private void copy(Brush brush, float time) {
        double going = (time - charge) / (travel + 0.3);
        if (going <= 0 || going >= 1) {
            if (time > arrive() + 0.3F) {
                aura(brush, PINK, pulse(time, arrive() + 0.3, 0.1, close(), 0.25), time);
            }
            return;
        }
        Vec3 from = hit ? shown(target, 0.6, brush) : spot();
        Vec3 to = shown(attacker, 0.6, brush);
        Vec3 at = from.lerp(to, ease(going)).add(0, Math.sin(Math.PI * going) * 0.8 * power, 0);
        double size = 0.8 * power * (1 - 0.3 * going);
        brush.bright().color(PINK, 0.6).sprite(Ink.GLOW, 0, at, size * 2, 0);
        brush.color(0xFFF0FA, 1).sprite(Ink.FACE, 0, at, size, (float) (Math.sin(time * 6) * 0.3));
    }

    /** Copie-Type : une lueur qui change de couleur vole de la cible jusqu'à lui, puis l'entoure. */
    private void reflect(Brush brush, float time) {
        int rgb = Mth.hsvToRgb((time * 0.8F) % 1, 0.55F, 1F);
        double going = (time - charge) / (travel + 0.3);
        if (going <= 0 || going >= 1) {
            if (time > arrive() + 0.3F) {
                aura(brush, rgb, pulse(time, arrive() + 0.3, 0.1, close(), 0.25), time);
            }
            return;
        }
        Vec3 from = hit ? shown(target, 0.6, brush) : spot();
        Vec3 to = shown(attacker, 0.6, brush);
        Vec3 at = from.lerp(to, ease(going)).add(0, Math.sin(Math.PI * going) * 0.8 * power, 0);
        double size = 0.5 * power;
        brush.bright().color(rgb, 0.7).sprite(Ink.GLOW, 0, at, size * 3, 0);
        for (int k = 0; k < 3; k++) {
            int ring = Mth.hsvToRgb((time * 0.8F + k / 3F) % 1, 0.6F, 1F);
            Vec3 a = side.scale(Math.cos(time * 3 + k)).add(forward.scale(Math.sin(time * 3 + k)));
            brush.color(ring, 0.9).hoop(Ink.BEAM, at, a, new Vec3(0, 1, 0), size * (0.6 + 0.25 * k), 0.03 * power, 1, time * (3 + k));
        }
        brush.color(0xFFFFFF, 1).sprite(Ink.FLASH, 0, at, size, time * 6);
    }

    /** Passe-Passe : un paquet part de lui, un autre de la cible, ils se croisent. */
    private void swap(Brush brush, float time) {
        double going = (time - charge + 0.1) / (travel + 0.2);
        if (going <= 0 || going >= 1) {
            return;
        }
        Vec3 mine = shown(attacker, 0.6, brush).add(forward.scale(attacker.getBbWidth() * 0.5));
        Vec3 theirs = hit ? shown(target, 0.6, brush) : spot();
        double lift = Math.sin(Math.PI * going) * 1.2 * power;
        Vec3 a = mine.lerp(theirs, ease(going)).add(side.scale(lift * 0.5)).add(0, lift, 0);
        Vec3 b = theirs.lerp(mine, ease(going)).add(side.scale(-lift * 0.5)).add(0, lift * 0.4, 0);
        double size = (style == Style.POWER_SWAP || style == Style.GUARD_SWAP || style == Style.SKILL_SWAP ? 0.3 : 0.22) * power;
        boolean trick = style == Style.TRICK;
        // Permuforce et Permugarde : deux boules de la même couleur
        boolean stats = style == Style.POWER_SWAP || style == Style.GUARD_SWAP || style == Style.SKILL_SWAP;
        // Tour de Magie : des paquets violets, et des points d'interrogation à la place des étoiles
        Ink mark = trick ? Ink.QUESTION : Ink.STAR;
        int glow = stats ? swapTint() : trick ? VIOLET : 0xFFE070;
        int core = stats ? Limb.mix(swapTint(), 0xFFFFFF, 0.6) : trick ? 0xE8D8FF : 0xFFF4C0;
        brush.bright().color(glow, 0.7).sprite(Ink.GLOW, 0, a, size * 5, 0);
        brush.color(core, 1).bubble(Ink.BEAM_CORE, a, size, size, 1, 2, time * 3);
        brush.color(stats ? glow : PINK, 0.7).sprite(Ink.GLOW, 0, b, size * 5, 0);
        brush.color(stats ? core : 0xFFD0F0, 1).bubble(Ink.BEAM_CORE, b, size, size, 1, 2, -time * 3);
        brush.color(0xFFFFFF, 0.8).sprite(mark, 0, a, size * 2, trick ? 0 : time * 8);
        brush.color(0xFFFFFF, 0.8).sprite(mark, 0, b, size * 2, trick ? 0 : -time * 8);
    }

    /** Permuforce : rouge comme l'attaque. Permugarde : bleu comme la défense. */
    private int swapTint() {
        return style == Style.POWER_SWAP ? 0xFF5040 : style == Style.SKILL_SWAP ? 0xB060FF : 0x4890FF;
    }

    /** Boost : des anneaux hypnotiques sur la cible, puis trois lueurs lui volent une copie de ses forces. */
    private void psychUp(Brush brush, float time) {
        Vec3 there = hit ? shown(target, 0.5, brush) : spot();
        double read = pulse(time, charge - 0.3, 0.2, arrive() + 0.25, 0.2);
        for (int i = 0; read > 0 && i < 3; i++) {
            double in = 1 - (time * 1.6 + i / 3.0) % 1;
            double size = girth(target) * (0.6 + 1.6 * in);
            brush.bright().color(i % 2 == 0 ? PINK : 0xFFE070, 0.9 * read * Math.sin(Math.PI * in)).sprite(Ink.RING, 0, brush.closer(there, girth(target)), size * 1.6, time * 2);
        }
        int[] colors = {0xFF6048, 0x58A0FF, 0xFFD850};
        Vec3 home = shown(attacker, 0.55, brush);
        for (int i = 0; i < 3; i++) {
            double done = (time - arrive() - i * 0.09) / 0.45;
            if (done > 0 && done < 1) {
                double angle = i * Math.PI * 2 / 3 + done * 5;
                double wide = 0.45 * power * Math.sin(Math.PI * done);
                Vec3 at = there.lerp(home, ease(done)).add(side.scale(Math.cos(angle) * wide)).add(0, Math.sin(angle) * wide, 0);
                brush.bright().color(colors[i], 0.8).sprite(Ink.GLOW, 0, at, 0.9 * power, 0);
                brush.color(colors[i], 1).bubble(Ink.BEAM_CORE, at, 0.13 * power, 0.13 * power, 1, 2, time * 3);
            }
        }
        double strong = pulse(time, arrive() + 0.45, 0.15, close(), 0.2);
        aura(brush, 0xFFD860, strong, time);
    }

    /** Choc Mental : des ondes roses, puis la cible tangue dans deux anneaux. */
    private void confusion(Brush brush, float time) {
        waves(brush, time, PINK);
        double held = pulse(time, arrive(), 0.08, close(), 0.2);
        if (held <= 0) {
            return;
        }
        Vec3 middle = hit ? shown(target, 0.5, brush) : spot();
        double far = (hit ? girth(target) : 0.5) * 1.1;
        brush.bright().color(PINK, 0.3 * held).sprite(Ink.GLOW, 0, brush.closer(middle, far * 0.6), far * 2.4, 0);
        for (int i = 0; i < 2; i++) {
            double tilt = 0.4 * Math.sin(time * 18 + i * Math.PI);
            Vec3 a = side.scale(Math.cos(tilt)).add(0, Math.sin(tilt), 0);
            brush.color(i == 0 ? PINK : VIOLET, 0.85 * held).hoop(Ink.BEAM, middle.add(0, (i - 0.5) * 0.4 * power, 0), a, forward, far, 0.035 * power, 1.5, time * 5);
        }
    }

    /** Vague Psy : des anneaux roses et bleus montent et descendent en allant vers la cible. */
    private void psywave(Brush brush, float time) {
        Vec3 from = eyes();
        Vec3 to = spot();
        Vec3 way = to.subtract(from).normalize();
        Vec3 up = way.cross(side).normalize();
        for (int i = 0; lead && i < 7; i++) {
            double done = (time - charge + 0.1 - i * 0.06) / (travel + 0.15);
            if (done > 0 && done < 1) {
                Vec3 at = from.lerp(to, done).add(up.scale(0.35 * power * Math.sin(done * Math.PI * 3 + i)));
                double radius = (0.2 + 0.1 * Math.sin(done * Math.PI * 4 + i) + 0.2 * done) * power;
                brush.bright().color(i % 2 == 0 ? PINK : 0x80A8FF, 0.85 * Math.min(1, (1 - done) * 4)).hoop(Ink.BEAM, at, side, up, radius, 0.04 * power, 1, time * 3);
            }
        }
        double held = pulse(time, arrive(), 0.08, close(), 0.25);
        if (held > 0) {
            Vec3 middle = hit ? shown(target, 0.5, brush) : spot();
            double far = hit ? girth(target) : 0.5;
            brush.bright().color(0x80A8FF, 0.35 * held).sprite(Ink.GLOW, 0, brush.closer(middle, far * 0.6), far * 2.6, 0);
        }
    }

    /** Entrave : un sceau de runes se resserre autour de la cible, puis une croix rouge. */
    private void disable(Brush brush, float time) {
        boolean heal = style == Style.HEAL_BLOCK;
        waves(brush, time, heal ? 0x70E080 : PINK);
        double held = pulse(time, arrive(), 0.1, close(), 0.25);
        if (held <= 0) {
            return;
        }
        Vec3 middle = hit ? shown(target, 0.5, brush) : spot();
        double far = hit ? girth(target) : 0.5;
        double radius = far * (2.2 - 1.1 * ease((time - arrive()) / 0.35));
        brush.bright().color(heal ? 0x70E080 : PINK, 0.7 * held).band(Ink.RUNE, middle.subtract(0, 0.15 * power, 0), radius, radius, 0.35 * power, 12, time * 3);
        if (heal && hit) {
            // La croix de soin, qui sera barrée
            Vec3 back = brush.closer(middle, far * 1.0);
            double arm = 0.36 * power * held;
            brush.color(0x60E070, 0.9 * held).streak(Ink.BEAM, brush.slide(back, -arm, 0), brush.slide(back, arm, 0), 0.2 * power);
            brush.streak(Ink.BEAM, brush.slide(back, 0, -arm), brush.slide(back, 0, arm), 0.2 * power);
            brush.color(0xE8FFE8, held).streak(Ink.BEAM_CORE, brush.slide(back, -arm * 0.9, 0), brush.slide(back, arm * 0.9, 0), 0.06 * power);
            brush.streak(Ink.BEAM_CORE, brush.slide(back, 0, -arm * 0.9), brush.slide(back, 0, arm * 0.9), 0.06 * power);
        }
        double cross = pulse(time, arrive() + 0.3, 0.08, close(), 0.25);
        if (cross > 0 && hit) {
            // Deux traits droits, face à la caméra
            Vec3 front = brush.closer(middle, far * 1.1);
            double arm = 0.45 * power * cross;
            for (int k = 0; k < 2; k++) {
                double s = k == 0 ? 1 : -1;
                brush.color(0xFF3848, 0.95 * cross).streak(Ink.BEAM, brush.slide(front, -arm, s * arm), brush.slide(front, arm, -s * arm), 0.22 * power);
                brush.color(0xFFE0E0, 0.9 * cross).streak(Ink.BEAM_CORE, brush.slide(front, -arm * 0.9, s * arm * 0.9), brush.slide(front, arm * 0.9, -s * arm * 0.9), 0.06 * power);
            }
        }
    }

    /** Possessif : deux bandes de runes se resserrent sur lui, puis un cercle de runes court sur le sol jusqu'aux autres. */
    private void imprison(Brush brush, float time) {
        Vec3 middle = shown(attacker, 0.5, brush);
        double far = girth(attacker);
        double formed = pulse(time, 0.25, 0.4, close(), 0.3);
        for (int k = -1; formed > 0 && k <= 1; k += 2) {
            double radius = far * (1.9 - 0.5 * formed);
            brush.bright().color(k > 0 ? VIOLET : PINK, 0.75 * formed).band(Ink.RUNE, middle.add(0, k * 0.25 * attacker.getBbHeight() - 0.15 * breath, 0), radius, radius, 0.3 * breath, 10, k * time * 2);
        }
        double spread = (time - arrive()) / 0.6;
        if (spread > 0 && spread < 1) {
            Vec3 feet = shown(attacker, 0, brush);
            Vec3 ground = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)) + 0.05, feet.z);
            double radius = far + 3.5 * ease(spread);
            brush.bright().color(VIOLET, 0.7 * (1 - spread)).band(Ink.RUNE, ground, radius, radius, 0.28, 24, time);
        }
    }

    /** Morphing : des anneaux le parcourent de haut en bas, un éclair, puis il a la forme de la cible. */
    private void transform(Brush brush, float time) {
        Vec3 feet = shown(attacker, 0, brush);
        double far = girth(attacker) * 1.1;
        double tall = attacker.getBbHeight();
        double scanning = pulse(time, 0.3, 0.1, arrive(), 0.1);
        for (int i = 0; scanning > 0 && i < 3; i++) {
            double done = ((time - 0.3) * 1.5 + i / 3.0) % 1;
            brush.bright().color(i % 2 == 0 ? PINK : 0xFFE8F8, 0.8 * scanning).band(Ink.BEAM, feet.add(0, tall * 1.1 * (1 - done), 0), far, far, 0.1 * breath, 5, time);
        }
        Vec3 middle = brush.closer(shown(attacker, 0.5, brush), far);
        double flash = pulse(time, arrive() - 0.08, 0.08, arrive() + 0.12, 0.15) + pulse(time, close() - 0.2, 0.06, close() - 0.02, 0.1);
        if (flash > 0) {
            brush.bright().color(0xFFFFFF, Math.min(1, flash)).sprite(Ink.FLASH, 0, middle, 2.4 * breath * Math.min(1, flash), time * 3);
        }
        if (hit && time > arrive() && time < close() - 0.1F) {
            // Son double a la forme de la cible, tourné comme lui
            brush.copy(target, feet, 180);
            brush.bright().color(PINK, 0.3 * pulse(time, arrive(), 0.1, close() - 0.1, 0.2)).sprite(Ink.GLOW, 0, middle, far * 3, 0);
        }
    }

    /** Des anneaux qui vont de lui à la cible. */
    private void waves(Brush brush, float time, int tint) {
        Vec3 from = eyes();
        Vec3 to = spot();
        Vec3 way = to.subtract(from).normalize();
        Vec3 up = way.cross(side).normalize();
        for (int i = 0; lead && i < 4; i++) {
            double done = (time - charge + 0.1 - i * 0.08) / (travel + 0.1);
            if (done > 0 && done < 1) {
                Vec3 at = from.lerp(to, done);
                double radius = (0.15 + 0.35 * done) * power;
                brush.bright().color(i % 2 == 0 ? tint : VIOLET, 0.9 * Math.min(1, (1 - done) * 4)).hoop(Ink.BEAM, at, side, up, radius, 0.04 * power, 1, time * 3);
            }
        }
    }
}
