package fr.cobblecopains.client.attack;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

/** Les formes simples dont toutes les attaques sont faites. Les positions sont celles du monde, les tailles sont en blocs. */
final class Brush {
    /** Les coins d'un cube, numérotés en binaire : 1 pour x, 2 pour y, 4 pour z. */
    private static final int[][] CUBE_FACES = {{2, 3, 1, 0}, {7, 6, 4, 5}, {6, 2, 0, 4}, {3, 7, 5, 1}, {6, 7, 3, 2}, {0, 1, 5, 4}};

    private final MultiBufferSource.BufferSource buffers;
    private final Level level;
    private final Vec3 camera;
    private final Vec3 right;
    private final Vec3 up;
    private final Vec3 look;
    final float partialTick;
    private int color = -1;
    private int light = LightTexture.FULL_BRIGHT;
    /** De combien un tuyau est plus sombre dessous que dessus, pour le prochain seulement. */
    private double relief = RELIEF;
    private static final double RELIEF = 0.16;
    /** Vrai si des modèles de Minecraft attendent d'être dessinés. */
    private boolean models;

    Brush(MultiBufferSource.BufferSource buffers, Level level, Camera camera, float partialTick) {
        this.buffers = buffers;
        this.level = level;
        this.camera = camera.getPosition();
        this.right = new Vec3(camera.getLeftVector()).reverse();
        this.up = new Vec3(camera.getUpVector());
        this.look = new Vec3(camera.getLookVector());
        this.partialTick = partialTick;
    }

    void finish() {
        // Les modèles d'abord : nos lumières n'écrivent pas la profondeur, elles doivent passer par-dessus
        if (models) {
            Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
            models = false;
        }
        buffers.endBatch();
    }

    /** Teinte l'image. {@code alpha} va de 0 à 1 et n'a d'effet que sur les images transparentes ou lumineuses. */
    Brush color(int rgb, double alpha) {
        color = FastColor.ARGB32.color(Mth.clamp((int) (alpha * 255), 0, 255), rgb);
        return this;
    }

    /** Brille dans le noir. */
    /** La droite de la caméra, à plat : pour dresser une chose face à elle. */
    Vec3 facing() {
        Vec3 flat = new Vec3(right.x, 0, right.z);
        return flat.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : flat.normalize();
    }

    Brush bright() {
        light = LightTexture.FULL_BRIGHT;
        return this;
    }

    /** Le prochain tuyau est bien plus sombre dessous que dessus : il a l'air plein, comme un tronc. */
    Brush solid() {
        relief = 0.42;
        return this;
    }

    /** Reçoit la lumière qu'il y a à cet endroit. */
    Brush litAt(Vec3 pos) {
        light = LevelRenderer.getLightColor(level, BlockPos.containing(pos));
        return this;
    }

    private void vertex(VertexConsumer buffer, Vec3 pos, float u, float v, int color) {
        buffer.addVertex((float) (pos.x - camera.x), (float) (pos.y - camera.y), (float) (pos.z - camera.z)).setUv(u, v).setColor(color).setLight(light);
    }

    /** Un rectangle : {@code a} en haut à gauche de l'image, puis dans le sens des aiguilles d'une montre. */
    private void quad(Ink ink, int frame, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
        VertexConsumer buffer = buffers.getBuffer(ink.type);
        float v0 = (float) Math.floorMod(frame, ink.frames) / ink.frames;
        float v1 = v0 + 1F / ink.frames;
        vertex(buffer, a, 0, v0, color);
        vertex(buffer, b, 1, v0, color);
        vertex(buffer, c, 1, v1, color);
        vertex(buffer, d, 0, v1, color);
    }

    private void quad(Ink ink, int frame, Vec3 center, Vec3 right, Vec3 up) {
        quad(ink, frame, center.subtract(right).add(up), center.add(right).add(up), center.add(right).subtract(up), center.subtract(right).subtract(up), color);
    }

    /** Teinte tout l'écran, sauf les attaques et l'interface : le monde s'assombrit ou s'éclaire. */
    void veil(int rgb, double alpha) {
        if (alpha > 0) {
            bright().color(rgb, alpha).quad(Ink.VEIL, 0, camera.add(look.scale(0.2)), right, up);
        }
    }

