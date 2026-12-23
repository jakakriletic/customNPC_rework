package noppes.npcs.rework.render.scene;

import java.lang.reflect.Field;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.opengl.GL11;

/** M17: GlStateManager's own record of the real GL state, read into and written from the captured form. */
final class SceneState {
    private static Field current, alphaFunc, alphaRef, depthMask, depthFunc, src, dst, srcA, dstA, cullMode, unit,
            textureName, red, green, blue, alpha, fogMode, cmFace, cmMode;
    private static Object sAlpha, sAlphaOn, sLighting, sDepth, sDepthOn, sBlend, sBlendOn, sCull, sCullOn, sNormalize,
            sRescale, sFog, sFogOn, sColor, sMaterial, sMaterialOn;
    private static Object[] lights, textures, textureOn, texGenOn;
    private static final boolean OK;

    static int lightMask, fog;
    private static float realX, realY;
    /** OpenGlHelper's record is ahead of GL (GL holds realX, realY). */
    private static boolean ahead;

    static {
        boolean ok = false;
        try {
            current = field(Class.forName("net.minecraft.client.renderer.GlStateManager$BooleanState"), "currentState", "field_179201_b");
            sAlpha = of("alphaState", "field_179160_a");
            sAlphaOn = in(sAlpha, "alphaTest", "field_179208_a");
            alphaFunc = field(sAlpha.getClass(), "func", "field_179206_b");
            alphaRef = field(sAlpha.getClass(), "ref", "field_179207_c");
            sLighting = of("lightingState", "field_179158_b");
            lights = (Object[]) of("lightState", "field_179159_c");
            sMaterial = of("colorMaterialState", "field_179156_d");
            sMaterialOn = in(sMaterial, "colorMaterial", "field_179191_a");
            cmFace = field(sMaterial.getClass(), "face", "field_179189_b");
            cmMode = field(sMaterial.getClass(), "mode", "field_179190_c");
            sBlend = of("blendState", "field_179157_e");
            sBlendOn = in(sBlend, "blend", "field_179213_a");
            src = field(sBlend.getClass(), "srcFactor", "field_179211_b");
            dst = field(sBlend.getClass(), "dstFactor", "field_179212_c");
            srcA = field(sBlend.getClass(), "srcFactorAlpha", "field_179209_d");
            dstA = field(sBlend.getClass(), "dstFactorAlpha", "field_179210_e");
            sDepth = of("depthState", "field_179154_f");
            sDepthOn = in(sDepth, "depthTest", "field_179052_a");
            depthMask = field(sDepth.getClass(), "maskEnabled", "field_179050_b");
            depthFunc = field(sDepth.getClass(), "depthFunc", "field_179051_c");
            sFog = of("fogState", "field_179155_g");
            sFogOn = in(sFog, "fog", "field_179049_a");
            fogMode = field(sFog.getClass(), "mode", "field_179047_b");
            sCull = of("cullState", "field_179167_h");
            sCullOn = in(sCull, "cullFace", "field_179054_a");
            cullMode = field(sCull.getClass(), "mode", "field_179053_b");
            sNormalize = of("normalizeState", "field_179161_n");
            sRescale = of("rescaleNormalState", "field_179172_r");
            unit = field(GlStateManager.class, "activeTextureUnit", "field_179162_o");
            textures = (Object[]) of("textureState", "field_179174_p");
            textureName = field(textures[0].getClass(), "textureName", "field_179059_b");
            textureOn = new Object[textures.length];
            for (int i = 0; i < textures.length; ++i) {
                textureOn[i] = in(textures[i], "texture2DState", "field_179060_a");
            }
            Object gen = of("texGenState", "field_179166_k");
            String[][] coords = {{"s", "field_179064_a"}, {"t", "field_179062_b"}, {"r", "field_179063_c"}, {"q", "field_179061_d"}};
            texGenOn = new Object[4];
            for (int i = 0; i < 4; ++i) {
                texGenOn[i] = in(in(gen, coords[i][0], coords[i][1]), "textureGen", "field_179067_a");
            }
            sColor = of("colorState", "field_179170_t");
            red = field(sColor.getClass(), "red", "field_179195_a");
            green = field(sColor.getClass(), "green", "field_179193_b");
            blue = field(sColor.getClass(), "blue", "field_179194_c");
            alpha = field(sColor.getClass(), "alpha", "field_179192_d");
            ok = lights.length >= 2 && textures.length >= 3;
        } catch (Throwable e) {
            System.out.println("RWSCENE GL state mirror unavailable: " + e);
        }
        OK = ok;
    }

    private SceneState() {
    }

