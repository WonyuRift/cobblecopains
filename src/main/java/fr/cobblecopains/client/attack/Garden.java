package fr.cobblecopains.client.attack;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Des herbes et des fleurs qui jaillissent du sol, puis se fanent et y rentrent. */
final class Garden {
    /** Herbes et fleurs des prés. */
    static final BlockState[] MEADOW = {Blocks.SHORT_GRASS.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.FERN.defaultBlockState(), Blocks.DANDELION.defaultBlockState(),
            Blocks.SHORT_GRASS.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState()};
    /** Surtout de l'herbe. */
    static final BlockState[] GRASS = {Blocks.SHORT_GRASS.defaultBlockState(), Blocks.FERN.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.DANDELION.defaultBlockState()};

    /** Une plante : laquelle, où, sa taille, quand elle pousse et quand elle se fane, comment elle est tournée. */
    private record Plant(BlockState state, Vec3 base, double size, float born, float gone, double turn) { }

    private final List<Plant> plants = new ArrayList<>();

    /** Fait pousser {@code count} plantes entre {@code inner} et {@code outer} blocs autour de {@code center}, de {@code born} à {@code gone}. */
    void sprout(Level level, RandomSource random, Vec3 center, double inner, double outer, int count, BlockState[] states, double size, float born, float spread, float gone) {
        for (int k = 0; k < count; k++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double far = inner + random.nextDouble() * (outer - inner);
            Vec3 spot = center.add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
            double top = Attack.groundBelow(level, spot.add(0, 1.5, 0));
            if (Math.abs(top - center.y) > 2) {
                continue;
            }
            plants.add(new Plant(states[random.nextInt(states.length)], new Vec3(spot.x, top, spot.z), size * (0.7 + 0.4 * random.nextDouble()),
                    born + spread * random.nextFloat(), gone + 0.2F * random.nextFloat(), random.nextDouble() * Math.PI));
        }
    }

    /** Tout se fane à partir de {@code at}, si c'était prévu plus tard : un champ qui s'arrête avant la fin. */
    void end(float at) {
        plants.replaceAll(plant -> plant.gone > at ? new Plant(plant.state, plant.base, plant.size, plant.born, at + (float) Math.random() * 0.4F, plant.turn) : plant);
    }

    void draw(Brush brush, float time) {
        for (Plant plant : plants) {
            // Elle pousse d'un coup, puis se fane et rentre dans le sol
            double grow = Attack.ease((time - plant.born) / 0.2) * (1 - Attack.ease((time - plant.gone) / 0.3));
            if (grow > 0.01) {
                double s = plant.size * grow;
                Vec3 x = new Vec3(Math.cos(plant.turn), 0, Math.sin(plant.turn)).scale(s / 2);
                Vec3 z = new Vec3(-Math.sin(plant.turn), 0, Math.cos(plant.turn)).scale(s / 2);
                brush.state(plant.state, plant.base.add(0, s / 2, 0), x, new Vec3(0, s / 2, 0), z);
            }
        }
    }
}
