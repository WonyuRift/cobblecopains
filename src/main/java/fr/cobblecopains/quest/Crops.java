package fr.cobblecopains.quest;

import com.cobblemon.mod.common.block.ApricornBlock;
import com.cobblemon.mod.common.block.BerryBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Collections;
import java.util.OptionalInt;

/** Les plantes qui se récoltent, pour l'objectif {@link QuestObjective.Harvest}. */
public final class Crops {
    private Crops() {
    }

    public static boolean isCrop(Block block) {
        return block instanceof CropBlock || block instanceof NetherWartBlock || block instanceof CocoaBlock
                || block instanceof SweetBerryBushBlock || tellsWhenHarvested(block);
    }

    /** Cobblemon prévient quand ces plantes sont récoltées. Pour les autres, il faut regarder leur croissance. */
    static boolean tellsWhenHarvested(Block block) {
        return block instanceof BerryBlock || block instanceof ApricornBlock;
    }

    static boolean isRipe(BlockState plant) {
        OptionalInt age = age(plant);
        return age.isPresent() && age.getAsInt() == Collections.max(ageProperty(plant).getPossibleValues());
    }

    /** Vrai si la plante vient d'être récoltée sans être cassée : elle a rajeuni. */
    static boolean hasRegrown(BlockState before, BlockState after) {
        return after.is(before.getBlock()) && age(before).isPresent() && age(after).getAsInt() < age(before).getAsInt();
    }

    private static OptionalInt age(BlockState plant) {
        IntegerProperty property = ageProperty(plant);
        return property == null ? OptionalInt.empty() : OptionalInt.of(plant.getValue(property));
    }

    private static IntegerProperty ageProperty(BlockState plant) {
        for (Property<?> property : plant.getProperties()) {
            if (property instanceof IntegerProperty age && age.getName().equals("age")) {
                return age;
            }
        }
        return null;
    }
}
