package fr.cobblecopains.client;

import com.cobblemon.mod.common.client.entity.NPCClientDelegate;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableEntityModel;
import com.cobblemon.mod.common.client.render.models.blockbench.pose.Bone;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.cobblecopains.npc.NpcProfile;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;

/**
 * L'armure et les objets des PNJ, que Cobblemon ne dessine pas sur ses personnages.
 * On donne au corps d'un joueur la posture du PNJ, puis Minecraft l'habille comme un joueur. Les armures des autres mods,
 * les couleurs, les ornements et les enchantements marchent donc aussi.
 */
final class NpcEquipmentLayer extends RenderLayer<NPCEntity, PosableEntityModel<NPCEntity>> {
    private static final float PIXEL = 16;
    /** Le torse de Cobblemon pivote à la taille, celui de Minecraft au cou. */
    private static final float WAIST = -12;
    /** Le repère où Cobblemon dessine lui-même l'objet tenu, si le modèle en a un. */
    private static final String HELD_ITEM = "item";

    private final HumanoidModel<NPCEntity> body;
    private final List<RenderLayer<NPCEntity, HumanoidModel<NPCEntity>>> clothes;
    private final ElytraLayer<NPCEntity, HumanoidModel<NPCEntity>> elytra;

    NpcEquipmentLayer(RenderLayerParent<NPCEntity, PosableEntityModel<NPCEntity>> renderer, EntityRendererProvider.Context context) {
        super(renderer);
        body = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER));
        body.young = false;
        RenderLayerParent<NPCEntity, HumanoidModel<NPCEntity>> dressed = new RenderLayerParent<>() {
            @Override
            public HumanoidModel<NPCEntity> getModel() {
                return body;
            }

            @Override
            public ResourceLocation getTextureLocation(NPCEntity npc) {
                return renderer.getTextureLocation(npc);
            }
        };
        clothes = List.of(
                new HumanoidArmorLayer<>(dressed, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                        new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()),
                new CustomHeadLayer<>(dressed, context.getModelSet(), context.getItemInHandRenderer()),
                new ItemInHandLayer<>(dressed, context.getItemInHandRenderer()) {
                    @Override
                    protected void renderArmWithItem(LivingEntity npc, ItemStack item, ItemDisplayContext display, HumanoidArm arm,
                                                     PoseStack poseStack, MultiBufferSource buffer, int light) {
                        if (arm == HumanoidArm.LEFT || !drawsHeldItem(npc)) {
                            super.renderArmWithItem(npc, item, display, arm, poseStack, buffer, light);
                        }
                    }
                });
        elytra = new ElytraLayer<>(dressed, context.getModelSet());
    }

    private static boolean drawsHeldItem(LivingEntity npc) {
        return ((NPCEntity) npc).getDelegate() instanceof NPCClientDelegate state && state.getLocatorStates().containsKey(HELD_ITEM);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int light, NPCEntity npc, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float headYaw, float headPitch) {
        if (npc.isInvisible() || NpcProfile.SLOTS.stream().allMatch(slot -> npc.getItemBySlot(slot).isEmpty())) {
            return;
        }
        PosableEntityModel<NPCEntity> model = getParentModel();
        // Cobblemon remet le modèle droit dès qu'il l'a dessiné : il faut lui redonner sa posture
        model.setupAnim(npc, limbSwing, limbSwingAmount, age, headYaw, headPitch);
        boolean humanoid = pose(model.getPosableModel().getRootPart());
        model.getPosableModel().setDefault();
        if (humanoid) {
            clothes.forEach(layer -> layer.render(poseStack, buffer, light, npc, limbSwing, limbSwingAmount, partialTick, age, headYaw, headPitch));
            // Les élytres ne suivent pas le corps toutes seules : leur place est comptée depuis le cou
            poseStack.pushPose();
            body.body.translateAndRotate(poseStack);
            elytra.render(poseStack, buffer, light, npc, limbSwing, limbSwingAmount, partialTick, age, headYaw, headPitch);
            poseStack.popPose();
        }
    }

    /** @return faux si ce modèle n'a pas la forme d'un joueur */
    private boolean pose(Bone root) {
        PoseStack start = new PoseStack();
        root.transform(start);
        boolean found = follow(root, start, "head", body.head, 0) && follow(root, start, "torso", body.body, WAIST)
                && follow(root, start, "arm_right", body.rightArm, 0) && follow(root, start, "arm_left", body.leftArm, 0)
                && follow(root, start, "leg_right", body.rightLeg, 0) && follow(root, start, "leg_left", body.leftLeg, 0);
        body.hat.copyFrom(body.head);
        return found;
    }

    /** Place un membre comme l'os du même nom, en suivant les os depuis la racine. */
    private static boolean follow(Bone bone, PoseStack poseStack, String name, ModelPart part, float offset) {
        for (Map.Entry<String, Bone> child : bone.getChildren().entrySet()) {
            poseStack.pushPose();
            child.getValue().transform(poseStack);
            boolean found = child.getKey().equals(name);
            if (found) {
                Matrix4f pose = poseStack.last().pose();
                Vector3f position = pose.transformPosition(new Vector3f(0, offset / PIXEL, 0));
                Vector3f rotation = pose.getEulerAnglesZYX(new Vector3f());
                part.setPos(position.x * PIXEL, position.y * PIXEL, position.z * PIXEL);
                part.setRotation(rotation.x, rotation.y, rotation.z);
            }
            found = found || follow(child.getValue(), poseStack, name, part, offset);
            poseStack.popPose();
            if (found) {
                return true;
            }
        }
        return false;
    }
}
