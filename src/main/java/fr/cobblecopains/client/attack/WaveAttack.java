package fr.cobblecopains.client.attack;

import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Canicule, Vent Glace, Blizzard, Vent Féérique, Tempête Florale et Ébullilave : une grande vague part de l'attaquant et balaie tout devant elle, ou tout autour. */
final class WaveAttack extends Attack {
    private static final int WAVES = 4;
    private static final float GAP = 0.16F;

    enum Style {
        HEAT_WAVE, PETAL_BLIZZARD, LAVA_PLUME, ICY_WIND,
        /** Blizzard : le vent le plus froid, chargé de neige, qui gèle le sol. */
        BLIZZARD,
        /** Vent Féérique : un vent rose plein d'étincelles. */
        FAIRY_WIND,
        /** Poudreuse : un souffle doux, plein de flocons. */
        POWDER_SNOW,
        /** Survinsecte : il se débat, des vagues d'énergie verte partent vers les adversaires. */
        STRUGGLE_BUG,
        /** Cradovague : une gerbe de boue toxique, puis des vagues violettes tout autour. */
        SLUDGE_WAVE,
        /** Vent Argenté : un vent d'écailles argentées qui brillent. */
        SILVER_WIND,
        /** Vent Mauvais : un vent violet, plein d'ombres. */
        OMINOUS_WIND,
        /** Explonuit : une onde sombre part de lui dans tous les sens. */
        NIGHT_DAZE
    }

    private final Style style;
    private final boolean petals;
    private final double reach;
    private int struck;

    WaveAttack(Setup setup, Style style) {
        super(setup);
        this.style = style;
        this.petals = style == Style.PETAL_BLIZZARD;
        this.reach = body(attacker, 0).distanceTo(body(target, 0)) + target.getBbWidth();
    }

    private Look look() {
        return petals ? Look.PETAL : icy() ? Look.ICE : fairy() ? Look.MAGIC : ghost() ? Look.GHOST : bug() || silver() ? Look.BUG : sludge() ? Look.POISON : daze() ? Look.DARK : Look.FIRE;
    }

    private boolean icy() {
        return style == Style.ICY_WIND || style == Style.BLIZZARD || style == Style.POWDER_SNOW;
    }

    private boolean fairy() {
        return style == Style.FAIRY_WIND;
    }

    private boolean ghost() {
        return style == Style.OMINOUS_WIND;
    }

    private boolean daze() {
        return style == Style.NIGHT_DAZE;
    }

    private boolean silver() {
        return style == Style.SILVER_WIND;
    }

    private boolean sludge() {
        return style == Style.SLUDGE_WAVE;
    }

    private boolean bug() {
        return style == Style.STRUGGLE_BUG;
    }

    /** Blizzard, grand spectacle : le temps que le choc se calme. */
    private static final float AFTER = 0.8F;
    private List<Vec3[]> cracks = List.of();
    private Vec3 hitGround;

    @Override
    protected float end() {
        return charge + travel * 1.35F + WAVES * GAP + (style == Style.BLIZZARD ? AFTER : style == Style.HEAT_WAVE || style == Style.SLUDGE_WAVE || style == Style.LAVA_PLUME ? 0.6F : 0);
    }

    /** Canicule : un feu qui prend sur le vrai sol quand la vague passe. */
    private record Fire(net.minecraft.core.BlockPos pos, float born, float gone) { }

    private final java.util.List<Fire> fires = new java.util.ArrayList<>();
    /** Cradovague : le poison gagne le sol tout autour, au rythme de la vague. */
    private Spread spread;
    private boolean lit;