    /** Une image tournée vers la caméra. */
    void sprite(Ink ink, int frame, Vec3 center, double size, float roll) {
        double cos = Math.cos(roll) * size / 2;
        double sin = Math.sin(roll) * size / 2;
        quad(ink, frame, center, right.scale(cos).add(up.scale(sin)), up.scale(cos).subtract(right.scale(sin)));
    }

    /** Une image qui tourne dans tous les sens, comme une feuille. */
    void tumbling(Ink ink, Vec3 center, double size, Quaternionf rotation) {
        quad(ink, 0, center, new Vec3(rotation.transform(new Vector3f(1, 0, 0))).scale(size / 2), new Vec3(rotation.transform(new Vector3f(0, 1, 0))).scale(size / 2));
    }

    /** Deux images croisées le long d'un axe, pour donner du volume. Le bas de l'image est en {@code base}. */
    void crossed(Ink ink, int frame, Vec3 base, Vec3 tip, double width, double turn) {
        Vec3 axis = tip.subtract(base);
        Vec3 side = across(axis);
        Vec3 other = side.cross(axis.normalize());
        for (int i = 0; i < 2; i++) {
            double angle = turn + i * Math.PI / 2;
            Vec3 half = side.scale(Math.cos(angle) * width / 2).add(other.scale(Math.sin(angle) * width / 2));
            quad(ink, frame + i * 3, tip.subtract(half), tip.add(half), base.add(half), base.subtract(half), color);
        }
    }

    /** Une traînée : large à la tête, elle s'affine et s'efface vers la queue. */
    void streak(Ink ink, Vec3 head, Vec3 tail, double width) {
        VertexConsumer buffer = buffers.getBuffer(ink.type);
        Vec3 axis = tail.subtract(head);
        Vec3 side = across(axis);
        int faded = color & 0xFFFFFF;
        for (Vec3 way : new Vec3[]{side, side.cross(axis.normalize())}) {
            Vec3 half = way.scale(width / 2);
            vertex(buffer, head.subtract(half), 0, 0, color);
            vertex(buffer, head.add(half), 1, 0, color);
            vertex(buffer, tail.add(half.scale(0.1)), 1, 1, faded);
            vertex(buffer, tail.subtract(half.scale(0.1)), 0, 1, faded);
        }
    }

    void cube(Ink ink, Vec3 center, double size, Quaternionf rotation) {
        box(ink, center, turned(rotation, 1, 0, 0).scale(size / 2), turned(rotation, 0, 1, 0).scale(size / 2), turned(rotation, 0, 0, 1).scale(size / 2));
    }

    private static Vec3 turned(Quaternionf rotation, float x, float y, float z) {
        return new Vec3(rotation.transform(new Vector3f(x, y, z)));
    }

