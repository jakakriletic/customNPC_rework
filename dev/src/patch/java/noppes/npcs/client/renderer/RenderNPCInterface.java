/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.authlib.minecraft.MinecraftProfileTexture
 *  com.mojang.authlib.minecraft.MinecraftProfileTexture$Type
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.gui.FontRenderer
 *  net.minecraft.client.model.ModelBase
 *  net.minecraft.client.renderer.GlStateManager
 *  net.minecraft.client.renderer.GlStateManager$DestFactor
 *  net.minecraft.client.renderer.GlStateManager$SourceFactor
 *  net.minecraft.client.renderer.IImageBuffer
 *  net.minecraft.client.renderer.entity.RenderLiving
 *  net.minecraft.client.renderer.texture.ITextureObject
 *  net.minecraft.client.renderer.texture.TextureManager
 *  net.minecraft.client.resources.DefaultPlayerSkin
 *  net.minecraft.entity.Entity
 *  net.minecraft.entity.EntityLiving
 *  net.minecraft.entity.EntityLivingBase
 *  net.minecraft.util.ResourceLocation
 *  org.lwjgl.opengl.GL11
 */
package noppes.npcs.client.renderer;

import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import java.io.File;
import java.security.MessageDigest;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.IImageBuffer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RwRenderAccess;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import noppes.npcs.client.ImageDownloadAlt;
import noppes.npcs.client.renderer.ImageBufferDownloadAlt;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.render.LabelCache;
import noppes.npcs.rework.render.Lod;
import noppes.npcs.rework.render.NpcBatch;
import noppes.npcs.rework.render.scene.NpcScene;
import org.lwjgl.opengl.GL11;

