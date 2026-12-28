package fr.cobblecopains.client.attack;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Vole-Vie, Méga-Sangsue et Giga-Sangsue : l'énergie de la cible s'échappe et revient soigner l'attaquant. Balance : elle passe dans les deux sens. */
final class DrainAttack extends Attack {
    private static final int GREEN = 0x9CF070;

    enum Style {
        /** Seulement des boules d'énergie, sans torsade. */
        ABSORB(0, 6, 0.9F, 0.75),
        /** Vampirisme : il mord, et des forces vert vif lui reviennent. */
        LEECH_LIFE(2, 6, 1F, 0.85),
        MEGA_DRAIN(2, 7, 1.1F, 0.9),
        GIGA_DRAIN(4, 8, 1.4F, 1),
        /** Balance : les deux partagent leurs PV, l'énergie va et vient. */
        PAIN_SPLIT(2, 6, 1.2F, 0.85),
        /** Dévorêve : il mange les rêves de la cible, une énergie rose et violette. */
        DREAM_EATER(3, 7, 1.3F, 0.95),
        /** Vampibaiser : un baiser vole vers la cible, et ses forces reviennent en rose. */
        DRAINING_KISS(2, 6, 1.1F, 0.85),
        /** Vol-Force : il aspire la force de la cible, en orange. */
        STRENGTH_SAP(2, 7, 1.1F, 0.9),
        /** Parabocharge : l'électricité de la cible lui revient en jaune. */
        PARABOLIC_CHARGE(3, 7, 1.1F, 0.9);

        private final int strands;
        private final int orbs;
        private final float duration;
        private final double size;

        Style(int strands, int orbs, float duration, double size) {
            this.strands = strands;
            this.orbs = orbs;
            this.duration = duration;
            this.size = size;
        }
    }

    private final Style style;
    private final int tint;
    private final int light;
    private final Look look;

    private boolean caught;
    private boolean healed;

    /** Giga-Sangsue : l'herbe sous la cible meurt et devient terre, des fleurs poussent autour de l'attaquant. */
    private static final BlockState[] BLOOM = {Blocks.POPPY.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.DANDELION.defaultBlockState(),
            Blocks.FERN.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState()};

    /** Un bloc qui change : la terre sur l'herbe morte, une fleur ou un buisson mort qui pousse. */
    private record Change(BlockState state, BlockPos pos, Vec3 base, double size, float born, double turn) { }

    private final List<Change> changes = new ArrayList<>();

    DrainAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
        boolean split = style == Style.PAIN_SPLIT;
        boolean dream = style == Style.DREAM_EATER;
        boolean kiss = style == Style.DRAINING_KISS;
        boolean leech = style == Style.LEECH_LIFE;
        boolean sap = style == Style.STRENGTH_SAP;
        boolean volt = style == Style.PARABOLIC_CHARGE;
        this.tint = split ? 0xC070FF : dream ? 0xE070FF : kiss ? 0xFF70B8 : leech ? 0xFF6070 : sap ? 0xFFA040 : volt ? 0xFFE040 : GREEN;
        this.light = split ? 0xFFB8E8 : dream ? 0xFFC8F0 : kiss ? 0xFFD8EC : leech ? 0xFFD0D8 : sap ? 0xFFE0B0 : volt ? 0xFFF8C0 : 0xE4FFB8;
        this.look = split || dream ? Look.MAGIC : kiss ? Look.PETAL : style == Style.PARABOLIC_CHARGE ? Look.ELECTRIC : Look.GRASS;
    }

    /** Quand l'énergie commence à sortir. Si l'attaque rate, il n'y a presque rien à prendre. */
    private float start() {
        return charge + travel;
    }

    /** Quand l'énergie a fini de passer. */
    private float drained() {
        return start() + (hit ? style.duration : 0.5F);
    }

    @Override
    protected float end() {
        return drained() + ((reach() > 0 || style == Style.DRAINING_KISS) && hit ? 0.8F : 0);
    }

    /** Jusqu'où l'herbe meurt autour de la cible, selon l'attaque ; 0 si elle ne meurt pas. */
    private double reach() {
        return switch (style) {
            case GIGA_DRAIN -> 1.6;
            case STRENGTH_SAP -> 1.3;
            case MEGA_DRAIN -> 1.2;
            case LEECH_LIFE -> 0.9;
            case ABSORB -> 0.8;
            default -> 0;
        };
    }

    /** Vampibaiser : des pétales tombent autour de la cible. */
    private Spread petals;

    /** Giga-Sangsue : l'herbe meurt autour de la cible, en partant d'elle. */
    private void wither() {
        Vec3 ground = ground(aim());
        double radius = girth(target) * 0.6 + reach() * Math.min(1.4, power);
        int range = (int) Math.ceil(radius);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                double cx = Math.floor(ground.x) + x + 0.5;
                double cz = Math.floor(ground.z) + z + 0.5;
                double far = Math.hypot(cx - ground.x, cz - ground.z);
                double top = groundBelow(level, new Vec3(cx, ground.y + 2, cz));
                BlockPos pos = BlockPos.containing(cx, top - 0.01, cz);
                BlockState real = level.getBlockState(pos);
                if (far > radius || Math.abs(top - ground.y) >= 2 || !(real.is(Blocks.GRASS_BLOCK) || real.is(Blocks.MOSS_BLOCK)) || random.nextFloat() < far / radius * 0.5) {
                    continue;
                }
                float born = start() + (float) (far * 0.12);
                changes.add(new Change(random.nextInt(4) == 0 ? Blocks.ROOTED_DIRT.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState(), pos, Vec3.ZERO, 1, born, 0));
                if (random.nextInt(5) == 0 && far > girth(target) * 0.5) {
                    changes.add(new Change(Blocks.DEAD_BUSH.defaultBlockState(), pos, new Vec3(cx, top, cz), between(0.6, 0.9), born + 0.15F, between(0, Math.PI)));
                }
            }
        }
    }

    /** Giga-Sangsue : les forces revenues font pousser des fleurs autour de l'attaquant. */
    private void bloom(float at) {
        Vec3 feet = body(attacker, 0);
        for (int k = 0; k < 10; k++) {
            Vec3 out = forward.yRot((float) Math.toRadians(36 * k + between(-12, 12)));
            Vec3 spot = feet.add(out.scale(girth(attacker) * 0.6 + between(0.3, 1.3)));
            spot = new Vec3(spot.x, groundBelow(level, spot.add(0, 1.5, 0)), spot.z);
            changes.add(new Change(BLOOM[k % BLOOM.length], null, spot, between(0.7, 1.0) * Math.min(1.4, breath), at + 0.04F * k, between(0, Math.PI)));
        }
    }

    /** La terre, les buissons morts et les fleurs, qui disparaissent à la fin. */
    private void drawChanges(Brush brush, float time) {
        double gone = 1 - ease((time - drained() - 0.3) / 0.4);
        for (Change change : changes) {
            double grow = ease((time - change.born) / 0.2) * gone;
            if (grow <= 0.01) {
                continue;
            }
            if (change.base == Vec3.ZERO) {
                // La terre monte à la surface, puis l'herbe revient
                Vec3 middle = Vec3.atCenterOf(change.pos);
                double h = 0.503 * grow;
                brush.state(change.state, new Vec3(middle.x, change.pos.getY() + 1.003 - h, middle.z), new Vec3(0.503, 0, 0), new Vec3(0, h, 0), new Vec3(0, 0, 0.503));
            } else {
                double s = change.size * grow;
                Vec3 x = new Vec3(Math.cos(change.turn), 0, Math.sin(change.turn)).scale(s / 2);
                Vec3 z = new Vec3(-Math.sin(change.turn), 0, Math.cos(change.turn)).scale(s / 2);
                brush.state(change.state, change.base.add(0, s / 2, 0), x, new Vec3(0, s / 2, 0), z);
            }
        }
    }

    private Vec3 source() {
        return hit ? body(target, 0.5) : aim().add(0, 0.2, 0);
    }

    @Override
    protected void tick(float time) {
        Vec3 home = body(attacker, 0.55);
        if (time > 0.2F && time < charge) {
            gather(look, home, girth(attacker));
        }
        if (time < start() || time > drained()) {
            return;
        }
        Vec3 source = source();
        if (!caught) {
            caught = true;
            if (reach() > 0 && hit && lead) {
                wither();
            }
            if (style == Style.DRAINING_KISS && hit && lead) {
                petals = new Spread(level, random, ground(aim()), girth(target) * 0.6 + 1.3 * Math.min(1.4, power), Spread.petals(), start(), drained() + 0.55F, 0.06).thin(random, 0.6).above();
            }
            if (style == Style.PARABOLIC_CHARGE && lead) {
                // Le courant brûle le sol tout autour de lui
                Vec3 feet = body(attacker, 0);
                for (int k = 0; k < 6; k++) {
                    double angle = k * Math.PI / 3 + between(-0.3, 0.3);
                    Vec3 spot = feet.add(Math.cos(angle) * (girth(attacker) * 0.6 + between(0.4, 1.4)), 0, Math.sin(angle) * (girth(attacker) * 0.6 + between(0.4, 1.4)));
                    add(new Mark(level, Ink.SCORCH, Ink.SCORCH_GLOW, new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)), spot.z), between(0.4, 0.7) * Math.min(1.2, power), 4, (int) (20 * (end() - start()))));
                }
            }
            burst(source, tint, (hit ? 1.4 : 0.7) * power);
            knock(0.14);
            scatter(look, source, hit ? 10 : 4, 0.16 * power, 0.28 * power);
        }
        if (!hit) {
            return;
        }
        shiver(0.04);
        // La cible perd ses forces
        Vec3 away = anywhere(-0.6).scale(girth(target) * 0.9);
        add(Bit.sprite(Ink.SPARK, source.add(away), 10, random).speed(away.scale(-1 / 10.5)).color(tint, 1).size(0.3 * power, 0.12 * power));
        if (time > start() + 0.4F) {
            if (!healed) {
                healed = true;
                if (style == Style.GIGA_DRAIN && lead) {
                    bloom(time);
                }
                add(Bit.sprite(Ink.RING, home, 10, random).color(light, 1).size(girth(attacker), girth(attacker) * 3));
            }
            double angle = between(0, Math.PI * 2);
            double far = girth(attacker) * 0.85;
            Vec3 spot = body(attacker, between(0, 0.5)).add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
            add(Bit.sprite(Ink.SPARK, spot, 15, random).speed(new Vec3(0, 0.07, 0)).color(random.nextBoolean() ? light : tint, 1).size(0.4 * breath, 0.12));
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (!changes.isEmpty()) {
            drawChanges(brush, time);
        }
        if (petals != null) {
            petals.draw(brush, time);
        }
        Vec3 home = shown(attacker, 0.55, brush);
        double charging = pulse(time, 0.2, 0.4, start(), 0.2);
        brush.bright().color(tint, 0.5 * charging).sprite(Ink.GLOW, 0, home, girth(attacker) * 3 * charging, 0);
        if (style == Style.DRAINING_KISS && time > charge - 0.2F && time < start() + 0.2F) {
            // Le baiser : un cœur qui grandit devant sa bouche, puis s'envole
            double fly = ease((time - charge) / travel);
            Vec3 at = brush.closer(mouth().add(forward.scale(0.2 * breath)).lerp(source(), fly), 0.3 * power);
            double beat = ease((time - charge + 0.2) / 0.2) * (1 - ease((time - start()) / 0.2));
            brush.bright().color(0xFF90D0, 0.5 * beat).sprite(Ink.GLOW, 0, at, 1.2 * power, 0);
            brush.color(0xFFFFFF, 1).sprite(Ink.HEART, 0, at, 0.6 * power * beat * (1 + 0.12 * Math.sin(time * 25)), 0);
        }
        if (time < start()) {
            return;
        }
        Vec3 source = source();
        double shown = pulse(time, start(), 0.15, drained(), 0.25);
        if (hit) {
            double around = girth(target) * (1.15 - 0.25 * (time - start()) / style.duration);
            brush.color(tint, 0.28 * shown).bubble(Ink.HALO, source, around, target.getBbHeight() * 0.6 + 0.2, 1, 3, time);
            brush.color(tint, 0.4 * ease((time - start() - 0.35) / 0.3) * shown).sprite(Ink.GLOW, 0, home, girth(attacker) * 3, 0);
        }
        // Elle part de la cible, puis la quitte
        double head = ease((time - start()) / 0.4) * (hit ? 1 : 0.35);
        double tail = ease((time - drained() + 0.4) / 0.4) * head;
        if (head - tail < 0.03) {
            return;
        }
        int steps = 24;
        double size = style.size * power;
        for (int strand = 0; strand < style.strands; strand++) {
            Vec3[] path = new Vec3[steps + 1];
            double[] thin = new double[steps + 1];
            double[] wide = new double[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double part = tail + (head - tail) * i / steps;
                path[i] = strand(source, home, strand, part, time);
                thin[i] = (0.05 + 0.02 * Math.sin(part * 20 + time * 20)) * size * Math.min(1, (steps - i + 0.5) / 4);
                wide[i] = thin[i] * 2.4;
            }
            brush.bright().color(strand % 2 == 0 ? tint : light, 1).tube(Ink.BEAM_CORE, path, thin, 6, 1.4, -time * 5);
            brush.color(tint, 0.55 * shown).tube(Ink.HALO, path, wide, 6, 2, -time * 6);
        }
        for (int i = 0; i < style.orbs; i++) {
            // Des boules d'énergie glissent le long des brins
            double part = (time * 1.1 + (double) i / style.orbs) % 1;
            if (part > tail && part < head) {
                // Balance : une boule sur deux repart vers la cible
                double along = style == Style.PAIN_SPLIT && i % 2 == 1 ? 1 - part : part;
                Vec3 at = strand(source, home, i, along, time);
                double orb = (0.16 + 0.05 * (i % 3)) * size * Math.min(1, (1 - part) * 5);
                brush.color(tint, 0.7).sprite(Ink.GLOW, 0, at, orb * 5, 0);
                brush.color(light, 1).bubble(Ink.BEAM_CORE, at, orb, orb, 1, 2, time * 2);
            }
        }
    }

    /** Un point d'un brin, de la cible (0) à l'attaquant (1). */
    private Vec3 strand(Vec3 from, Vec3 to, int strand, double part, float time) {
        double angle = Math.PI * 2 * strand / Math.max(3, style.strands) + part * 7 - time * 5;
        double far = (0.5 * Math.sin(Math.PI * part) + 0.15 * (1 - part)) * style.size * power;
        return from.lerp(to, part).add(side.scale(Math.cos(angle) * far)).add(0, Math.sin(angle) * far, 0);
    }
}
