/**
 * The model view of Xaero's world map: the same map, seen from the south at an angle, with towers that stand up,
 * cliffs that show their faces, clear water and real shadows.
 *
 * <p>The look, its lighting numbers and the shading and ray tracing approach are ported from
 * <a href="https://github.com/SunkenInTime/diorama">Diorama</a> (MIT, Copyright (c) 2026 Dara Adedeji); see
 * {@code LICENSE-DIORAMA.txt} in the jar. Data sources, storage, projection over Xaero's map and everything
 * specific to Minecraft 1.12.2 are this mod's own.</p>
 *
 * <p>Classes without Minecraft imports (column store, tracer, tiles) run on worker threads and in plain tests.</p>
 */
package si.ladja.xaerofleet.diorama;