    /** Un pavé : son milieu et ses trois demi-côtés. Les faces du dessus sont plus claires. */
    void box(Ink ink, Vec3 center, Vec3 x, Vec3 y, Vec3 z) {
        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            corners[i] = center.add(x.scale((i & 1) * 2 - 1)).add(y.scale((i >> 1 & 1) * 2 - 1)).add(z.scale((i >> 2 & 1) * 2 - 1));
        }
        for (int[] face : CUBE_FACES) {
            Vec3 out = corners[face[0]].add(corners[face[2]]).scale(0.5).subtract(center);
            double length = out.length();
            quad(ink, 0, corners[face[0]], corners[face[1]], corners[face[2]], corners[face[3]], shade(0.84 + (length > 0 ? out.y / length * 0.16 : 0)));
        }
    }

    /**
     * Une nappe tendue entre des rangées de points, qui ont toutes autant de points. {@code light} : la clarté de chaque rangée.
     * L'image se répète tous les {@code length} blocs, et glisse de {@code scroll} d'une rangée à l'autre.
     */
    void sheet(Ink ink, Vec3[][] rows, double[] light, double length, double scroll) {
        VertexConsumer buffer = buffers.getBuffer(ink.type);
        int columns = rows[0].length;
        Vec3[] middle = rows[rows.length / 2];
        float[] u = new float[columns];
        for (int c = 1; c < columns; c++) {
            u[c] = u[c - 1] + (float) (middle[c].distanceTo(middle[c - 1]) / length);
        }
        float v = (float) scroll;
        for (int r = 1; r < rows.length; r++) {
            float next = v + (float) (rows[r][columns / 2].distanceTo(rows[r - 1][columns / 2]) / length);
            int before = shade(light[r - 1]);
            int after = shade(light[r]);
            for (int c = 1; c < columns; c++) {
                vertex(buffer, rows[r - 1][c - 1], u[c - 1], v, before);
                vertex(buffer, rows[r - 1][c], u[c], v, before);
                vertex(buffer, rows[r][c], u[c], next, after);
                vertex(buffer, rows[r][c - 1], u[c - 1], next, after);
            }
            v = next;
        }
    }

    private MultiBufferSource.BufferSource models() {
        models = true;
        return Minecraft.getInstance().renderBuffers().bufferSource();
    }

    /** Le Pokémon dessiné une fois de plus, debout en {@code feet} : son double. */
    void copy(Entity entity, Vec3 feet) {
        copy(entity, feet, 0);
    }

    /** Son double, tourné de {@code turn} degrés autour de la verticale. */
    void copy(Entity entity, Vec3 feet, float turn) {
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        Vec3 at = feet.subtract(camera);
        PoseStack pose = new PoseStack();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        // Sans son nom au-dessus : Minecraft et Cobblemon ne l'écrivent pas quand l'interface est cachée
        var options = Minecraft.getInstance().options;
        boolean hidden = options.hideGui;
        options.hideGui = true;
        try {
            dispatcher.getRenderer(entity).render(entity, Mth.lerp(partialTick, entity.yRotO, entity.getYRot()), partialTick, pose, models(), dispatcher.getPackedLightCoords(entity, partialTick));
        } finally {
            options.hideGui = hidden;
        }
    }

    /** Un bloc du monde, déplacé : son milieu en {@code center}, penché de {@code rotation}. Rien si ce n'est pas un bloc ordinaire. */
    void block(BlockPos pos, Vec3 center, Quaternionf rotation) {
        BlockState state = level.getBlockState(pos);
        if (state.getRenderShape() != RenderShape.MODEL) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel model = minecraft.getBlockRenderer().getBlockModel(state);
        int tint = minecraft.getBlockColors().getColor(state, level, pos, 0);
        float red = tint == -1 ? 1 : (tint >> 16 & 255) / 255F;
        float green = tint == -1 ? 1 : (tint >> 8 & 255) / 255F;
        float blue = tint == -1 ? 1 : (tint & 255) / 255F;
        Vec3 at = center.subtract(camera);
        PoseStack pose = new PoseStack();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(rotation);
        pose.translate(-0.5F, -0.5F, -0.5F);
        int lit = LevelRenderer.getLightColor(level, pos.above());
        for (RenderType type : model.getRenderTypes(state, RandomSource.create(pos.asLong()), ModelData.EMPTY)) {
            minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(), models().getBuffer(RenderTypeHelper.getEntityRenderType(type, false)), state, model,
                    red, green, blue, lit, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, type);
        }
    }

    /**
     * Un bloc qui n'est pas dans le monde, étiré en pavé : son milieu en {@code center}, ses demi-côtés {@code x}, {@code y} et {@code z},
     * à angle droit. Le {@code y} du bloc suit {@code y} : c'est l'axe d'une bûche.
     */
    void state(BlockState state, Vec3 center, Vec3 x, Vec3 y, Vec3 z) {
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel model = minecraft.getBlockRenderer().getBlockModel(state);
        BlockPos pos = BlockPos.containing(center);
        int tint = minecraft.getBlockColors().getColor(state, level, pos, 0);
        float red = tint == -1 ? 1 : (tint >> 16 & 255) / 255F;
        float green = tint == -1 ? 1 : (tint >> 8 & 255) / 255F;
        float blue = tint == -1 ? 1 : (tint & 255) / 255F;
        Vec3 a = x.normalize();
        Vec3 b = y.normalize();
        Vec3 c = a.cross(b);
        Quaternionf rotation = new Quaternionf().setFromNormalized(new Matrix3f((float) a.x, (float) a.y, (float) a.z, (float) b.x, (float) b.y, (float) b.z, (float) c.x, (float) c.y, (float) c.z));
        Vec3 at = center.subtract(camera);
        PoseStack pose = new PoseStack();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(rotation);
        pose.scale((float) (2 * x.length()), (float) (2 * y.length()), (float) (2 * z.length()));
        pose.translate(-0.5F, -0.5F, -0.5F);
        // Dans un bloc plein (une couche posée sur le sol), on prend la lumière du dessus : sinon il est noir
        int lit = LevelRenderer.getLightColor(level, level.getBlockState(pos).isSolidRender(level, pos) ? pos.above() : pos);
        for (RenderType type : model.getRenderTypes(state, RandomSource.create(42), ModelData.EMPTY)) {
            minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(), models().getBuffer(RenderTypeHelper.getEntityRenderType(type, false)), state, model,
                    red, green, blue, lit, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, type);
        }
    }

    /** Un tuyau le long d'un chemin. L'image se répète tous les {@code length} blocs et glisse de {@code scroll}. */
    void tube(Ink ink, Vec3[] path, double[] radius, int sides, double length, double scroll) {
        tube(ink, path, radius, sides, length, scroll, 1, 0);
    }

    /** Pareil, mais l'image fait {@code tiles} fois le tour et tourne de {@code spin}. */
    void tube(Ink ink, Vec3[] path, double[] radius, int sides, double length, double scroll, int tiles, double spin) {
        VertexConsumer buffer = buffers.getBuffer(ink.type);
        Vec3 side = across(path[1].subtract(path[0]));
        Vec3[] before = null;
        double along = 0;
        for (int i = 0; i < path.length; i++) {
            Vec3 axis = path[Math.min(i + 1, path.length - 1)].subtract(path[Math.max(i - 1, 0)]).normalize();
            // Le tuyau ne se tord pas : chaque anneau repart de l'orientation du précédent
            Vec3 straight = side.subtract(axis.scale(side.dot(axis)));
            side = straight.lengthSqr() < 1.0E-4 ? across(axis) : straight.normalize();
            Vec3 other = side.cross(axis);
            Vec3[] ring = new Vec3[sides + 1];
            for (int s = 0; s <= sides; s++) {
                double angle = Math.PI * 2 * s / sides;
                ring[s] = path[i].add(side.scale(Math.cos(angle) * radius[i])).add(other.scale(Math.sin(angle) * radius[i]));
            }
            double next = i == 0 ? 0 : along + path[i].distanceTo(path[i - 1]);
            for (int s = 0; before != null && s < sides; s++) {
                double height = (ring[s].y + ring[s + 1].y) / 2 - path[i].y;
                int shaded = shade(1 - relief + (radius[i] > 0 ? height / radius[i] * relief : 0));
                float u0 = (float) ((double) s / sides * tiles + spin);
                float u1 = (float) ((s + 1.0) / sides * tiles + spin);
                float v0 = (float) (along / length + scroll);
                float v1 = (float) (next / length + scroll);
                vertex(buffer, before[s], u0, v0, shaded);
                vertex(buffer, before[s + 1], u1, v0, shaded);
                vertex(buffer, ring[s + 1], u1, v1, shaded);
                vertex(buffer, ring[s], u0, v1, shaded);
            }
            before = ring;
            along = next;
        }
        relief = RELIEF;
    }

    /** Une bande qui entoure un point, sur {@code height} blocs de haut. */
    void band(Ink ink, Vec3 bottom, double low, double high, double height, int tiles, double spin) {
        tube(ink, new Vec3[]{bottom, bottom.add(0, height, 0)}, new double[]{low, high}, 16, Math.abs(height), 0, tiles, spin);
    }

    /** Un cerceau, dans le plan de {@code a} et {@code b}. L'image court le long du cercle, de {@code a} vers {@code b}. */
    void hoop(Ink ink, Vec3 center, Vec3 a, Vec3 b, double radius, double thick, double length, double scroll) {
        int steps = 20;
        Vec3[] path = new Vec3[steps + 1];
        double[] around = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double angle = Math.PI * 2 * i / steps;
            path[i] = center.add(a.scale(Math.cos(angle) * radius)).add(b.scale(Math.sin(angle) * radius));
            around[i] = thick;
        }
        tube(ink, path, around, 6, length, scroll);
    }

    /** Une bulle. {@code shown} va de 0 à 1 : elle se dessine de bas en haut. */
    void bubble(Ink ink, Vec3 center, double radius, double height, double shown, int tiles, double spin) {
        int rows = 12;
        Vec3[] path = new Vec3[rows + 1];
        double[] around = new double[rows + 1];
        for (int i = 0; i <= rows; i++) {
            double angle = Math.PI * Math.clamp(i * shown / rows, 0.02, 0.98);
            path[i] = center.subtract(0, Math.cos(angle) * height, 0);
            around[i] = Math.sin(angle) * radius;
        }
        tube(ink, path, around, 18, Math.PI * 2 * radius / tiles, 0, tiles, spin);
    }

    /** Un dôme posé au sol en {@code center}, haut de {@code height}. L'image fait {@code tiles} fois le tour, en carreaux à peu près carrés, et tourne de {@code spin}. */
    void dome(Ink ink, Vec3 center, double radius, double height, int tiles, double spin) {
        int rows = 12;
        Vec3[] path = new Vec3[rows + 1];
        double[] around = new double[rows + 1];
        for (int i = 0; i <= rows; i++) {
            double angle = Math.PI / 2 * Math.max(i, 0.1) / rows;
            path[i] = center.add(0, Math.cos(angle) * height, 0);
            around[i] = Math.sin(angle) * radius;
        }
        tube(ink, path, around, 36, Math.PI * 2 * radius / tiles * height / radius, 0, tiles, spin);
    }

    /** Une plaque tournée vers {@code out}. */
    void plate(Ink ink, Vec3 center, Vec3 out, double size) {
        Vec3 side = across(out);
        quad(ink, 0, center, side.scale(size / 2), side.cross(out.normalize()).scale(size / 2));
    }

    /** Un mur courbe autour d'un point, face à {@code way}. {@code spread} : la moitié de son ouverture, en radians. */
    void wall(Ink ink, Vec3 center, Vec3 way, double radius, double spread, double height, double scroll) {
        VertexConsumer buffer = buffers.getBuffer(ink.type);
        int steps = 14;
        Vec3 before = null;
        double tall = 0;
        for (int i = 0; i <= steps; i++) {
            double part = 2.0 * i / steps - 1;
            Vec3 foot = center.add(way.yRot((float) (part * spread)).scale(radius));
            // Le mur s'abaisse vers ses deux bouts
            double next = height * Math.sqrt(Math.max(0, 1 - part * part));
            if (before != null) {
                float u0 = (float) ((i - 1) * spread * radius * 2 / steps / 1.5);
                float u1 = (float) (i * spread * radius * 2 / steps / 1.5);
                vertex(buffer, before, u0, (float) scroll, color);
                vertex(buffer, foot, u1, (float) scroll, color);
                vertex(buffer, foot.add(way.scale(next * 0.25)).add(0, next, 0), u1, (float) (scroll + next / 2), color);
                vertex(buffer, before.add(way.scale(tall * 0.25)).add(0, tall, 0), u0, (float) (scroll + tall / 2), color);
            }
            before = foot;
            tall = next;
        }
    }

    /** Une entaille en croissant, tournée vers la caméra. Elle va de {@code from} à {@code to}, entre 0 et 1. */
    void cut(Ink ink, Vec3 center, double size, double roll, double from, double to, double width, double scroll) {
        if (to - from < 0.02) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(ink.type);
        Vec3 along = right.scale(Math.cos(roll)).add(up.scale(Math.sin(roll)));
        Vec3 out = up.scale(Math.cos(roll)).subtract(right.scale(Math.sin(roll)));
        int steps = 12;
        Vec3 outer = null;
        Vec3 inner = null;
        for (int i = 0; i <= steps; i++) {
            double part = (double) i / steps;
            double x = Mth.lerp(part, from, to);
            double bulge = 0.15 - 0.35 * (2 * x - 1) * (2 * x - 1);
            Vec3 middle = center.add(along.scale((x - 0.5) * size)).add(out.scale(bulge * size));
            Vec3 half = out.scale(width / 2 * Math.pow(Math.sin(Math.PI * part), 0.7));
            Vec3 nextOuter = middle.add(half);
            Vec3 nextInner = middle.subtract(half);
            if (outer != null) {
                float v0 = (float) (Mth.lerp((i - 1.0) / steps, from, to) * size / 2 + scroll);
                float v1 = (float) (x * size / 2 + scroll);
                vertex(buffer, outer, 0, v0, color);
                vertex(buffer, nextOuter, 0, v1, color);
                vertex(buffer, nextInner, 1, v1, color);
                vertex(buffer, inner, 1, v0, color);
            }
            outer = nextOuter;
            inner = nextInner;
        }
    }

    /** L'angle qui tourne le haut d'une image dans cette direction, vu de la caméra. */
    double rollOf(Vec3 way) {
        return Math.atan2(-way.dot(right), way.dot(up));
    }

    /** Ce point, décalé vers la droite et vers le haut de l'écran. */
    Vec3 slide(Vec3 pos, double right, double up) {
        return pos.add(this.right.scale(right)).add(this.up.scale(up));
    }

    /** Ce point, avancé vers la caméra pour ne pas être caché par le Pokémon touché. */
    Vec3 closer(Vec3 pos, double distance) {
        Vec3 way = camera.subtract(pos);
        return pos.add(way.scale(Math.min(distance / Math.max(way.length(), 0.01), 0.5)));
    }

    /** Le morceau d'une image posée au sol qui tombe sur un bloc. */
    void floor(Ink ink, Vec3 center, double radius, int blockX, int blockZ, double y) {
        double x0 = Math.max(blockX, center.x - radius);
        double x1 = Math.min(blockX + 1, center.x + radius);
        double z0 = Math.max(blockZ, center.z - radius);
        double z1 = Math.min(blockZ + 1, center.z + radius);
        if (x0 >= x1 || z0 >= z1) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(ink.type);
        for (int corner = 0; corner < 4; corner++) {
            double x = corner < 2 ? x0 : x1;
            double z = corner == 0 || corner == 3 ? z0 : z1;
            vertex(buffer, new Vec3(x, y, z), (float) ((x - center.x) / radius / 2 + 0.5), (float) ((z - center.z) / radius / 2 + 0.5), color);
        }
    }

    /**
     * Le morceau d'un motif posé au sol qui tombe sur un bloc : il se répète {@code tiles} fois sur le rayon, tourne de {@code turn},
     * et s'efface en douceur vers le bord du cercle.
     */
    void pattern(Ink ink, Vec3 center, double radius, double tiles, double turn, int blockX, int blockZ, double y) {
        VertexConsumer buffer = buffers.getBuffer(ink.type);
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        for (int corner = 0; corner < 4; corner++) {
            double x = corner < 2 ? blockX : blockX + 1;
            double z = corner == 0 || corner == 3 ? blockZ : blockZ + 1;
            double dx = (x - center.x) / radius;
            double dz = (z - center.z) / radius;
            double fade = 1 - Attack.ease((Math.sqrt(dx * dx + dz * dz) - 0.65) / 0.35);
            int faded = ((int) (FastColor.ARGB32.alpha(color) * fade) << 24) | (color & 0xFFFFFF);
            vertex(buffer, new Vec3(x, y, z), (float) ((dx * cos - dz * sin) * tiles), (float) ((dx * sin + dz * cos) * tiles), faded);
        }
    }

    /** Une direction perpendiculaire à l'axe, horizontale si possible. */
    static Vec3 across(Vec3 axis) {
        Vec3 side = axis.cross(new Vec3(0, 1, 0));
        return side.lengthSqr() <= 1.0E-4 * axis.lengthSqr() ? new Vec3(1, 0, 0) : side.scale(1 / side.length());
    }

    /** La couleur en cours, plus claire ou plus sombre. */
    private int shade(double light) {
        return FastColor.ARGB32.color(FastColor.ARGB32.alpha(color), shade(FastColor.ARGB32.red(color), light),
                shade(FastColor.ARGB32.green(color), light), shade(FastColor.ARGB32.blue(color), light));
    }

    private static int shade(int channel, double light) {
        return Mth.clamp((int) (channel * light), 0, 255);
    }
}
