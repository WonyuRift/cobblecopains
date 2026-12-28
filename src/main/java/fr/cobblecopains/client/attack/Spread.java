package fr.cobblecopains.client.attack;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Le sol qui change de matière autour d'un point (poison, ombre…), en partant du centre, puis redevient comme avant. */
final class Spread {
    /** Un bloc du sol recouvert : quoi, quand il change, quand il redevient normal. */
    private record Cell(BlockPos pos, BlockState state, float born, float gone) { }

    private final List<Cell> cells = new ArrayList<>();
    /** Posé sur le sol (des pétales) au lieu de le recouvrir de l'intérieur. */
    private boolean above;

    /** Pétales roses de fée, tournés au hasard : à poser sur le sol. */
    static BlockState[] petals() {
        BlockState full = net.minecraft.world.level.block.Blocks.PINK_PETALS.defaultBlockState().setValue(net.minecraft.world.level.block.PinkPetalsBlock.AMOUNT, 4);
        return new BlockState[]{full, full.setValue(net.minecraft.world.level.block.PinkPetalsBlock.FACING, net.minecraft.core.Direction.EAST),
                full.setValue(net.minecraft.world.level.block.PinkPetalsBlock.FACING, net.minecraft.core.Direction.SOUTH), full.setValue(net.minecraft.world.level.block.PinkPetalsBlock.FACING, net.minecraft.core.Direction.WEST)};
    }

    /** N'en garde qu'une part, au hasard : des flammes éparses plutôt qu'un tapis. */
    Spread thin(RandomSource random, double keep) {
        cells.removeIf(cell -> random.nextDouble() > keep);
        return this;
    }

    /** Pose la matière sur le sol au lieu de le recouvrir. */
    Spread above() {
        above = true;
        return this;
    }

    /**
     * Recouvre les blocs pleins du sol autour de {@code ground}, jusqu'à {@code radius}. Le changement part du centre
     * à {@code at} et avance de {@code pace} secondes par bloc ; tout redevient normal vers {@code gone}.
     */
    Spread(Level level, RandomSource random, Vec3 ground, double radius, BlockState[] states, float at, float gone, double pace) {
        int range = (int) Math.ceil(radius);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                double cx = Math.floor(ground.x) + x + 0.5;
                double cz = Math.floor(ground.z) + z + 0.5;
                double far = Math.hypot(cx - ground.x, cz - ground.z);
                double top = Attack.groundBelow(level, new Vec3(cx, ground.y + 2, cz));
                // Un bord déchiqueté
                if (far > radius || Math.abs(top - ground.y) >= 2 || random.nextFloat() < far / radius * 0.55) {
                    continue;
                }
                BlockPos pos = BlockPos.containing(cx, top - 0.01, cz);
                if (level.getBlockState(pos).isSolidRender(level, pos)) {
                    cells.add(new Cell(pos, states[random.nextInt(states.length)], at + (float) (far * pace), gone + random.nextFloat() * 0.15F));
                }
            }
        }
    }

    /** Tout redevient normal à partir de {@code at}, si c'était prévu plus tard : une météo qui s'arrête avant la fin. */
    void end(float at) {
        cells.replaceAll(cell -> cell.gone > at ? new Cell(cell.pos, cell.state, cell.born, at + (float) Math.random() * 0.4F) : cell);
    }

    /** Une couche qui s'épaissit dans le bloc du sol, puis s'amincit. */
    void draw(Brush brush, float time) {
        for (Cell cell : cells) {
            double grow = Attack.ease((time - cell.born) / 0.1) * (1 - Attack.ease((time - cell.gone) / 0.35));
            if (grow <= 0.01) {
                continue;
            }
            if (above) {
                // Elle pousse du sol
                double s = 0.5 * grow;
                brush.state(cell.state, new Vec3(cell.pos.getX() + 0.5, cell.pos.getY() + 1 + s, cell.pos.getZ() + 0.5), new Vec3(s, 0, 0), new Vec3(0, s, 0), new Vec3(0, 0, s));
                continue;
            }
            double h = 0.503 * grow;
            brush.state(cell.state, new Vec3(cell.pos.getX() + 0.5, cell.pos.getY() + 1.003 - h, cell.pos.getZ() + 0.5), new Vec3(0.503, 0, 0), new Vec3(0, h, 0), new Vec3(0, 0, 0.503));
        }
    }
}
