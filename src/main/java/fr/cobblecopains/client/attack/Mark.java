package fr.cobblecopains.client.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Une trace laissée au sol. Elle suit les marches du terrain, un bloc à la fois. */
final class Mark {
    private record Cell(int x, int z, double y) { }

    private final Ink ink;
    /** Les braises qui brillent par-dessus, ou null. */
    private final Ink glow;
    private final Vec3 center;
    private final double radius;
    /** Ticks pour atteindre toute sa taille. */
    private final int growth;
    private final int life;
    private final List<Cell> cells = new ArrayList<>();
    private int age;

    Mark(Level level, Ink ink, Ink glow, Vec3 center, double radius, int growth, int life) {
        this.ink = ink;
        this.glow = glow;
        this.center = center;
        this.radius = radius;
        this.growth = growth;
        this.life = life;
        // Chaque trace est un cheveu plus haut ou plus bas que les autres, sinon elles clignotent
        double lift = 0.01 + Math.random() * 0.01;
        for (int x = Mth.floor(center.x - radius); x <= Mth.floor(center.x + radius); x++) {
            for (int z = Mth.floor(center.z - radius); z <= Mth.floor(center.z + radius); z++) {
                double y = Attack.groundBelow(level, new Vec3(x + 0.5, center.y + 1.1, z + 0.5));
                if (Math.abs(y - center.y) < 1.6) {
                    cells.add(new Cell(x, z, y + lift));
                }
            }
        }
    }

    boolean tick() {
        return ++age < life;
    }

    void draw(Brush brush) {
        float time = age + brush.partialTick;
        double size = radius * Attack.ease(time / growth);
        float left = Math.min(1, (life - time) / life * 2.5F);
        for (Cell cell : cells) {
            brush.color(0xFFFFFF, left).litAt(new Vec3(cell.x + 0.5, cell.y + 0.5, cell.z + 0.5)).floor(ink, center, size, cell.x, cell.z, cell.y);
            if (glow != null) {
                brush.color(0xFFFFFF, Math.max(0, 1 - time / life * 1.6F) * (0.8F + 0.2F * Mth.sin(time * 0.6F))).bright()
                        .floor(glow, center, size, cell.x, cell.z, cell.y + 0.006);
            }
        }
    }
}