public class RenderNPCInterface<T extends EntityNPCInterface>
extends RenderLiving<T> {
    public static int LastTextureTick;

    public RenderNPCInterface(ModelBase model, float f) {
        super(Minecraft.getMinecraft().getRenderManager(), model, f);
    }

    /** M19: held items get a wrist while their NPC fights in a battle of armies; otherwise the layer is the vanilla one. */
    @Override
    public <V extends net.minecraft.entity.EntityLivingBase, U extends LayerRenderer<V>> boolean addLayer(U layer) {
        if (layer.getClass() == net.minecraft.client.renderer.entity.layers.LayerHeldItem.class) { super.addLayer((LayerRenderer) new noppes.npcs.rework.render.StandardLayer(this)); }
        if (CustomNpcs.RwBattle == 1 && layer.getClass() == net.minecraft.client.renderer.entity.layers.LayerHeldItem.class) {
            return super.addLayer((LayerRenderer) new noppes.npcs.rework.battle.client.BattleHeldLayer(this));
        }
        if (layer.getClass() == net.minecraft.client.renderer.entity.layers.LayerBipedArmor.class) {
            super.addLayer((LayerRenderer) new noppes.npcs.rework.render.LegionKit(this));
        }
        if (CustomNpcs.RwArmorModels == 1 && layer.getClass() == net.minecraft.client.renderer.entity.layers.LayerBipedArmor.class) {
            return super.addLayer((LayerRenderer) new noppes.npcs.rework.render.ArmorModels.Layer(this, (net.minecraft.client.renderer.entity.layers.LayerBipedArmor) (Object) layer));
        }
        return super.addLayer(layer);
    }

    /** Rework M35: true while a portrait is drawn, without a name over the head. */
    public static boolean nameless;

    public void renderName(T npc, double d, double d1, double d2) {
        if (nameless || npc == null || !this.canRenderName(npc) || this.renderManager.renderViewEntity == null) {
            return;
        }
        double d0 = npc.getDistanceSq(this.renderManager.renderViewEntity);
        // M5-K K5: na stopnji L1 (dlje od RwLodStart) brez imena in oblackov, kot onkraj 22,6 bloka.
        if (d0 > 512.0 || Lod.far(d0, CustomNpcs.RwLodStart)) {
            return;
        }
        if (((EntityNPCInterface)((Object)npc)).messages != null) {
            float height = ((EntityNPCInterface)((Object)npc)).baseHeight / 5.0f * (float)((EntityNPCInterface)((Object)npc)).display.getSize();
            float offset = ((EntityNPCInterface)((Object)npc)).height * (1.2f + (!((EntityNPCInterface)((Object)npc)).display.showName() ? 0.0f : (((EntityNPCInterface)((Object)npc)).display.getTitle().isEmpty() ? 0.15f : 0.25f)));
            ((EntityNPCInterface)((Object)npc)).messages.renderMessages(d, d1 + (double)offset, d2, 0.666667f * height, ((EntityNPCInterface)((Object)npc)).isInRange(this.renderManager.renderViewEntity, 4.0));
        }
        float scale = ((EntityNPCInterface)((Object)npc)).baseHeight / 5.0f * (float)((EntityNPCInterface)((Object)npc)).display.getSize();
        // M19: hundreds of names would hide the battle; only the man one looks at from near has his.
        if (npc.rwFighter != null && Minecraft.getMinecraft().pointedEntity != npc) { return; }
        if (((EntityNPCInterface)((Object)npc)).display.showName()) {
            this.renderLivingLabel((EntityNPCInterface)((Object)npc), (float)d, (float)d1 + ((EntityNPCInterface)((Object)npc)).height - 0.06f * scale, (float)d2, 64, ((EntityNPCInterface)((Object)npc)).getName(), ((EntityNPCInterface)((Object)npc)).display.getTitle());
        }
    }

    public void doRenderShadowAndFire(Entity par1Entity, double par2, double par4, double par6, float par8, float par9) {
        EntityNPCInterface npc = (EntityNPCInterface)par1Entity;
        this.shadowSize = npc.width;
        if (!npc.isKilled()) {
            this.rwShadowAndFire(npc, par2, par4, par6, par8, par9);
        }
    }

    // M5-K K4: napis iz display lista (rework/render/LabelCache); z RwLabelCache 0 original.
    private void rwDrawLabel(FontRenderer fontrenderer, String text, int color) {
        if (NpcScene.capturing()) {
            NpcScene.text(fontrenderer, text, color);
        } else if (CustomNpcs.RwLabelCache != 0) {
            LabelCache.drawCentered(fontrenderer, text, color);
        } else {
            fontrenderer.drawString(text, -fontrenderer.getStringWidth(text) / 2, 0, color);
        }
    }

    protected void renderLivingLabel(EntityNPCInterface npc, float d, float d1, float d2, int i, String name, String title) {
        FontRenderer fontrenderer = this.getFontRendererFromRenderManager();
        float f1 = npc.baseHeight / 5.0f * (float)npc.display.getSize();
        float f2 = 0.01666667f * f1;
        GlStateManager.pushMatrix();
        GlStateManager.translate((float)d, (float)d1, (float)d2);
        GlStateManager.glNormal3f((float)0.0f, (float)1.0f, (float)0.0f);
        GlStateManager.rotate((float)(-this.renderManager.playerViewY), (float)0.0f, (float)1.0f, (float)0.0f);
        GlStateManager.rotate((float)this.renderManager.playerViewX, (float)1.0f, (float)0.0f, (float)0.0f);
        float height = f1 / 6.5f * 2.0f;
        int color = npc.getFaction().color;
        GlStateManager.disableLighting();
        GlStateManager.depthMask((boolean)false);
        GlStateManager.translate((float)0.0f, (float)height, (float)0.0f);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate((GlStateManager.SourceFactor)GlStateManager.SourceFactor.SRC_ALPHA, (GlStateManager.DestFactor)GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, (GlStateManager.SourceFactor)GlStateManager.SourceFactor.ONE, (GlStateManager.DestFactor)GlStateManager.DestFactor.ZERO);
        if (!title.isEmpty()) {
            title = "<" + title + ">";
            float f3 = 0.01666667f * f1 * 0.6f;
            GlStateManager.translate((float)0.0f, (float)(-f1 / 6.5f * 0.4f), (float)0.0f);
            GlStateManager.scale((float)(-f3), (float)(-f3), (float)f3);
            this.rwDrawLabel(fontrenderer, title, color);
            GlStateManager.scale((float)(1.0f / -f3), (float)(1.0f / -f3), (float)(1.0f / f3));
            GlStateManager.translate((float)0.0f, (float)(f1 / 6.5f * 0.85f), (float)0.0f);
        }
        GlStateManager.scale((float)(-f2), (float)(-f2), (float)f2);
        if (npc.isInRange(this.renderManager.renderViewEntity, 4.0)) {
            GlStateManager.disableDepth();
            this.rwDrawLabel(fontrenderer, name, color + 0x55000000);
            GlStateManager.enableDepth();
        }
        GlStateManager.depthMask((boolean)true);
        GlStateManager.color((float)1.0f, (float)1.0f, (float)1.0f, (float)1.0f);
        this.rwDrawLabel(fontrenderer, name, color);
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GlStateManager.color((float)1.0f, (float)1.0f, (float)1.0f, (float)1.0f);
        GlStateManager.popMatrix();
    }

    protected void renderColor(EntityNPCInterface npc) {
        if (npc.hurtTime <= 0 && npc.deathTime <= 0) {
            float red = (float)(npc.display.getTint() >> 16 & 0xFF) / 255.0f;
            float green = (float)(npc.display.getTint() >> 8 & 0xFF) / 255.0f;
            float blue = (float)(npc.display.getTint() & 0xFF) / 255.0f;
            GlStateManager.color((float)red, (float)green, (float)blue, (float)1.0f);
        }
    }

    private void renderLiving(T npc, double d, double d1, double d2, float xoffset, float yoffset, float zoffset) {
    }

    protected void applyRotations(T npc, float f, float f1, float f2) {
        // Dead body: a corpse stand-in lies down instead (rework.corpse).
        if (((EntityNPCInterface)((Object)npc)).rwCorpseLook != null) {
            noppes.npcs.rework.corpse.client.CorpseRender.layDown((EntityNPCInterface)((Object)npc));
            return;
        }
        if (((EntityNPCInterface)((Object)npc)).isEntityAlive() && ((EntityNPCInterface)((Object)npc)).isPlayerSleeping()) {
            GlStateManager.rotate((float)((EntityNPCInterface)((Object)npc)).ais.orientation, (float)0.0f, (float)1.0f, (float)0.0f);
            GlStateManager.rotate((float)this.getDeathMaxRotation(npc), (float)0.0f, (float)0.0f, (float)1.0f);
            GlStateManager.rotate((float)270.0f, (float)0.0f, (float)1.0f, (float)0.0f);
        } else if (((EntityNPCInterface)((Object)npc)).isEntityAlive() && ((EntityNPCInterface)((Object)npc)).currentAnimation == 7) {
            GlStateManager.rotate((float)(270.0f - f1), (float)0.0f, (float)1.0f, (float)0.0f);
            float scale = (float)((EntityCustomNpc)((Object)npc)).display.getSize() / 5.0f;
            GlStateManager.translate((float)(-scale + ((EntityCustomNpc)((Object)npc)).modelData.getLegsY() * scale), (float)0.14f, (float)0.0f);
            GlStateManager.rotate((float)270.0f, (float)0.0f, (float)0.0f, (float)1.0f);
            GlStateManager.rotate((float)270.0f, (float)0.0f, (float)1.0f, (float)0.0f);
        } else {
            if (((EntityNPCInterface)((Object)npc)).rwClimbs()) { f1 = noppes.npcs.rework.climb.client.ClimbPose.yaw((EntityNPCInterface)((Object)npc), f2); }
            super.applyRotations(npc, f, f1, f2);
            if (((EntityNPCInterface)((Object)npc)).rwFighter != null) {
                noppes.npcs.rework.battle.client.BattlePose.root((EntityNPCInterface)((Object)npc));
            }
            if (((EntityNPCInterface)((Object)npc)).rwAir() != 0) { noppes.npcs.rework.air.client.AirPose.root((EntityNPCInterface)((Object)npc)); }
        }
    }

    protected void preRenderCallback(T npc, float f) {
        this.renderColor((EntityNPCInterface)((Object)npc));
        int size = ((EntityNPCInterface)((Object)npc)).display.getSize();
        GlStateManager.scale((float)(((EntityNPCInterface)((Object)npc)).scaleX / 5.0f * (float)size), (float)(((EntityNPCInterface)((Object)npc)).scaleY / 5.0f * (float)size), (float)(((EntityNPCInterface)((Object)npc)).scaleZ / 5.0f * (float)size));
    }

    /**
     * An NPC with the body of another entity class (the slim women) is drawn with the model of that class, which all of its kind share and
     * whose own renderer is never asked: without this one archer who aims leaves all of them aiming until the game is closed.
     */
    private void rwStandInPose(EntityNPCInterface npc) {
        if (!(npc instanceof EntityCustomNpc) || !(this.mainModel instanceof ModelBiped)) { return; }
        EntityLivingBase other = ((EntityCustomNpc)npc).modelData.getEntity(npc);
        if (!(other instanceof EntityNPCInterface)) { return; }
        net.minecraft.client.renderer.entity.Render<?> r = this.renderManager.getEntityRenderObject((Entity)other);
        if (r == this || !(r instanceof net.minecraft.client.renderer.entity.RenderLivingBase)) { return; }
        ModelBase model = ((net.minecraft.client.renderer.entity.RenderLivingBase<?>)r).getMainModel();
        if (model instanceof ModelBiped) {
            ((ModelBiped)model).rightArmPose = ((ModelBiped)this.mainModel).rightArmPose;
            ((ModelBiped)model).leftArmPose = ((ModelBiped)this.mainModel).leftArmPose;
        }
    }

    public void doRender(T npc, double d, double d1, double d2, float f, float f1) {
        if (((EntityNPCInterface)((Object)npc)).isKilled() && ((EntityNPCInterface)((Object)npc)).stats.hideKilledBody && ((EntityNPCInterface)((Object)npc)).deathTime > 20) {
            return;
        }
        // Dead body: the fallen NPC is replaced by its corpse at once (no vanilla fall, no body until respawn).
        if ((((EntityNPCInterface)((Object)npc)).stats.rwDeadBody || ((EntityNPCInterface)((Object)npc)).rwBodyLeft) && ((EntityNPCInterface)((Object)npc)).rwCorpseLook == null
                && (((EntityNPCInterface)((Object)npc)).getHealth() <= 0.0f || ((EntityNPCInterface)((Object)npc)).isKilled())) {
            return;
        }
        if (((EntityNPCInterface)((Object)npc)).display.getBossbar() != 1 && (((EntityNPCInterface)((Object)npc)).display.getBossbar() != 2 || !((EntityNPCInterface)((Object)npc)).isAttacking()) || ((EntityNPCInterface)((Object)npc)).isKilled() || ((EntityNPCInterface)((Object)npc)).deathTime > 20 || ((EntityNPCInterface)((Object)npc)).canSee((Entity)Minecraft.getMinecraft().player)) {
            // empty if block
        }
        if (((EntityNPCInterface)((Object)npc)).ais.getStandingType() == 3 && !((EntityNPCInterface)((Object)npc)).isWalking() && !((EntityNPCInterface)((Object)npc)).isInteracting()) {
            ((EntityNPCInterface)((Object)npc)).prevRenderYawOffset = ((EntityNPCInterface)((Object)npc)).renderYawOffset = (float)((EntityNPCInterface)((Object)npc)).ais.orientation;
        }
        this.rwStandInPose((EntityNPCInterface)((Object)npc));
        // M16: an NPC wearing a rig is drawn as that model (name label as usual).
        if (noppes.npcs.rework.rig.client.RigClient.active((EntityNPCInterface)((Object)npc))) {
            if (!this.renderOutlines && NpcScene.accepts(this, (EntityNPCInterface)((Object)npc)) && NpcScene.begin()) {
                try {
                    NpcScene.beginUnit(0, 0);
                    noppes.npcs.rework.rig.client.RigClient.render(this, (EntityNPCInterface)((Object)npc), d, d1, d2, f1);
                    if (!NpcScene.endUnit()) {
                        NpcScene.live();
                        try {
                            noppes.npcs.rework.rig.client.RigClient.render(this, (EntityNPCInterface)((Object)npc), d, d1, d2, f1);
                        } finally {
                            NpcScene.endLive();
                        }
                    }
                    this.rwSceneName(npc, d, d1, d2);
                } finally {
                    NpcScene.end();
                }
                return;
            }
            NpcScene.settle();
            noppes.npcs.rework.rig.client.RigClient.render(this, (EntityNPCInterface)((Object)npc), d, d1, d2, f1);
            this.renderName(npc, d, d1, d2);
            return;
        }
        // M14.5: equipment LOD decided from the camera-relative offset (0 in GUI previews and impostor bakes).
        boolean gearFar = this.rwGearFar;
        this.rwGearFar = noppes.npcs.rework.render.GearLod.far(d * d + d1 * d1 + d2 * d2);
        try {
            if (!this.renderOutlines && NpcScene.accepts(this, (EntityNPCInterface)((Object)npc))) {
                this.rwScene(npc, d, d1, d2, f, f1);
            } else {
                NpcScene.settle();
                super.doRender(npc, d, d1, d2, f, f1);
            }
        } finally {
            this.rwGearFar = gearFar;
        }
    }

    private boolean rwGearFar;

    // M17 (RwNpcScene): RenderLiving.doRender step by step, with the GL calls of the NPC itself captured
    // instead of sent (rework.render.scene). Events, leash and speech bubbles stay ordinary GL. A unit
    // (main model, one layer, name) the capture cannot repeat is drawn the original way at its place.
    private void rwScene(T npc, double x, double y, double z, float yaw, float partialTicks) {
        boolean cancelled;
        boolean moved = true;
        NpcScene.watch();
        try {
            cancelled = MinecraftForge.EVENT_BUS.post(new RenderLivingEvent.Pre<T>(npc, this, partialTicks, x, y, z));
        } finally {
            moved = NpcScene.endWatch();
        }
        if (!cancelled) {
            boolean captured = !moved && NpcScene.begin();
            if (!captured) {
                NpcScene.settle();
            }
            boolean named = false;
            try {
                named = this.rwSceneBody(npc, x, y, z, partialTicks, captured);
            } finally {
                if (captured) {
                    NpcScene.end();
                }
            }
            if (!named) {
                this.renderName(npc, x, y, z);
            }
            NpcScene.watch();
            try {
                MinecraftForge.EVENT_BUS.post(new RenderLivingEvent.Post<T>(npc, this, partialTicks, x, y, z));
            } finally {
                NpcScene.endWatch();
            }
        }
        if (npc.getLeashHolder() != null) {
            NpcScene.settle();
        }
        this.renderLeash(npc, x, y, z, yaw, partialTicks);
    }

    // Shadow and fire follow doRender in RenderManager.renderEntity. NPCs of the scene leave their shadow to it.
    private void rwShadowAndFire(EntityNPCInterface entity, double x, double y, double z, float yaw, float partialTicks) {
        if (this.renderOutlines || !NpcScene.accepts(this, entity)) {
            NpcScene.settle();
            super.doRenderShadowAndFire(entity, x, y, z, yaw, partialTicks);
            return;
        }
        if (this.renderManager.options == null) {
            return;
        }
        if (this.renderManager.options.entityShadows && this.shadowSize > 0.0f && !entity.isInvisible() && this.renderManager.isRenderShadow()) {
            double d = this.renderManager.getDistanceToCamera(entity.posX, entity.posY, entity.posZ);
            float f = (float)((1.0 - d / 256.0) * (double)this.shadowOpaque);
            if (f > 0.0f) {
                NpcScene.shadow(entity, x, y, z, this.shadowSize, f, partialTicks);
            }
        }
        if (entity.canRenderOnFire()) {
            NpcScene.settle();
            float size = this.shadowSize;
            this.shadowSize = 0.0f;
            try {
                super.doRenderShadowAndFire(entity, x, y, z, yaw, partialTicks);
            } finally {
                this.shadowSize = size;
            }
        }
    }

    /** RenderLivingBase.doRender between its events; true when the name needs no further drawing. */
    private boolean rwSceneBody(T npc, double x, double y, double z, float partialTicks, boolean captured) {
        GlStateManager.pushMatrix();
        GlStateManager.disableCull();
        this.mainModel.swingProgress = this.getSwingProgress(npc, partialTicks);
        boolean sits = npc.isRiding() && npc.getRidingEntity() != null && npc.getRidingEntity().shouldRiderSit();
        this.mainModel.isRiding = sits;
        this.mainModel.isChild = npc.isChild();
        try {
            float body = this.interpolateRotation(npc.prevRenderYawOffset, npc.renderYawOffset, partialTicks);
            float head = this.interpolateRotation(npc.prevRotationYawHead, npc.rotationYawHead, partialTicks);
            float turn = head - body;
            if (sits && npc.getRidingEntity() instanceof EntityLivingBase) {
                EntityLivingBase mount = (EntityLivingBase)npc.getRidingEntity();
                body = this.interpolateRotation(mount.prevRenderYawOffset, mount.renderYawOffset, partialTicks);
                float side = MathHelper.wrapDegrees(head - body);
                side = Math.max(-85.0f, Math.min(85.0f, side));
                body = head - side;
                if (side * side > 2500.0f) {
                    body += side * 0.2f;
                }
                turn = head - body;
            }
            float pitch = npc.prevRotationPitch + (npc.rotationPitch - npc.prevRotationPitch) * partialTicks;
            this.renderLivingAt(npc, x, y, z);
            float age = this.handleRotationFloat(npc, partialTicks);
            this.applyRotations(npc, age, body, partialTicks);
            float scale = this.prepareScale(npc, partialTicks);
            float amount = 0.0f;
            float swing = 0.0f;
            if (!npc.isRiding()) {
                amount = npc.prevLimbSwingAmount + (npc.limbSwingAmount - npc.prevLimbSwingAmount) * partialTicks;
                swing = npc.limbSwing - npc.limbSwingAmount * (1.0f - partialTicks);
                if (npc.isChild()) {
                    swing *= 3.0f;
                }
                if (amount > 1.0f) {
                    amount = 1.0f;
                }
                turn = head - body;
            }
            GlStateManager.enableAlpha();
            this.mainModel.setLivingAnimations(npc, swing, amount, partialTicks);
            this.mainModel.setRotationAngles(swing, amount, age, turn, pitch, scale, npc);

            boolean hurt = npc.hurtTime > 0 || npc.deathTime > 0;
            boolean plain = (this.getColorMultiplier(npc, npc.getBrightness(), partialTicks) >>> 24) == 0;
            boolean done = false;
            if (captured && plain) {
                NpcScene.beginUnit(0, hurt ? NpcScene.hurtOverlay() : 0);
                this.renderModel(npc, swing, amount, age, turn, pitch, scale);
                done = NpcScene.endUnit();
                if (done && hurt) {
                    NpcScene.white();
                }
            }
            if (!done) {
                if (captured) {
                    NpcScene.live();
                }
                try {
                    boolean tinted = this.setDoRenderBrightness(npc, partialTicks);
                    this.renderModel(npc, swing, amount, age, turn, pitch, scale);
                    if (tinted) {
                        this.unsetBrightness();
                    }
                } finally {
                    if (captured) {
                        NpcScene.endLive();
                    }
                }
            }
            GlStateManager.depthMask(true);
            int unit = 0;
            // An NPC drawn as another creature has that creature's layers (RenderCustomNpc.renderLayers).
            EntityLivingBase morph = captured ? NpcScene.morph((EntityNPCInterface)((Object)npc)) : null;
            if (!captured || morph != null) {
                done = false;
                if (captured && NpcScene.capturable(morph)) {
                    NpcScene.beginUnit(1, 0);
                    RwRenderAccess.renderLayers(this, npc, swing, amount, partialTicks, age, turn, pitch, scale);
                    done = NpcScene.endUnit();
                }
                if (!done) {
                    if (captured) {
                        NpcScene.live();
                    }
                    try {
                        RwRenderAccess.renderLayers(this, npc, swing, amount, partialTicks, age, turn, pitch, scale);
                    } finally {
                        if (captured) {
                            NpcScene.endLive();
                        }
                    }
                }
            } else for (LayerRenderer<T> layer : this.layerRenderers) {
                ++unit;
                if (this.rwGearFar && noppes.npcs.rework.render.GearLod.skips(layer)) {
                    noppes.npcs.rework.render.GearLod.skippedLayers++;
                    continue;
                }
                if (noppes.npcs.rework.render.LegionKit.skip(npc, layer)) { continue; }
                if (NpcScene.nothing(layer, npc)) { continue; }
                boolean combine = layer.shouldCombineTextures();
                done = false;
                if (captured && plain && NpcScene.capturable(layer, (EntityNPCInterface)((Object)npc), (ModelBiped)this.mainModel)) {
                    NpcScene.beginUnit(Math.min(unit, 30), hurt && combine ? NpcScene.hurtOverlay() : 0);
                    layer.doRenderLayer(npc, swing, amount, partialTicks, age, turn, pitch, scale);
                    done = NpcScene.endUnit();
                    if (done && hurt && combine) {
                        NpcScene.white();
                    }
                }
                if (!done) {
                    if (captured) {
                        NpcScene.live();
                    }
                    try {
                        boolean tinted = this.setBrightness(npc, partialTicks, combine);
                        layer.doRenderLayer(npc, swing, amount, partialTicks, age, turn, pitch, scale);
                        if (tinted) {
                            this.unsetBrightness();
                        }
                    } finally {
                        if (captured) {
                            NpcScene.endLive();
                        }
                    }
                }
            }
            if (this.rwGearFar) {
                noppes.npcs.rework.render.GearLod.farDraws++;
            }
            GlStateManager.disableRescaleNormal();
        } catch (Exception exception) {
            if (captured) {
                NpcScene.dropUnit();
            }
            noppes.npcs.LogWriter.error("Couldn't render entity", exception);
        }
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.enableCull();
        GlStateManager.popMatrix();
        if (!captured) {
            return false;
        }
        this.rwSceneName(npc, x, y, z);
        return true;
    }

    private void rwSceneName(T npc, double x, double y, double z) {
        if (((EntityNPCInterface)((Object)npc)).messages == null && NpcScene.textUsable(this.getFontRendererFromRenderManager())) {
            NpcScene.beginUnit(31, 0);
            this.renderName(npc, x, y, z);
            if (NpcScene.endUnit()) {
                return;
            }
        }
        NpcScene.nameLater(this, (EntityNPCInterface)((Object)npc), x, y, z);
    }

    protected void renderModel(T npc, float par2, float par3, float par4, float par5, float par6, float par7) {
        if (NpcScene.capturing() || CustomNpcs.RwNpcInstancing != 1 || !this.rwBatchModel(npc, par2, par3, par4, par5, par6, par7)) {
            super.renderModel(npc, par2, par3, par4, par5, par6, par7);
        }
        if (!((EntityNPCInterface)((Object)npc)).display.getOverlayTexture().isEmpty()) {
            GlStateManager.depthFunc((int)515);
            if (((EntityNPCInterface)((Object)npc)).textureGlowLocation == null) {
                ((EntityNPCInterface)((Object)npc)).textureGlowLocation = new ResourceLocation(((EntityNPCInterface)((Object)npc)).display.getOverlayTexture());
            }
            this.bindTexture(((EntityNPCInterface)((Object)npc)).textureGlowLocation);
            float f1 = 1.0f;
            GlStateManager.enableBlend();
            GlStateManager.blendFunc((int)1, (int)1);
            GlStateManager.disableLighting();
            if (((EntityNPCInterface)((Object)npc)).isInvisible()) {
                GlStateManager.depthMask((boolean)false);
            } else {
                GlStateManager.depthMask((boolean)true);
            }
            GlStateManager.color((float)1.0f, (float)1.0f, (float)1.0f, (float)1.0f);
            GlStateManager.pushMatrix();
            GlStateManager.scale((float)1.001f, (float)1.001f, (float)1.001f);
            this.mainModel.render(npc, par2, par3, par4, par5, par6, par7);
            GlStateManager.popMatrix();
            GlStateManager.enableLighting();
            GlStateManager.color((float)1.0f, (float)1.0f, (float)1.0f, (float)f1);
            GlStateManager.depthFunc((int)515);
            GlStateManager.disableBlend();
        }
    }

    // M14.5 (RwGearLodStart > 0): a far world NPC skips its held-item (and armour) layers; every
    // other layer runs exactly as in RenderLivingBase.renderLayers. Otherwise the original method.
    protected void renderLayers(T npc, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        if (!this.rwGearFar && !noppes.npcs.rework.render.LegionKit.wears(npc)) {
            super.renderLayers(npc, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale);
            return;
        }
        if (this.rwGearFar) { noppes.npcs.rework.render.GearLod.farDraws++; }
        for (net.minecraft.client.renderer.entity.layers.LayerRenderer<T> layer : this.layerRenderers) {
            if (noppes.npcs.rework.render.LegionKit.skip(npc, layer)) { continue; }
            if (this.rwGearFar && noppes.npcs.rework.render.GearLod.skips(layer)) {
                noppes.npcs.rework.render.GearLod.skippedLayers++;
                continue;
            }
            boolean flag = this.setBrightness(npc, partialTicks, layer.shouldCombineTextures());
            layer.doRenderLayer(npc, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale);
            if (flag) {
                this.unsetBrightness();
            }
        }
    }

    // M14.2: same visibility and texture bind as RenderLivingBase.renderModel; NpcBatch then draws
    // all main-model parts in one call where the original drew them, otherwise the original model.
    private boolean rwBatchModel(T npc, float par2, float par3, float par4, float par5, float par6, float par7) {
        if (this.renderOutlines || !this.isVisible(npc) || ((EntityNPCInterface)((Object)npc)).rwCorpseLook != null || !NpcBatch.accepts(this, this.mainModel, (EntityNPCInterface)((Object)npc))) {
            return false;
        }
        if (this.bindEntityTexture(npc) && !NpcBatch.render(this.mainModel, (EntityNPCInterface)((Object)npc), par7)) {
            this.mainModel.render(npc, par2, par3, par4, par5, par6, par7);
        }
        return true;
    }

    protected float handleRotationFloat(T npc, float par2) {
        if (((EntityNPCInterface)((Object)npc)).isKilled() || !((EntityNPCInterface)((Object)npc)).display.getHasLivingAnimation()) {
            return 0.0f;
        }
        return super.handleRotationFloat(npc, par2);
    }

    protected void renderLivingAt(T npc, double d, double d1, double d2) {
        this.shadowSize = (float)((EntityNPCInterface)((Object)npc)).display.getSize() / 10.0f;
        float xOffset = 0.0f;
        float yOffset = ((EntityNPCInterface)((Object)npc)).currentAnimation == 0 ? ((EntityNPCInterface)((Object)npc)).ais.bodyOffsetY / 10.0f - 0.5f : 0.0f;
        float zOffset = 0.0f;
        if (((EntityNPCInterface)((Object)npc)).isEntityAlive()) {
            if (((EntityNPCInterface)((Object)npc)).isPlayerSleeping()) {
                xOffset = (float)(-Math.cos(Math.toRadians(180 - ((EntityNPCInterface)((Object)npc)).ais.orientation)));
                zOffset = (float)(-Math.sin(Math.toRadians(((EntityNPCInterface)((Object)npc)).ais.orientation)));
                yOffset += 0.14f;
            } else if (((EntityNPCInterface)((Object)npc)).currentAnimation == 1 || npc.isRiding()) {
                yOffset -= 0.5f - ((EntityCustomNpc)((Object)npc)).modelData.getLegsY() * 0.8f;
            }
        }
        xOffset = xOffset / 5.0f * (float)((EntityNPCInterface)((Object)npc)).display.getSize();
        yOffset = yOffset / 5.0f * (float)((EntityNPCInterface)((Object)npc)).display.getSize();
        zOffset = zOffset / 5.0f * (float)((EntityNPCInterface)((Object)npc)).display.getSize();
        super.renderLivingAt(npc, d + (double)xOffset, d1 + (double)yOffset, d2 + (double)zOffset);
    }

    public ResourceLocation getEntityTexture(T npc) {
        if (((EntityNPCInterface)((Object)npc)).textureLocation == null) {
            if (((EntityNPCInterface)((Object)npc)).display.skinType == 0) {
                ((EntityNPCInterface)((Object)npc)).textureLocation = new ResourceLocation(((EntityNPCInterface)((Object)npc)).display.getSkinTexture());
            } else {
                if (LastTextureTick < 5) {
                    return DefaultPlayerSkin.getDefaultSkinLegacy();
                }
                if (((EntityNPCInterface)((Object)npc)).display.skinType == 1 && ((EntityNPCInterface)((Object)npc)).display.playerProfile != null) {
                    Minecraft minecraft = Minecraft.getMinecraft();
                    // M12.5: own profile cache with payload key and a 15 s retry of empty results.
                    Map map = noppes.npcs.CustomNpcs.RwSkinProfileCache == 1
                        ? noppes.npcs.rework.skin.ProfileSkinCache.client().lookup(((EntityNPCInterface)((Object)npc)).display.playerProfile)
                        : minecraft.getSkinManager().loadSkinFromCache(((EntityNPCInterface)((Object)npc)).display.playerProfile);
                    if (map.containsKey(MinecraftProfileTexture.Type.SKIN)) {
                        ((EntityNPCInterface)((Object)npc)).textureLocation = minecraft.getSkinManager().loadSkin((MinecraftProfileTexture)map.get(MinecraftProfileTexture.Type.SKIN), MinecraftProfileTexture.Type.SKIN);
                    }
                } else if (((EntityNPCInterface)((Object)npc)).display.skinType == 2) {
                    try {
                        MessageDigest digest = MessageDigest.getInstance("MD5");
                        byte[] hash = digest.digest(((EntityNPCInterface)((Object)npc)).display.getSkinUrl().getBytes("UTF-8"));
                        StringBuilder sb = new StringBuilder(2 * hash.length);
                        for (byte b : hash) {
                            sb.append(String.format("%02x", b & 0xFF));
                        }
                        ((EntityNPCInterface)((Object)npc)).textureLocation = new ResourceLocation("skins/" + sb.toString());
                        this.loadSkin(null, ((EntityNPCInterface)((Object)npc)).textureLocation, ((EntityNPCInterface)((Object)npc)).display.getSkinUrl());
                    }
                    catch (Exception exception) {
                        // empty catch block
                    }
                }
            }
        }
        if (((EntityNPCInterface)((Object)npc)).textureLocation == null) {
            return DefaultPlayerSkin.getDefaultSkinLegacy();
        }
        return ((EntityNPCInterface)((Object)npc)).textureLocation;
    }

    private void loadSkin(File file, ResourceLocation resource, String par1Str) {
        TextureManager texturemanager = Minecraft.getMinecraft().getTextureManager();
        if (texturemanager.getTexture(resource) != null) {
            ITextureObject existing = texturemanager.getTexture(resource);
            if (existing instanceof noppes.npcs.rework.skin.ManagedSkin) {
                ((noppes.npcs.rework.skin.ManagedSkin) existing).request();
            }
            return;
        }
        if (noppes.npcs.CustomNpcs.RwSkinPipeline == 1) {
            texturemanager.loadTexture(resource, new noppes.npcs.rework.skin.ManagedSkin(par1Str, resource));
            return;
        }
        ImageDownloadAlt object = new ImageDownloadAlt(file, par1Str, DefaultPlayerSkin.getDefaultSkinLegacy(), (IImageBuffer)new ImageBufferDownloadAlt());
        texturemanager.loadTexture(resource, (ITextureObject)object);
    }
}

