package noppes.npcs.rework.core;

import java.util.List;

/** M18: added to {@code ClassInheritanceMultiMap} by {@link CrowdPatch}. */
public interface SectionHolder {
    /** The list {@code iterator()} runs over. */
    List<?> rwValues();

    SectionBoxes rwBoxes();

    void rwBoxes(SectionBoxes boxes);
}
