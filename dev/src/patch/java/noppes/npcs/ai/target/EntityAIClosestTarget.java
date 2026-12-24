/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.common.base.Predicate
 *  net.minecraft.entity.Entity
 *  net.minecraft.entity.EntityCreature
 *  net.minecraft.entity.EntityLivingBase
 *  net.minecraft.entity.ai.EntityAINearestAttackableTarget$Sorter
 *  net.minecraft.entity.ai.EntityAITarget
 *  net.minecraft.entity.monster.EntityMob
 *  net.minecraft.util.math.MathHelper
 */
package noppes.npcs.ai.target;

import com.google.common.base.Predicate;
import java.util.Collections;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAITarget;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.util.math.MathHelper;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.rework.ai.TargetPrefilter;

public class EntityAIClosestTarget
extends EntityAITarget {
    private final Class targetClass;
    private final int targetChance;
    private final EntityAINearestAttackableTarget.Sorter theNearestAttackableTargetSorter;
    private final Predicate targetEntitySelector;
    private EntityLivingBase targetEntity;
    private EntityNPCInterface npc;

    public EntityAIClosestTarget(EntityNPCInterface npc, Class par2Class, int par3, boolean par4, boolean par5, Predicate par6IEntitySelector) {
        super((EntityCreature)npc, par4, par5);
        this.targetClass = par2Class;
        this.targetChance = par3;
        this.theNearestAttackableTargetSorter = new EntityAINearestAttackableTarget.Sorter((Entity)npc);
        this.setMutexBits(1);
        this.targetEntitySelector = par6IEntitySelector;
        this.npc = npc;
    }

    public boolean shouldExecute() {
        // M19: in a battle of armies the battle itself chooses whom he fights; this search took a third of the tick.
        if (this.npc.rwFighter != null) {
            return false;
        }
        if (this.targetChance > 0 && this.taskOwner.getRNG().nextInt(this.targetChance) != 0) {
            return false;
        }
        double d0 = this.getTargetDistance();
        // M5-S S2: v nacinu 2 samo igralci, ce drugih tarc po predikatu ne more biti; sicer original.
        List list = this.taskOwner.world.getEntitiesWithinAABB(TargetPrefilter.scanClass(this.npc, this.targetClass), this.taskOwner.getEntityBoundingBox().grow(d0, (double)MathHelper.ceil((double)(d0 / 2.0)), d0), this.targetEntitySelector);
        Collections.sort(list, this.theNearestAttackableTargetSorter);
        if (list.isEmpty()) {
            return false;
        }
        this.targetEntity = (EntityLivingBase)list.get(0);
        return true;
    }

    public void startExecuting() {
        this.taskOwner.setAttackTarget(this.targetEntity);
        if (this.targetEntity instanceof EntityMob && ((EntityMob)this.targetEntity).getAttackTarget() == null) {
            ((EntityMob)this.targetEntity).setAttackTarget((EntityLivingBase)this.taskOwner);
        }
        super.startExecuting();
    }
}

