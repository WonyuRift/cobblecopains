package fr.cobblecopains.client;

import com.cobblemon.mod.common.CobblemonEntities;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.client.entity.NPCClientDelegate;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.logistics.box.PackageEntity;
import com.simibubi.create.content.logistics.box.PackageRenderer;
import com.simibubi.create.content.logistics.box.PackageStyles;
import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.npc.NpcLook;
import fr.cobblecopains.npc.NpcProfile;
import fr.cobblecopains.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Dessine les PNJ qui ressemblent à une créature ou à un Pokémon. Chacun a un corps : une vraie créature, qui n'est pas dans le monde
 * et qu'on dessine à sa place. Elle garde donc ses animations, et les créatures des autres mods marchent aussi.
 */
final class NpcBodies extends EntityRenderer<NPCEntity> {
    private record Body(NpcLook look, @Nullable LivingEntity creature) {
    }

    /** Comparés par référence : le PNJ d'un aperçu peut avoir le même numéro qu'un PNJ du monde. */
    private static final Map<NPCEntity, Body> BODIES = new MapMaker().weakKeys().makeMap();

    NpcBodies(EntityRendererProvider.Context context) {
        super(context);
    }

    /** @return rien si ce PNJ ressemble à un joueur, ou si sa créature ne marche pas */
    @Nullable
    static LivingEntity of(NPCEntity npc) {
        NpcLook look = npc.getExistingDataOrNull(ModAttachments.NPC_LOOK);
        if (look == null) {
            return null;
        }
        Body body = BODIES.get(npc);
        if (body == null || !body.look().equals(look)) {
            body = new Body(look, create(npc, look));
            BODIES.put(npc, body);
        }
        return body.creature();
    }

    @Nullable
    private static LivingEntity create(NPCEntity npc, NpcLook look) {
        try {
            LivingEntity creature = switch (look.kind()) {
                case ENTITY -> (LivingEntity) BuiltInRegistries.ENTITY_TYPE.getOptional(look.id()).filter(NpcLook::isCreature).orElseThrow().create(npc.level());
                case POKEMON -> pokemon(look, npc.level());
            };
            creature.copyPosition(npc);
            creature.setSilent(true);
            // Sinon elle pousserait le joueur qui s'approche
            creature.noPhysics = true;
            swim(creature);
            return creature;
        } catch (RuntimeException exception) {
            Cobblecopains.LOGGER.error("Impossible de donner à un PNJ l'apparence {}", look.id(), exception);
            return null;
        }
    }

    private static PokemonEntity pokemon(NpcLook look, Level level) {
        Species species = PokemonSpecies.getByIdentifier(look.id());
        PokemonEntity entity = CobblemonEntities.POKEMON.create(level);
        Pokemon pokemon = entity.getPokemon();
        pokemon.setSpecies(species);
        pokemon.setShiny(look.aspects().contains(NpcLook.SHINY));
        pokemon.setForm(species.getForm(look.aspects()));
        pokemon.setForcedAspects(look.aspects());
        entity.getEntityData().set(PokemonEntity.getSPECIES(), look.id().toString());
        entity.getEntityData().set(PokemonEntity.getASPECTS(), look.aspects());
        entity.getEntityData().set(PokemonEntity.getHIDE_LABEL(), true);
        return entity;
    }

    /** Fait vivre le corps : c'est ce qui fait battre les ailes, bouger les jambes ou fumer un blaze. */
    static void tick(NPCEntity npc) {
        Body body = BODIES.get(npc);
        if (body == null || body.creature() == null || !npc.hasData(ModAttachments.NPC_LOOK)) {
            return;
        }
        LivingEntity creature = body.creature();
        try {
            creature.setOldPosAndRot();
            creature.tickCount++;
            creature.setPos(npc.position());
            creature.setDeltaMovement(npc.getDeltaMovement());
            creature.setOnGround(npc.onGround());
            if (creature instanceof PokemonEntity pokemon) {
                pokemon.getEntityData().set(PokemonEntity.getPOSE_TYPE(), npc.getCurrentPoseType());
            }
            creature.tick();
            swim(creature);
        } catch (RuntimeException exception) {
            giveUp(npc, body.look(), exception);
        }
    }

    /** Hors de l'eau, un poisson se couche sur le côté. On lui fait croire qu'il nage, pour qu'il regarde le joueur en face. */
    private static void swim(LivingEntity creature) {
        if (creature instanceof AbstractFish) {
            ObfuscationReflectionHelper.setPrivateValue(Entity.class, creature, true, "wasTouchingWater");
        }
    }