    static boolean available() {
        return OK;
    }

    private static Field field(Class<?> owner, String dev, String srg) {
        Field f = ReflectionHelper.findField(owner, dev, srg);
        f.setAccessible(true);
        return f;
    }

    private static Object of(String dev, String srg) throws IllegalAccessException {
        return field(GlStateManager.class, dev, srg).get(null);
    }

    private static Object in(Object owner, String dev, String srg) throws IllegalAccessException {
        return field(owner.getClass(), dev, srg).get(owner);
    }

    private static int on(Object state) throws IllegalAccessException {
        return current.getBoolean(state) ? 1 : 0;
    }

    /**
     * What the scene program repeats must hold for the whole pass: colour follows glColor, only the two item
     * lights, a known fog. Null when it does, otherwise the reason.
     */
    static String frame() {
        try {
            lightMask = on(lights[0]) | on(lights[1]) << 1;
            for (int i = 2; i < lights.length; ++i) {
                if (on(lights[i]) != 0) { return "light " + i; }
            }
            if (on(sMaterialOn) == 0 || cmFace.getInt(sMaterial) != GL11.GL_FRONT_AND_BACK
                    || cmMode.getInt(sMaterial) != GL11.GL_AMBIENT_AND_DIFFUSE) { return "color material"; }
            for (Object g : texGenOn) {
                if (on(g) != 0) { return "texture generation"; }
            }
            int f = fogMode.getInt(sFog);
            fog = f == GL11.GL_LINEAR ? 1 : f == GL11.GL_EXP ? 2 : f == GL11.GL_EXP2 ? 3 : 0;
            return fog == 0 ? "fog mode" : null;
        } catch (IllegalAccessException e) {
            return "reflection";
        }
    }

    /** The real state as captured codes; false when a further texture unit is in use. */
    static boolean read(int[] st) {
        try {
            if (unit.getInt(null) != 0) { return false; }
            for (int i = 2; i < textureOn.length; ++i) {
                if (on(textureOn[i]) != 0) { return false; }
            }
            st[SceneGl.ALPHA] = on(sAlphaOn);
            st[SceneGl.LIGHT] = on(sLighting);
            st[SceneGl.DEPTH] = on(sDepthOn);
            st[SceneGl.MASK] = depthMask.getBoolean(sDepth) ? 1 : 0;
            st[SceneGl.BLEND] = on(sBlendOn);
            st[SceneGl.CULL] = on(sCullOn);
            st[SceneGl.TEX0] = on(textureOn[0]);
            st[SceneGl.TEX1] = on(textureOn[1]);
            st[SceneGl.RESCALE] = on(sRescale);
            st[SceneGl.NORMALIZE] = on(sNormalize);
            st[SceneGl.FOG] = on(sFogOn);
            st[SceneGl.BLACK_FOG] = 0;
            st[SceneGl.ALPHA_FUNC] = alphaFunc.getInt(sAlpha);
            st[SceneGl.ALPHA_REF] = Float.floatToRawIntBits(alphaRef.getFloat(sAlpha));
            st[SceneGl.DEPTH_FUNC] = depthFunc.getInt(sDepth);
            st[SceneGl.SRC] = src.getInt(sBlend);
            st[SceneGl.DST] = dst.getInt(sBlend);
            st[SceneGl.SRC_A] = srcA.getInt(sBlend);
            st[SceneGl.DST_A] = dstA.getInt(sBlend);
            st[SceneGl.CULL_FACE] = cullMode.getInt(sCull);
            st[SceneGl.NEAREST] = 0;
            st[SceneGl.TEX_MATRIX] = st[SceneGl.TEX_SHIFT] = 0;
            st[SceneGl.TEXTURE] = textureName.getInt(textures[0]);
            float r = red.getFloat(sColor);
            st[SceneGl.COLOR] = r < 0.0f ? -1 : SceneGl.pack(r, green.getFloat(sColor), blue.getFloat(sColor), alpha.getFloat(sColor));
            if (!ahead) {
                realX = OpenGlHelper.lastBrightnessX;
                realY = OpenGlHelper.lastBrightnessY;
            }
            st[SceneGl.LIGHTMAP] = Math.round(OpenGlHelper.lastBrightnessX) & 0xFFFF | Math.round(OpenGlHelper.lastBrightnessY) << 16;
            st[SceneGl.UNIT] = 0;
            return true;
        } catch (IllegalAccessException e) {
            return false;
        }
    }

