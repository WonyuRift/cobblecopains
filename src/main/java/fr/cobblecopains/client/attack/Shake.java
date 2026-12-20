package fr.cobblecopains.client.attack;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Fait trembler la caméra au moment des chocs. Suit le réglage « Secousse de dégâts » de Minecraft. */
final class Shake {
    private static final double REACH = 24;
    private static float strength;
    private static float before;

    private Shake() { }

    /** {@code degrees} : l'angle tout près du choc. */
    static void at(Vec3 pos, double degrees) {
        double distance = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(pos);
        strength = (float) Math.max(strength, degrees * Mth.clamp(1.2 - distance / REACH, 0, 1));
    }

    static void tick() {
        before = strength;
        strength = strength < 0.02F ? 0 : strength * 0.78F;
    }

    static void apply(ViewportEvent.ComputeCameraAngles event) {
        double now = Mth.lerp(event.getPartialTick(), before, strength) * Minecraft.getInstance().options.damageTiltStrength().get();
        if (now > 0) {
            double time = System.nanoTime() / 1.0E9;
            event.setYaw(event.getYaw() + (float) (now * Math.sin(time * 61)));
            event.setPitch(event.getPitch() + (float) (now * Math.sin(time * 73 + 1)));
            event.setRoll(event.getRoll() + (float) (now * 0.6 * Math.sin(time * 53 + 2)));
        }
    }
}
