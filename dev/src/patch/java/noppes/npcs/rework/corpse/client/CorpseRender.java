package noppes.npcs.rework.corpse.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import noppes.npcs.LogWriter;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.corpse.CorpseLook;
import noppes.npcs.rework.corpse.EntityRwCorpse;
import noppes.npcs.rework.rig.client.RigClient;

/**
 * Dead body, client: draws a corpse as a stand-in NPC of the same type and look (skin, URL, parts, armour,
 * held items, rig) through that NPC's own renderer. The stand-in never ticks and is never in the world; it is
 * laid down by {@link #layDown} (called from RenderNPCInterface.applyRotations) and its limbs are posed by
 * {@link CorpseModelHook} in every ModelBiped, so armour follows the body. A rigged model plays its death clip
 * and keeps its last frame. A fresh body falls over in {@value #FALL_TICKS} ticks; one loaded later lies still.
 */
public class CorpseRender extends Render<EntityRwCorpse> {
    public static final int FALL_TICKS = 14;

    public CorpseRender(RenderManager manager) {
        super(manager);
        this.shadowSize = 0;
    }

    public static void install() {
        RenderingRegistry.registerEntityRenderingHandler(EntityRwCorpse.class, CorpseRender::new);
    }

    @Override
    public void doRender(EntityRwCorpse body, double x, double y, double z, float entityYaw, float partialTicks) {
        if (!body.type.startsWith("customnpcs:") || body.type.equals("customnpcs:mount")) {
            horse(body, x, y, z, partialTicks);
            return;
        }
        EntityNPCInterface npc = standIn(body);
        if (npc == null) {
            return;
        }
        long age = body.world.getTotalWorldTime() - body.born;
        float time = Math.max(0, age + partialTicks);
        float falling = body.falling(partialTicks);
        CorpseLook look = npc.rwCorpseLook;
        look.progress = body.fall != null && body.fall.flat ? 1 : CorpseLook.fall(time / FALL_TICKS);
        look.turned = falling < 0 ? 0 : body.fall.turned(falling);
        look.flail = falling < 0 ? 0 : falling + 1;
        npc.posX = npc.prevPosX = npc.lastTickPosX = body.posX;
        npc.posY = npc.prevPosY = npc.lastTickPosY = body.posY;
        npc.posZ = npc.prevPosZ = npc.lastTickPosZ = body.posZ;
        npc.rotationYaw = npc.prevRotationYaw = body.yaw;
        npc.renderYawOffset = npc.prevRenderYawOffset = body.yaw;
        npc.rotationYawHead = npc.prevRotationYawHead = body.yaw;
        npc.rotationPitch = npc.prevRotationPitch = 0;
        npc.limbSwing = npc.limbSwingAmount = npc.prevLimbSwingAmount = 0;
        npc.ticksExisted = body.ticksExisted;
        npc.hurtTime = 0;
        // A rig lies by its death clip (held at its end); the vanilla model must not get the red death tint.
        npc.deathTime = RigClient.active(npc) ? (int) Math.min(4000, falling >= 0 ? 1 : age + 1) : 0;
        Render<Entity> render = this.renderManager.getEntityRenderObject(npc);
        if (render == null) {
            return;
        }
        try {
            render.doRender(npc, x, y, z, body.yaw, partialTicks);
        } catch (RuntimeException e) {
            body.standIn = Boolean.FALSE;
            LogWriter.error("Dead body could not be drawn; it stays hidden", e);
        } finally {
            GlStateManager.color(1, 1, 1, 1);
        }
    }

