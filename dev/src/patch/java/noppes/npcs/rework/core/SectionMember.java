package noppes.npcs.rework.core;

/** M18: added to {@code Entity} by {@link CrowdPatch}: the entity's place in {@link SectionBoxes}. */
public interface SectionMember {
    SectionBoxes rwSection();

    int rwSlot();

    void rwPlace(SectionBoxes section, int slot);
}
