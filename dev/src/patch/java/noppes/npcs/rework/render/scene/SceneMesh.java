package noppes.npcs.rework.render.scene;

/** M17: an immutable piece of geometry (quads), seven ints per vertex: position, uv, normal, colour. */
final class SceneMesh {
    static final int INTS = 7;

    final int[] data;
    final int count;
    final int hash;
    /** The source had its own colours / normals; otherwise the current GL colour / normal applies. */
    final boolean color, normal;
    final int lastNormal, lastColor;
    /** First vertex in the shared buffer, valid while {@link #generation} is the store's. */
    int first;
    int generation = -1;

    SceneMesh(int[] data, int hash, boolean color, boolean normal) {
        this.data = data;
        this.count = data.length / INTS;
        this.hash = hash;
        this.color = color;
        this.normal = normal;
        this.lastNormal = data[data.length - 2];
        this.lastColor = data[data.length - 1];
    }
}