    /** M19: a horse goes down on its side, legs away from it, and lies. */
    private void horse(EntityRwCorpse body, double x, double y, double z, float partialTicks) {
        if (body.standIn == null) {
            body.standIn = Boolean.FALSE;
            try {
                Entity made = EntityList.createEntityByIDFromName(new ResourceLocation(body.type), body.world);
                if (made instanceof net.minecraft.entity.passive.AbstractHorse) {
                    net.minecraft.entity.passive.AbstractHorse h = (net.minecraft.entity.passive.AbstractHorse) made;
                    if (h instanceof net.minecraft.entity.passive.EntityHorse) {
                        ((net.minecraft.entity.passive.EntityHorse) h).setHorseVariant(body.look.getInteger("Variant"));
                        ((net.minecraft.entity.passive.EntityHorse) h).setHorseArmorStack(new net.minecraft.item.ItemStack(body.look.getCompoundTag("ArmorItem")));
                    } else if (h instanceof noppes.npcs.rework.mount.EntityRwMount) {
                        ((noppes.npcs.rework.mount.EntityRwMount) h).setTexture(body.look.getString("RwMountTexture"));
                    }
                    h.setHorseSaddled(body.look.getBoolean("Saddle"));
                    h.setEntityId(body.getEntityId());
                    body.standIn = h;
                }
            } catch (RuntimeException e) {
                LogWriter.error("Body of a horse could not be made; it stays hidden", e);
            }
        }
        if (!(body.standIn instanceof net.minecraft.entity.passive.AbstractHorse)) {
            return;
        }
        net.minecraft.entity.passive.AbstractHorse h = (net.minecraft.entity.passive.AbstractHorse) body.standIn;
        float t = Math.max(0, body.world.getTotalWorldTime() - body.born + partialTicks), p = CorpseLook.fall(t / 17F), side = (body.seed & 1) == 0 ? 1 : -1;
        h.posX = h.prevPosX = h.lastTickPosX = body.posX; h.posY = h.prevPosY = h.lastTickPosY = body.posY; h.posZ = h.prevPosZ = h.lastTickPosZ = body.posZ;
        h.rotationYaw = h.prevRotationYaw = h.renderYawOffset = h.prevRenderYawOffset = h.rotationYawHead = h.prevRotationYawHead = 0;
        h.rotationPitch = h.prevRotationPitch = 28;
        h.limbSwing = body.look.getFloat("Limb"); h.limbSwingAmount = h.prevLimbSwingAmount = 0.75F - 0.35F * p;
        h.ticksExisted = 0; h.hurtTime = h.deathTime = 0;
        Render<Entity> render = this.renderManager.getEntityRenderObject(h);
        if (render == null) {
            return;
        }
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate((float) x, (float) y, (float) z);
            GlStateManager.rotate(-body.yaw, 0, 1, 0);
            // About its feet on that side, down to half its breadth.
            GlStateManager.translate(side * -0.3F * p, 0.33F * p, 0);
            GlStateManager.rotate(side * 88 * p, 0, 0, 1);
            render.doRender(h, 0, 0, 0, 0, 0);
        } catch (RuntimeException e) {
            body.standIn = Boolean.FALSE;
            LogWriter.error("Body of a horse could not be drawn; it stays hidden", e);
        } finally {
            GlStateManager.popMatrix();
            GlStateManager.color(1, 1, 1, 1);
        }
    }

    /** The stand-in NPC of this body, made on its first draw; null when it cannot be made. */
    static EntityNPCInterface standIn(EntityRwCorpse body) {
        if (body.standIn instanceof EntityNPCInterface) {
            return (EntityNPCInterface) body.standIn;
        }
        if (body.standIn != null) {
            return null;
        }
        EntityNPCInterface npc = null;
        try {
            Entity made = EntityList.createEntityByIDFromName(new ResourceLocation(body.type), body.world);
            npc = made instanceof EntityNPCInterface ? (EntityNPCInterface) made : new EntityCustomNpc(body.world);
            npc.readSpawnData(body.look.copy());
            npc.display.setShowName(1);
            npc.ais.setStandingType(0);
            boolean humanoid = !(npc instanceof EntityCustomNpc) || ((EntityCustomNpc) npc).modelData.getEntity(npc) == null;
            npc.rwCorpseLook = CorpseLook.of(body.seed, humanoid);
            npc.setEntityId(body.getEntityId());
        } catch (RuntimeException e) {
            LogWriter.error("Dead body stand-in could not be made; the body stays hidden", e);
            body.standIn = Boolean.FALSE;
            return null;
        }
        body.standIn = npc;
        return npc;
    }

    /**
     * Instead of RenderLivingBase.applyRotations for a stand-in: turned to its body yaw, raised by half its
     * thickness, laid onto its back, face or side about its feet, by the fall progress.
     */
    public static void layDown(EntityNPCInterface npc) {
        CorpseLook look = npc.rwCorpseLook;
        float p = look.progress;
        float scale = npc.scaleY / 5.0F * npc.display.getSize();
        GlStateManager.rotate(180.0F - npc.renderYawOffset, 0.0F, 1.0F, 0.0F);
        GlStateManager.translate(0.0F, look.lift / 16.0F * scale * p, 0.0F);
        GlStateManager.rotate(look.lay * p, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(look.roll * p, 0.0F, 1.0F, 0.0F);
        if (look.turned != 0) {
            // Falling: head over heels about the middle of the body.
            GlStateManager.translate(0.0F, 0.95F * scale, 0.0F);
            GlStateManager.rotate(look.turned, 1.0F, 0.0F, 0.25F);
            GlStateManager.translate(0.0F, -0.95F * scale, 0.0F);
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityRwCorpse entity) {
        return null;
    }
}