    /** La créature d'un autre mod peut être mal faite. Sans ça, voir ce PNJ ferait planter le jeu à chaque connexion. */
    private static void giveUp(NPCEntity npc, NpcLook look, RuntimeException exception) {
        Cobblecopains.LOGGER.error("L'apparence {} ne marche pas sur un PNJ", look.id(), exception);
        BODIES.put(npc, new Body(look, null));
    }

    @Override
    public void render(NPCEntity npc, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
        // Sinon Cobblemon laisserait en l'air l'objet que ce PNJ tenait quand il ressemblait à un joueur
        if (npc.getDelegate() instanceof NPCClientDelegate state) {
            state.getLocatorStates().clear();
        }
        poseStack.pushPose();
        // Cobblemon rapetisse un peu ses personnages. Une créature a déjà la bonne taille
        float normal = 1 / npc.getNpc().getModelScale();
        poseStack.scale(normal, normal, normal);
        LivingEntity creature = of(npc);
        if (creature != null) {
            try {
                turn(npc, creature, partialTick);
                dress(npc, creature);
                draw(creature, npc.getScale() * npc.getRenderScale(), partialTick, poseStack, buffer, light);
            } catch (RuntimeException exception) {
                giveUp(npc, npc.getData(ModAttachments.NPC_LOOK), exception);
            }
        }
        // Le nom au-dessus de la tête
        super.render(npc, yaw, partialTick, poseStack, buffer, light);
        poseStack.popPose();
    }

    private <T extends LivingEntity> void draw(T creature, float scale, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
        EntityRenderer<? super T> renderer = entityRenderDispatcher.getRenderer(creature);
        Vec3 offset = renderer.getRenderOffset(creature, partialTick);
        // Une copie : si le dessin s'arrête au milieu, celui des autres entités n'est pas décalé
        PoseStack copy = new PoseStack();
        copy.last().pose().set(poseStack.last().pose());
        copy.last().normal().set(poseStack.last().normal());
        copy.scale(scale, scale, scale);
        copy.translate(offset.x, offset.y, offset.z);
        if (creature instanceof PackageEntity) {
            // Create ne dessine que les colis qui sont dans le monde
            ResourceLocation box = BuiltInRegistries.ITEM.getKey(PackageStyles.getDefaultBox().getItem());
            PackageRenderer.renderBox(creature, creature.getViewYRot(partialTick), copy, buffer, light, AllPartialModels.PACKAGES.get(box));
            return;
        }
        renderer.render(creature, creature.getViewYRot(partialTick), partialTick, copy, buffer, light);
    }

    private static void turn(NPCEntity npc, LivingEntity creature, float partialTick) {
        face(creature, npc.yBodyRotO, npc.yBodyRot, npc.yHeadRotO, npc.yHeadRot, npc.xRotO, npc.getXRot(), partialTick);
    }

    static void face(LivingEntity creature, float bodyBefore, float body, float headBefore, float head, float pitchBefore, float pitch, float partialTick) {
        creature.yBodyRotO = bodyBefore;
        creature.yBodyRot = body;
        creature.yRotO = bodyBefore;
        creature.setYRot(body);
        creature.yHeadRotO = headBefore;
        creature.yHeadRot = head;
        creature.xRotO = pitchBefore;
        creature.setXRot(pitch);
        if (creature instanceof EnderDragon dragon) {
            // Le dragon se dessine d'après ses derniers mouvements, et il avance à reculons
            for (double[] position : dragon.positions) {
                position[0] = Mth.rotLerp(partialTick, bodyBefore, body) + 180;
                position[1] = 0;
            }
        }
    }

    private static void dress(NPCEntity npc, LivingEntity creature) {
        if (creature instanceof PokemonEntity pokemon) {
            pokemon.setShownItem(npc.getMainHandItem());
            return;
        }
        for (EquipmentSlot slot : NpcProfile.SLOTS) {
            if (creature.getItemBySlot(slot) != npc.getItemBySlot(slot)) {
                creature.setItemSlot(slot, npc.getItemBySlot(slot));
            }
        }
    }

    @Override
    protected boolean shouldShowName(NPCEntity npc) {
        return !npc.getHideNameTag() && Minecraft.renderNames() && !npc.isInvisibleTo(Minecraft.getInstance().player);
    }

    @Override
    public ResourceLocation getTextureLocation(NPCEntity npc) {
        throw new UnsupportedOperationException("Le corps a sa propre texture");
    }
}
