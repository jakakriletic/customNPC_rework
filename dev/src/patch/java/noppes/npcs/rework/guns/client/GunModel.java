package noppes.npcs.rework.guns.client;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import javax.vecmath.Matrix4f;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ICustomModelLoader;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.common.model.IModelState;
import noppes.npcs.rework.guns.GunSpec;
import org.apache.commons.lang3.tuple.Pair;

/** The gun as an item: in other people's hands, on the ground, in frames and slots. Plain quads, so that the scene of many NPCs can record it. */
final class GunModel implements IBakedModel {
    /** A pixel of a gun in somebody's hand, in blocks: a little more than the real size, like all things here. */
    static final float THIRD = 1 / 56F;

    private final List<BakedQuad> quads;
    private final TextureAtlasSprite sprite;
    private final Map<TransformType, Matrix4f> at = new EnumMap<TransformType, Matrix4f>(TransformType.class);

    private GunModel(String id, TextureAtlasSprite sprite) {
        this.sprite = sprite;
        GunMesh mesh = GunMesh.of(id);
        boolean gun = GunSpec.of(id) != null;
        float[] o = gun ? GunPose.of(id).point("grip") : new float[3], lo = {99, 99, 99}, hi = {-99, -99, -99};
        List<BakedQuad> out = new ArrayList<BakedQuad>();
        for (float[][] part : mesh.parts.values()) {
            for (float[] f : part) {
                int[] d = new int[28];
                int n = ((int) (f[0] * 127) & 255) | ((int) (f[1] * 127) & 255) << 8 | ((int) (f[2] * 127) & 255) << 16;
                for (int c = 0; c < 4; c++) {
                    // Mirrored along the barrel, so the corners go round the other way.
                    int s = 3 + (3 - c) * 5, k = c * 7;
                    float[] p = {(f[s] - o[0]) / 64 + 0.5F, (f[s + 1] - o[1]) / 64 + 0.5F, (f[s + 2] + o[2]) / 64 + 0.5F};
                    for (int i = 0; i < 3; i++) { lo[i] = Math.min(lo[i], p[i]); hi[i] = Math.max(hi[i], p[i]); d[k + i] = Float.floatToRawIntBits(p[i]); }
                    d[k + 3] = -1;
                    d[k + 4] = Float.floatToRawIntBits(sprite.getInterpolatedU(f[s + 3] * 16)); d[k + 5] = Float.floatToRawIntBits(sprite.getInterpolatedV(f[s + 4] * 16));
                    d[k + 6] = n;
                }
                EnumFacing side = EnumFacing.getFacingFromVector(f[0], f[1], f[2]);
                out.add(new BakedQuad(d, -1, side, sprite, true, DefaultVertexFormats.ITEM));
            }
        }
        quads = Collections.unmodifiableList(out);
        float k = THIRD * 64;
        // A gun lies along the arm; a minigun is carried at the hip by an arm that hangs, so it stands off from it.
        boolean hip = gun && GunSpec.of(id).type.equals("heavy");
        at.put(TransformType.THIRD_PERSON_RIGHT_HAND, matrix(hip ? Mat.mul(Mat.move(0, 0.02F, 0.06F), Mat.turn(0, 90 - (float) Math.toDegrees(GunThird.HIP)), Mat.scale(k)) : Mat.mul(Mat.move(0, 0.02F, 0.1F), Mat.scale(k))));
        at.put(TransformType.THIRD_PERSON_LEFT_HAND, at.get(TransformType.THIRD_PERSON_RIGHT_HAND));
        at.put(TransformType.GUI, matrix(fit(Mat.mul(Mat.turn(0, 14), Mat.turn(2, gun ? 32 : 40), Mat.turn(1, -72)), lo, hi, gun ? 1.06F : 0.8F, 0, 0)));
        at.put(TransformType.FIXED, matrix(fit(Mat.mul(Mat.turn(1, 180), Mat.turn(1, -90)), lo, hi, gun ? 1.5F : 0.8F, 0, 0)));
        at.put(TransformType.GROUND, matrix(fit(Mat.turn(2, gun ? 80 : 0), lo, hi, gun ? 0.9F : 0.4F, 0, 0.12F)));
        at.put(TransformType.HEAD, matrix(fit(Mat.turn(1, -90), lo, hi, 1, 0, 1)));
    }

    private static float[] fit(float[] turn, float[] lo, float[] hi, float size, float x, float y) {
        float[] a = {99, 99, 99}, b = {-99, -99, -99};
        for (int i = 0; i < 8; i++) { float[] p = Mat.at(turn, ((i & 1) == 0 ? lo : hi)[0] - 0.5F, ((i & 2) == 0 ? lo : hi)[1] - 0.5F, ((i & 4) == 0 ? lo : hi)[2] - 0.5F); for (int k = 0; k < 3; k++) { a[k] = Math.min(a[k], p[k]); b[k] = Math.max(b[k], p[k]); } }
        float s = size / Math.max(b[0] - a[0], Math.max(b[1] - a[1], size > 0.95F && size != 1.5F ? 0 : b[2] - a[2]));
        return Mat.mul(Mat.move(x - s * (a[0] + b[0]) / 2, y - s * (a[1] + b[1]) / 2, -s * (a[2] + b[2]) / 2), Mat.scale(s), turn);
    }
    private static Matrix4f matrix(float[] m) { return new Matrix4f(m); }

    @Override public List<BakedQuad> getQuads(IBlockState state, EnumFacing side, long rand) { return side == null ? quads : Collections.<BakedQuad>emptyList(); }
    @Override public boolean isAmbientOcclusion() { return false; }
    @Override public boolean isGui3d() { return true; }
    @Override public boolean isBuiltInRenderer() { return false; }
    @Override public TextureAtlasSprite getParticleTexture() { return sprite; }
    @Override public ItemOverrideList getOverrides() { return ItemOverrideList.NONE; }
    @Override public Pair<? extends IBakedModel, Matrix4f> handlePerspective(TransformType t) { return Pair.of(this, at.get(t)); }

    /** Everything of the folder rwguns is a mesh. */
    static final class Loader implements ICustomModelLoader {
        @Override public boolean accepts(ResourceLocation l) { return l.getResourceDomain().equals("rwguns"); }
        @Override public void onResourceManagerReload(IResourceManager m) { }
        @Override public IModel loadModel(ResourceLocation l) {
            final String id = l.getResourcePath().substring(l.getResourcePath().lastIndexOf('/') + 1);
            final ResourceLocation tex = new ResourceLocation("rwguns", "guns/" + id);
            return new IModel() {
                @Override public Collection<ResourceLocation> getTextures() { return Collections.singletonList(tex); }
                @Override public IBakedModel bake(IModelState s, VertexFormat f, Function<ResourceLocation, TextureAtlasSprite> g) { return new GunModel(id, g.apply(tex)); }
            };
        }
    }
}
