package noppes.npcs.rework.corpse.client;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.corpse.CorpseLook;

/**
 * Dead body, client: called by the core patch at the end of ModelBiped.setRotationAngles (every biped model:
 * the NPC's body, vanilla and modded armour). For a corpse stand-in it turns head and limbs towards the
 * body's {@link CorpseLook} by the fall progress; for anything else it returns at once.
 */
public final class CorpseModelHook {
    private CorpseModelHook() {
    }

    public static void limbs(ModelBiped model, Entity entity) {
        noppes.npcs.rework.battle.client.BattlePose.limbs(model, entity);
        if (!(entity instanceof EntityNPCInterface)) {
            noppes.npcs.rework.guns.client.GunThird.limbs(model, entity);
            noppes.npcs.rework.staffs.client.StaffThird.limbs(model, entity);
            return;
        }
        CorpseLook look = ((EntityNPCInterface) entity).rwCorpseLook;
        if (look == null) {
            noppes.npcs.rework.guns.client.GunThird.limbs(model, entity);
            noppes.npcs.rework.climb.client.ClimbPose.limbs(model, (EntityNPCInterface) entity);
            if (((EntityNPCInterface) entity).rwAir() == 0) { noppes.npcs.rework.shield.client.ShieldPose.limbs(model, (EntityNPCInterface) entity); } else { noppes.npcs.rework.air.client.AirPose.limbs(model, (EntityNPCInterface) entity); }
            return;
        }
        float p = look.progress;
        noppes.npcs.rework.battle.client.BattlePose.lies((EntityNPCInterface) entity, p);
        pose(model.bipedHead, look.head, p);
        pose(model.bipedRightArm, look.rightArm, p);
        pose(model.bipedLeftArm, look.leftArm, p);
        pose(model.bipedRightLeg, look.rightLeg, p);
        pose(model.bipedLeftLeg, look.leftLeg, p);
        model.bipedBody.rotateAngleX = model.bipedBody.rotateAngleY = model.bipedBody.rotateAngleZ = 0;
        ModelBiped.copyModelAngles(model.bipedHead, model.bipedHeadwear);
    }

    private static void pose(ModelRenderer part, float[] angles, float p) {
        if (part == null) {
            return;
        }
        part.rotateAngleX += (angles[0] - part.rotateAngleX) * p;
        part.rotateAngleY += (angles[1] - part.rotateAngleY) * p;
        part.rotateAngleZ += (angles[2] - part.rotateAngleZ) * p;
    }
}
