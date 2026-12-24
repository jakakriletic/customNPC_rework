package si.ladja.xaerofleet.diorama;

/** Appearance of blocks by state id ({@code id | meta << 12}, as Xaero and Minecraft number them) and biome id. */
interface LookSource {
    /** The look, or {@link #PENDING} when it is not known yet; {@link #resolve()} then finds out all that were asked for. */
    long look(int state, int biome);

    /** What is assumed to lie {@code depth} blocks (1..) under the surface block {@code state}. */
    int under(int state, int depth);

    /**
     * Finds every look this thread asked for in vain.
     *
     * @return whether there was anything to find, that is, whether the caller has to start over
     */
    boolean resolve();

    long PENDING = -1L;
}