    /** Canicule : le sol s'enflamme dans le cône de la vague, au rythme de son avancée. */
    private void scorch() {
        Vec3 feet = feet();
        double far = reach + 1.2;
        int range = (int) Math.ceil(far);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                double cx = Math.floor(feet.x) + x + 0.5;
                double cz = Math.floor(feet.z) + z + 0.5;
                Vec3 out = new Vec3(cx - feet.x, 0, cz - feet.z);
                double distance = out.length();
                if (distance < girth(attacker) + 0.6 || distance > far || out.normalize().dot(forward) < Math.cos(0.6) || random.nextFloat() > 0.4) {
                    continue;
                }
                double top = groundBelow(level, new Vec3(cx, feet.y + 2, cz));
                if (Math.abs(top - feet.y) >= 2.5) {
                    continue;
                }
                float born = charge + travel * (float) Math.min(1.2, distance / reach) + random.nextFloat() * 0.08F;
                fires.add(new Fire(net.minecraft.core.BlockPos.containing(cx, top - 0.01, cz), born, Math.min(end() - 0.3F, born + 0.8F + random.nextFloat() * 0.3F)));
            }
        }
    }

    /** Les feux du sol, qui grandissent puis s'éteignent. */
    private void drawFires(Brush brush, float time) {
        net.minecraft.world.level.block.state.BlockState fire = net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState();
        for (Fire cell : fires) {
            double grow = ease((time - cell.born) / 0.15) * (1 - ease((time - cell.gone) / 0.3));
            if (grow <= 0.01) {
                continue;
            }
            Vec3 middle = Vec3.atCenterOf(cell.pos);
            double h = 0.5 * grow;
            brush.state(fire, new Vec3(middle.x, cell.pos.getY() + 1 + h, middle.z), new Vec3(0.5 * grow, 0, 0), new Vec3(0, h, 0), new Vec3(0, 0, 0.5 * grow));
        }
    }

    private Vec3 feet() {
        return body(attacker, 0);
    }

    @Override
    protected void tick(float time) {
        Vec3 feet = feet();
        if ((sludge() || style == Style.LAVA_PLUME) && lead && spread == null && time > charge - 0.05F) {
            // Le sol devient du mycélium violet (poison) ou du magma (lave) au passage de la vague
            Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
            if (style == Style.LAVA_PLUME && !lit) {
                lit = true;
                scorch();
            }
            spread = new Spread(level, random, floor, reach + 0.6, new net.minecraft.world.level.block.state.BlockState[]{(sludge() ? net.minecraft.world.level.block.Blocks.MYCELIUM : net.minecraft.world.level.block.Blocks.MAGMA_BLOCK).defaultBlockState()}, charge, end() - 0.45F, travel / Math.max(1, reach));
        }
        if (lead && spread == null && time > charge - 0.05F) {
            // Les autres vagues laissent aussi leur trace sur le sol qu'elles balaient
            Vec3 floor = new Vec3(feet.x, groundBelow(level, feet.add(0, 1, 0)), feet.z);
            double pace = travel / Math.max(1, reach);
            switch (style) {
                case PETAL_BLIZZARD -> spread = new Spread(level, random, floor, reach + 0.6, Spread.petals(), charge, end() - 0.45F, pace).thin(random, 0.6).above();
                case FAIRY_WIND -> spread = new Spread(level, random, floor, reach + 0.6, Spread.petals(), charge, end() - 0.45F, pace).thin(random, 0.35).above();
                case POWDER_SNOW, ICY_WIND -> spread = new Spread(level, random, floor, reach + 0.6, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SNOW.defaultBlockState()}, charge, end() - 0.45F, pace).thin(random, 0.6).above();
                case OMINOUS_WIND, NIGHT_DAZE -> spread = new Spread(level, random, floor, reach + 0.6, new net.minecraft.world.level.block.state.BlockState[]{net.minecraft.world.level.block.Blocks.SCULK.defaultBlockState()}, charge, end() - 0.45F, pace).thin(random, 0.7);
                default -> { }
            }
        }
        if (style == Style.HEAT_WAVE && lead && !lit && time > charge - 0.05F) {
            lit = true;
            scorch();
        }
        if (lead && time > 0.2F && time < charge) {
            for (int i = 0; i < 4; i++) {
                double angle = between(0, Math.PI * 2);
                double far = girth(attacker) * between(0.8, 1.2);
                Vec3 spot = feet.add(Math.cos(angle) * far, between(0, 1) * attacker.getBbHeight(), Math.sin(angle) * far);
                Bit bit = petals ? shard(look(), spot, 18).size(0.36 * breath, 0.3 * breath) : puff(look(), spot, 10).size(0.4 * breath, 0.1);
                add(bit.speed(new Vec3(0, 0.05, 0)).whirl(feet, 0.35));
            }
        }
        if (lead && bug() && time > 0.2F && time < charge) {
            // Il se débat
            Nudge.turn(attacker, 20 * Math.sin((time - 0.2) * 18));
        }
        if (lead && time > charge && time < charge + travel + WAVES * GAP) {
            double done = Math.min(1, (time - charge) / travel);
            for (int i = 0; i < 9; i++) {
                double angle = style == Style.HEAT_WAVE || icy() || fairy() || bug() || silver() || ghost() ? between(-0.75, 0.75) : between(-Math.PI, Math.PI);
                Vec3 way = forward.yRot((float) angle);
                Vec3 spot = feet.add(way.scale((petals ? between(0.3, 1) : 1) * done * reach + attacker.getBbWidth() * 0.4));
                double ground = groundBelow(level, spot.add(0, 1.5, 0));
                spot = new Vec3(spot.x, ground + between(0.1, 1.5) * power, spot.z);
                Bit bit = petals ? shard(look(), spot, random.nextInt(14, 26)).whirl(feet, 0.16).speed(way.scale(0.1).add(0, 0.03, 0)).size(0.42 * power, 0.3 * power)
                        : puff(look(), spot, random.nextInt(8, 15)).speed(way.scale(0.25).add(0, 0.03, 0)).size(0.7 * power, 0.15);
                add(ghost() ? bit.color(i % 2 == 0 ? 0xC8A0FF : 0x7050B0, 0.85) : silver() ? bit.color(i % 2 == 0 ? 0xF0F4FF : 0xC8D0E0, 0.85) : fairy() ? bit.color(i % 2 == 0 ? 0xFF8CD0 : 0xFFC0E8, 0.85) : bug() ? bit.color(i % 2 == 0 ? 0xB0E050 : 0xD8F8A0, 0.85) : bit);
                if ((fairy() || bug() || silver() || ghost()) && i < 3) {
                    add(Bit.sprite(Ink.SPARK, spot, random.nextInt(12, 20), random).speed(way.scale(0.16).add(0, 0.03, 0)).color(i == 0 || silver() ? 0xFFFFFF : ghost() ? 0xB080FF : bug() ? 0xA8E040 : 0xFF90D8, 1).size(0.32 * power, 0.08));
                }
                if (style == Style.BLIZZARD || style == Style.POWDER_SNOW) {
                    // De la neige à l'horizontale
                    add(Bit.sprite(Ink.SPARK, spot.add(0, between(0, 1.2) * power, 0), random.nextInt(10, 16), random).speed(way.scale(between(0.35, 0.5)).add(0, -0.02, 0)).color(0xFFFFFF, 1).size(0.3 * power, 0.14 * power));
                }
            }
            if (style == Style.BLIZZARD) {
                Shake.at(aim(), 0.35);
            }
        }
        if (lead && (style == Style.LAVA_PLUME || sludge() || daze()) && time > charge - 0.1F && time < charge + 0.5F) {
            // La lave (ou la boue toxique) gicle de tous les côtés
            for (int i = 0; i < 3; i++) {
                add(Bit.cube(sludge() ? Ink.MUD_CUBE : daze() ? Ink.DARK_CUBE : Ink.MAGMA_CUBE, body(attacker, 0.4), 40, random).speed(anywhere(0.35).scale(between(0.2, 0.36) * Math.sqrt(breath))).fall(0.03, 0.985)
                        .floor(groundBelow(level, feet.add(0, 0.5, 0)) + 0.06).size(between(0.14, 0.3) * breath, 0.08));
            }
            Shake.at(feet, 0.6);
        }
        if (struck < WAVES && time >= charge + travel + struck * GAP) {
            struck++;
            if (hit) {
                impact(look(), aim().add(0, between(-0.2, 0.2) * target.getBbHeight(), 0), struck == 1 ? 1.5 : 0.6);
                if (struck == 1 && style == Style.BLIZZARD) {
                    add(new Mark(level, Ink.FROST, null, ground(aim()), target.getBbWidth() * 0.6 + 1.8 * power, 10, 90));
                    burst(aim(), 0xE0F6FF, 1.6 * power);
                    // Grand spectacle : le gel fend le sol
                    hitGround = ground(aim());
                    cracks = cracks(hitGround, 9, 2.4 * power);
                    Shake.at(aim(), 1.3);
                }
                if (struck == 1 && icy()) {
                    // Le givre prend sur le sol
                    for (int i = 0; i < (style == Style.BLIZZARD ? 14 : style == Style.POWDER_SNOW ? 3 : 8); i++) {
                        Vec3 spot = ground(aim()).add(anywhere(-1).multiply(1, 0, 1).scale(target.getBbWidth() * 0.6 + 0.5 * power));
                        Vec3 way = anywhere(0).multiply(0.4, 0, 0.4).add(0, 1, 0).scale(between(0.3, 0.6) * power);
                        add(Bit.spike(Ink.CRYSTAL, new Vec3(spot.x, groundBelow(level, spot.add(0, 1, 0)) - 0.02, spot.z), way, random.nextInt(30, 45), random).color(0xC8ECFF, 1).lit());
                    }
                } else if (struck == 1 && !petals && !fairy() && !bug() && !sludge() && !silver() && !ghost() && !daze()) {
                    fires(Ink.FLAME, ground(aim()), target.getBbWidth() * 0.6 + 0.5 * power, 10);
                }
            }
        }
        if (struck > 0 && time < end()) {
            shiver(0.04);
        }
    }

    @Override
    protected void draw(Brush brush, float time) {
        if (spread != null) {
            spread.draw(brush, time);
        }
        if (!fires.isEmpty()) {
            drawFires(brush, time);
        }
        if (!lead) {
            return;
        }
        if (style == Style.BLIZZARD) {
            // Le monde blanchit sous la tempête de neige
            float since = time - charge - travel;
            double boom = hit ? pulse(since, -0.02, 0.03, 0.3, 0.2) : 0;
            dim(brush, 0x9CC0DC, 0.32 * pulse(time, 0.1, 0.5, end(), 0.5) * (1 - 0.4 * boom));
            flash(brush, 0xF4FAFF, 0.3 * boom);
            if (hitGround != null) {
                shockwave(brush, hitGround, since / 0.5, 4.2 * power, 0xF4FAFF);
                shockwave(brush, hitGround, (since - 0.12) / 0.6, 5 * power, 0x9CD8FF);
                glowCracks(brush, cracks, since / 0.22, pulse(since, 0, 0.05, end() - charge - travel - 0.1F, 0.5), 0x9CD8FF, 0.2 * power);
            }
        }
        Vec3 feet = feet();
        if (petals) {
            storm(brush, feet, time);
            return;
        }
        if (style == Style.LAVA_PLUME || sludge() || daze()) {
            plume(brush, feet, time);
            return;
        }
        double grown = pulse(time, 0.3, charge - 0.3, charge + 0.3, 0.3);
        boolean icy = icy();
        boolean silver = silver();
        boolean ghost = ghost();
        boolean fairy = fairy() || bug() || silver || ghost;
        boolean bug = bug();
        brush.bright().color(look().glow, 0.6 * grown).sprite(Ink.GLOW, 0, body(attacker, 0.5), girth(attacker) * 3.4 * grown, 0);
        for (int i = 0; i < WAVES; i++) {
            double done = (time - charge - i * GAP) / (travel * 1.3);
            if (done <= 0 || done >= 1) {
                continue;
            }
            double radius = attacker.getBbWidth() * 0.5 + done * reach * 1.15;
            double fade = Math.min(1, done * 5) * Math.min(1, (1 - done) * 3);
            double height = (1 + 0.8 * done) * power * (style == Style.BLIZZARD ? 1.5 : style == Style.POWDER_SNOW ? 0.6 : 1);
            brush.color(icy ? 0xD8F4FF : silver ? 0xF0F4FF : ghost ? 0xC8A8FF : bug ? 0xD0F890 : fairy ? 0xFF9CDC : 0xFFFFFF, 0.8 * fade).wall(icy || fairy ? Ink.WIND : Ink.FIRE_STREAM, feet, forward, radius, 0.85, height, -time * 3);
            brush.color(icy ? 0x9CDCFF : silver ? 0xB0BCD0 : ghost ? 0x6040A0 : bug ? 0x7CB828 : fairy ? 0xFF80D0 : 0xFFC070, 0.5 * fade).wall(Ink.HALO, feet, forward, radius * 0.96, 0.8, height * 1.25, -time * 2);
        }
    }

    /** Une gerbe de lave autour de l'attaquant, puis des murs de feu qui s'élargissent en rond. */
    private void plume(Brush brush, Vec3 feet, float time) {
        double near = girth(attacker);
        double tall = attacker.getBbHeight() + breath;
        double rising = pulse(time, charge - 0.25, 0.25, charge + 0.75, 0.35);
        boolean sludge = sludge();
        Ink stream = sludge ? Ink.MUD_STREAM : daze() ? Ink.DARK_STREAM : Ink.FIRE_STREAM;
        int tint = sludge ? 0xD8A0FF : daze() ? 0xD8B0FF : 0xFFFFFF;
        brush.bright().color(look().glow, 0.5 * pulse(time, 0.3, charge - 0.3, charge + 0.6, 0.3)).sprite(Ink.GLOW, 0, body(attacker, 0.5), near * 3, 0);
        if (rising > 0) {
            brush.color(tint, 0.9).band(stream, feet, near * 0.8, near * (1 + 0.5 * rising), tall * rising, 4, time * 1.5);
            brush.color(tint, 0.7).band(stream, feet, near * 0.95, near * (1.15 + 0.8 * rising), tall * 0.7 * rising, 5, -time);
        }
        for (int i = 0; i < WAVES; i++) {
            double done = (time - charge - i * GAP) / (travel * 1.3);
            if (done <= 0 || done >= 1) {
                continue;
            }
            double radius = near * 0.8 + done * reach * 1.1;
            double fade = Math.min(1, done * 5) * Math.min(1, (1 - done) * 3);
            brush.color(tint, 0.85 * fade).band(stream, feet, radius, radius + 0.35 * power, (0.8 + 0.5 * done) * power, (int) Math.ceil(radius * 3), time * 0.4);
            brush.color(sludge ? 0xA060E0 : daze() ? 0xFF3058 : 0xFF9040, 0.4 * fade).band(Ink.HALO, feet, radius * 0.97, radius + 0.5 * power, (1 + 0.7 * done) * power, (int) Math.ceil(radius * 2), -time * 0.3);
        }
    }

    /** Des anneaux de vent rose qui s'élargissent jusqu'à la cible. */
    private void storm(Brush brush, Vec3 feet, float time) {
        double shown = pulse(time, 0.3, 0.4, end(), 0.35);
        double open = ease((time - charge) / travel);
        double near = girth(attacker);
        for (int i = 0; i < 5; i++) {
            double radius = near + (reach * 0.95 - near) * open * (0.35 + 0.16 * i);
            double level = (0.1 + 0.2 * i) * (attacker.getBbHeight() + 0.5 * power * open);
            // Plus ils sont larges, plus ils sont fins
            brush.bright().color(i % 2 == 0 ? 0xFFA0D4 : 0xFFD8EE, (0.75 - 0.4 * open) * shown).band(Ink.WIND, feet.add(0, level, 0), radius, radius * 1.04, 0.4 * power, (int) Math.ceil(radius * 5), time * (1.2 + 0.2 * i));
        }
        brush.color(Look.PETAL.glow, 0.5 * shown).sprite(Ink.GLOW, 0, body(attacker, 0.5), near * 4, 0);
    }
}
