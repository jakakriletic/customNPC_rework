package noppes.npcs.rework.staffs;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Sounds while a staff is held: its material wakes up, and one clear note says that it is ready. All are sounds of the game. */
final class SpellSounds {
    private static final float[] NOTE = {0.9F, 0.6F, 1.5F, 1.2F, 1.05F, 1.7F, 1.9F, 1.6F, 1.35F, 0.5F};

    private SpellSounds() { }

    static void held(Spell k, EntityLivingBase e, int t) {
        World w = e.world;
        Vec3d at = e.getPositionEyes(1);
        if (t == k.charge && k != Spell.DIAMOND && k != Spell.IRON) { Staffs.sound(w, at, k == Spell.DEMONIC ? SoundEvents.BLOCK_NOTE_BASS : k == Spell.STONE ? SoundEvents.BLOCK_NOTE_BASEDRUM : SoundEvents.BLOCK_NOTE_CHIME, 0.5F, NOTE[k.ordinal()]); }
        switch (k) {
            case WOOD: if (t == 1) { Staffs.sound(w, at, SoundEvents.BLOCK_CHORUS_FLOWER_GROW, 0.5F, 0.8F); } if (t % 5 == 2 && t < 30) { Staffs.sound(w, at, SoundEvents.BLOCK_GRASS_STEP, 0.5F, 0.7F); } break;
            case STONE: if (t == 2) { Staffs.sound(w, at, SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD, 0.12F, 0.5F); } if (t % 4 == 1 && t < k.charge) { Staffs.sound(w, at, SoundEvents.BLOCK_GRAVEL_BREAK, 0.7F, 0.55F + t * 0.015F); } break;
            case BRONZE: if (t % 5 == 0 && t < 60) { Staffs.sound(w, at, SoundEvents.ENTITY_FIREWORK_TWINKLE, 0.18F, 1.7F); } if (t == 1) { Staffs.sound(w, at, SoundEvents.BLOCK_LEVER_CLICK, 0.4F, 1.8F); } break;
            case GOLD: if (t == 1) { Staffs.sound(w, at, SoundEvents.ENTITY_ILLAGER_CAST_SPELL, 0.45F, 1.3F); } if (t % 6 == 3 && t < 40) { Staffs.sound(w, at, SoundEvents.BLOCK_FIRE_AMBIENT, 0.6F, 1.5F); } break;
            case DIAMOND: if (t == 1) { Staffs.sound(w, at, SoundEvents.BLOCK_NOTE_CHIME, 0.4F, 1.9F); } break;
            case EMERALD: if (t == 1) { Staffs.sound(w, at, SoundEvents.ENTITY_ILLAGER_PREPARE_MIRROR, 0.45F, 1.4F); } break;
            case FROST: if (t == 1) { Staffs.sound(w, at, SoundEvents.BLOCK_SNOW_BREAK, 0.8F, 0.7F); } if (t % 5 == 3 && t < 30) { Staffs.sound(w, at, SoundEvents.BLOCK_GLASS_STEP, 0.6F, 1.5F); } break;
            case MITHRIL: if (t == 1) { Staffs.sound(w, at, SoundEvents.ENTITY_ILLAGER_PREPARE_BLINDNESS, 0.35F, 1.6F); } if (t % 6 == 4 && t < 40) { Staffs.sound(w, at, SoundEvents.BLOCK_NOTE_BELL, 0.18F, 0.8F + 0.12F * (t / 6)); } break;
            case DEMONIC: if (t == 1) { Staffs.sound(w, at, SoundEvents.EVOCATION_ILLAGER_PREPARE_ATTACK, 0.4F, 0.6F); } if (t % 8 == 4 && t < 40) { Staffs.sound(w, at, SoundEvents.ENTITY_WITHER_AMBIENT, 0.1F, 0.5F); } break;
            default:
        }
    }
}