    /** Raster and test state for the scene program (lighting, fog and light level are its own work). */
    static void applyDraw(int[] s) {
        if (s[SceneGl.ALPHA] != 0) { GlStateManager.enableAlpha(); } else { GlStateManager.disableAlpha(); }
        GlStateManager.alphaFunc(s[SceneGl.ALPHA_FUNC], Float.intBitsToFloat(s[SceneGl.ALPHA_REF]));
        if (s[SceneGl.DEPTH] != 0) { GlStateManager.enableDepth(); } else { GlStateManager.disableDepth(); }
        GlStateManager.depthMask(s[SceneGl.MASK] != 0);
        GlStateManager.depthFunc(s[SceneGl.DEPTH_FUNC]);
        if (s[SceneGl.BLEND] != 0) { GlStateManager.enableBlend(); } else { GlStateManager.disableBlend(); }
        GlStateManager.tryBlendFuncSeparate(s[SceneGl.SRC], s[SceneGl.DST], s[SceneGl.SRC_A], s[SceneGl.DST_A]);
        if (s[SceneGl.CULL] != 0) { GlStateManager.enableCull(); } else { GlStateManager.disableCull(); }
        GlStateManager.cullFace(s[SceneGl.CULL_FACE] == GL11.GL_FRONT ? GlStateManager.CullFace.FRONT
                : s[SceneGl.CULL_FACE] == GL11.GL_BACK ? GlStateManager.CullFace.BACK : GlStateManager.CullFace.FRONT_AND_BACK);
    }

    /** The complete captured state for a unit that is drawn the original way. */
    static void apply(int[] s) {
        applyDraw(s);
        if (s[SceneGl.LIGHT] != 0) { GlStateManager.enableLighting(); } else { GlStateManager.disableLighting(); }
        if (s[SceneGl.RESCALE] != 0) { GlStateManager.enableRescaleNormal(); } else { GlStateManager.disableRescaleNormal(); }
        if (s[SceneGl.NORMALIZE] != 0) { GlStateManager.enableNormalize(); } else { GlStateManager.disableNormalize(); }
        if (s[SceneGl.FOG] != 0) { GlStateManager.enableFog(); } else { GlStateManager.disableFog(); }
        if (s[SceneGl.TEX1] != textureOnReal(1)) {
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            if (s[SceneGl.TEX1] != 0) { GlStateManager.enableTexture2D(); } else { GlStateManager.disableTexture2D(); }
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        if (s[SceneGl.TEX0] != 0) { GlStateManager.enableTexture2D(); } else { GlStateManager.disableTexture2D(); }
        if (s[SceneGl.TEXTURE] >= 0) { GlStateManager.bindTexture(s[SceneGl.TEXTURE]); }
        int c = s[SceneGl.COLOR];
        GlStateManager.color((c & 255) / 255.0f, (c >> 8 & 255) / 255.0f, (c >> 16 & 255) / 255.0f, (c >>> 24) / 255.0f);
        int n = s[SceneGl.NORMAL];
        GL11.glNormal3b((byte) n, (byte) (n >> 8), (byte) (n >> 16));
        light(s[SceneGl.LIGHTMAP]);
    }

    /** Only the record changes; GL follows when something is drawn with it ({@link #settle}). */
    static void lightAhead(float x, float y) {
        if (!ahead) {
            realX = OpenGlHelper.lastBrightnessX;
            realY = OpenGlHelper.lastBrightnessY;
        }
        OpenGlHelper.lastBrightnessX = x;
        OpenGlHelper.lastBrightnessY = y;
        ahead = realX != x || realY != y;
    }

    /** GL was given this light level by somebody else. */
    static void lightReal(float x, float y) {
        realX = x;
        realY = y;
        ahead = false;
    }

    static void settle() {
        if (ahead) {
            light(Math.round(OpenGlHelper.lastBrightnessX) & 0xFFFF | Math.round(OpenGlHelper.lastBrightnessY) << 16);
        }
    }

    /** The end of a capture, which may have changed the level itself. */
    static void captured(int packed) {
        float x = packed & 0xFFFF, y = packed >>> 16;
        OpenGlHelper.lastBrightnessX = x;
        OpenGlHelper.lastBrightnessY = y;
        ahead = realX != x || realY != y;
    }

    /** Brings GL and the record to the given light level. */
    static void light(int packed) {
        float x = packed & 0xFFFF, y = packed >>> 16;
        if (realX != x || realY != y) {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, x, y);
            realX = x;
            realY = y;
        } else {
            OpenGlHelper.lastBrightnessX = x;
            OpenGlHelper.lastBrightnessY = y;
        }
        ahead = false;
    }

    private static int textureOnReal(int u) {
        try {
            return on(textureOn[u]);
        } catch (IllegalAccessException e) {
            return -1;
        }
    }
}
