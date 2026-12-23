package noppes.npcs.rework.render.scene;

import java.nio.IntBuffer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.ARBDrawIndirect;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.GL43;
import org.lwjgl.opengl.GLContext;

/**
 * M17: draws the collected frame. One program repeats the fixed-function steps of the original (two item
 * lights with glColor material, normal rescale, texture, red hurt tint, light map, fog); alpha test, blending and
 * depth stay fixed-function. One call per bucket draws all its pieces for all NPCs at once.
 */
final class SceneProgram {
    // Free of the aliases of the conventional arrays (0 position, 2 normal, 3 colour, 8 texture coordinates).
    private static final int A_ROW = 10, A_COLOR = 13, A_LIGHT = 14, A_OVERLAY = 15, A_NORMAL = 7, A_SHIFT = 6;

    private static Object context;
    private static boolean capable, indirect, radial;
    private static int program, vao, instances, commands, nearest;
    private static int uTexture, uLighting, uNormal, uFog, uBlackFog, uLightmap, uLights, uRadial, uTexMatrix, uTexLinear;
    private static int vTexture, vLighting, vNormal, vFog, vBlackFog, vLightmap, vTexMatrix;
    private static float[] vTexLinear;
    static long programs, calls;

    private SceneProgram() {
    }

    /** Once per frame; null when the scene can be drawn, otherwise why not. */
    static String frame() {
        ContextCapabilities caps = GLContext.getCapabilities();
        if (caps != context) {
            context = caps;
            program = vao = instances = commands = nearest = 0;
            SceneMeshes.release(false);
            capable = caps.OpenGL33 && (caps.OpenGL42 || caps.GL_ARB_base_instance);
            indirect = caps.OpenGL43 || caps.GL_ARB_multi_draw_indirect && caps.GL_ARB_draw_indirect;
        }
        if (!capable) {
            return "OpenGL 3.3 with base instance";
        }
        if (GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) != 0) {
            return "another program is active";
        }
        // EntityRenderer.setupFog selects radial fog distance where GL_NV_fog_distance exists.
        radial = caps.GL_NV_fog_distance && GL11.glGetInteger(0x855A) == 0x855B;
        return null;
    }

    static boolean create() {
        if (program != 0) {
            return true;
        }
        int vs = shader(GL20.GL_VERTEX_SHADER, VERTEX), fs = vs == 0 ? 0 : shader(GL20.GL_FRAGMENT_SHADER, FRAGMENT);
        if (fs == 0) {
            if (vs != 0) { GL20.glDeleteShader(vs); }
            return false;
        }
        int p = GL20.glCreateProgram();
        GL20.glAttachShader(p, vs);
        GL20.glAttachShader(p, fs);
        GL20.glBindAttribLocation(p, A_ROW, "iRow0");
        GL20.glBindAttribLocation(p, A_ROW + 1, "iRow1");
        GL20.glBindAttribLocation(p, A_ROW + 2, "iRow2");
        GL20.glBindAttribLocation(p, A_COLOR, "iColor");
        GL20.glBindAttribLocation(p, A_LIGHT, "iLight");
        GL20.glBindAttribLocation(p, A_OVERLAY, "iOverlay");
        GL20.glBindAttribLocation(p, A_NORMAL, "iNormal");
        GL20.glBindAttribLocation(p, A_SHIFT, "iShift");
        GL20.glLinkProgram(p);
        GL20.glDetachShader(p, vs);
        GL20.glDetachShader(p, fs);
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            System.out.println("RWSCENE program link failed: " + GL20.glGetProgramInfoLog(p, 4096));
            GL20.glDeleteProgram(p);
            return false;
        }
        uTexture = GL20.glGetUniformLocation(p, "rwTextureOn");
        uLighting = GL20.glGetUniformLocation(p, "rwLighting");
        uNormal = GL20.glGetUniformLocation(p, "rwNormalMode");
        uFog = GL20.glGetUniformLocation(p, "rwFogMode");
        uBlackFog = GL20.glGetUniformLocation(p, "rwBlackFog");
        uLightmap = GL20.glGetUniformLocation(p, "rwLightmapOn");
        uLights = GL20.glGetUniformLocation(p, "rwLights");
        uRadial = GL20.glGetUniformLocation(p, "rwFogRadial");
        uTexMatrix = GL20.glGetUniformLocation(p, "rwTexMatrix");
        uTexLinear = GL20.glGetUniformLocation(p, "rwTexLinear");
        GL20.glUseProgram(p);
        GL20.glUniform1i(GL20.glGetUniformLocation(p, "rwTex"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(p, "rwLightmap"), 1);
        GL20.glUseProgram(0);
        vTexture = vLighting = vNormal = vFog = vBlackFog = vLightmap = vTexMatrix = -1;
        vTexLinear = null;

        nearest = GL33.glGenSamplers();
        GL33.glSamplerParameteri(nearest, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL33.glSamplerParameteri(nearest, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        instances = GL15.glGenBuffers();
        commands = GL15.glGenBuffers();
        program = p;
        ++programs;
        return true;
    }

    private static int shader(int type, String source) {
        int s = GL20.glCreateShader(type);
        GL20.glShaderSource(s, source);
        GL20.glCompileShader(s);
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            System.out.println("RWSCENE shader compile failed: " + GL20.glGetShaderInfoLog(s, 4096));
            GL20.glDeleteShader(s);
            return 0;
        }
        return s;
    }

    private static void attributes() {
        vao = GL30.glGenVertexArrays();
        GL30.glBindVertexArray(vao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, SceneMeshes.vbo);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
        SceneMeshes.pointers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, instances);
        int stride = SceneBatch.INTS * 4;
        for (int r = 0; r < 3; ++r) {
            attribute(A_ROW + r, 4, GL11.GL_FLOAT, false, stride, r * 16);
        }
        attribute(A_COLOR, 4, GL11.GL_UNSIGNED_BYTE, true, stride, 48);
        attribute(A_LIGHT, 2, GL11.GL_SHORT, false, stride, 52);
        attribute(A_OVERLAY, 4, GL11.GL_UNSIGNED_BYTE, true, stride, 56);
        attribute(A_NORMAL, 4, GL11.GL_BYTE, true, stride, 60);
        // The same four bytes: unlit pieces with a texture matrix carry its shift instead of a normal.
        attribute(A_SHIFT, 2, GL11.GL_UNSIGNED_SHORT, false, stride, 60);
    }

    private static void attribute(int at, int size, int type, boolean normalized, int stride, int offset) {
        GL20.glEnableVertexAttribArray(at);
        GL20.glVertexAttribPointer(at, size, type, normalized, stride, (long) offset);
        GL33.glVertexAttribDivisor(at, 1);
    }

    /** Sends everything {@link SceneBatch} holds. */
    static void send() {
        SceneBatch.build();
        try {
            SceneMeshes.upload();
            stream(GL15.GL_ARRAY_BUFFER, instances, SceneBatch.instances);
            if (indirect) {
                stream(ARBDrawIndirect.GL_DRAW_INDIRECT_BUFFER, commands, SceneBatch.commands);
            }
        } finally {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        }
    }

    /** Draws the names or everything else. GL state afterwards: buffers, program and VAO unbound. */
    static void draw(boolean names) {
        int from = 0, to = 0;
        for (int a = 0; a < SceneBatch.activeCount; ++a) {
            if (SceneBatch.active[a].unit() < SceneBatch.NAME_UNIT) {
                ++to;
            }
        }
        if (names) {
            from = to;
            to = SceneBatch.activeCount;
        }
        if (from == to) {
            return;
        }
        try {
            if (indirect) {
                GL15.glBindBuffer(ARBDrawIndirect.GL_DRAW_INDIRECT_BUFFER, commands);
            }
            if (vao == 0) {
                attributes();
            } else {
                GL30.glBindVertexArray(vao);
            }
            GL20.glUseProgram(program);
            GL20.glUniform1i(uLights, SceneState.lightMask);
            GL20.glUniform1i(uRadial, radial ? 1 : 0);
            boolean sampler = false;
            for (int a = from; a < to; ++a) {
                SceneBatch.Bucket k = SceneBatch.active[a];
                if (k.commands == 0) {
                    continue;
                }
                int[] s = SceneBatch.stateOf(k.state);
                SceneState.applyDraw(s);
                GlStateManager.bindTexture(k.texture);
                if (sampler != (s[SceneGl.NEAREST] != 0)) {
                    sampler = !sampler;
                    GL33.glBindSampler(0, sampler ? nearest : 0);
                }
                uniforms(s);
                if (indirect) {
                    GL43.glMultiDrawArraysIndirect(GL11.GL_QUADS, k.firstCommand * 16L, k.commands, 0);
                    ++calls;
                } else {
                    for (int c = k.firstCommand, e = c + k.commands; c < e; ++c) {
                        GL42.glDrawArraysInstancedBaseInstance(GL11.GL_QUADS, SceneBatch.commands.get(c * 4 + 2),
                                SceneBatch.commands.get(c * 4), SceneBatch.commands.get(c * 4 + 1),
                                SceneBatch.commands.get(c * 4 + 3));
                        ++calls;
                    }
                }
            }
            if (sampler) {
                GL33.glBindSampler(0, 0);
            }
        } finally {
            GL30.glBindVertexArray(0);
            GL20.glUseProgram(0);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            if (indirect) {
                GL15.glBindBuffer(ARBDrawIndirect.GL_DRAW_INDIRECT_BUFFER, 0);
            }
            // Array draws leave the current colour undefined.
            GlStateManager.resetColor();
        }
    }

    private static void stream(int target, int buffer, IntBuffer data) {
        GL15.glBindBuffer(target, buffer);
        GL15.glBufferData(target, data, GL15.GL_STREAM_DRAW);
    }

    /** Uniform values stay in the program; only changes are sent. */
    private static void uniforms(int[] s) {
        int normal = s[SceneGl.NORMALIZE] != 0 ? 2 : s[SceneGl.RESCALE];
        int fog = s[SceneGl.FOG] != 0 ? SceneState.fog : 0;
        if (vTexture != s[SceneGl.TEX0]) { GL20.glUniform1i(uTexture, vTexture = s[SceneGl.TEX0]); }
        if (vLighting != s[SceneGl.LIGHT]) { GL20.glUniform1i(uLighting, vLighting = s[SceneGl.LIGHT]); }
        if (vNormal != normal) { GL20.glUniform1i(uNormal, vNormal = normal); }
        if (vFog != fog) { GL20.glUniform1i(uFog, vFog = fog); }
        if (vBlackFog != s[SceneGl.BLACK_FOG]) { GL20.glUniform1i(uBlackFog, vBlackFog = s[SceneGl.BLACK_FOG]); }
        int on = s[SceneGl.TEX_MATRIX] == 0 ? 0 : 1;
        if (vTexMatrix != on) { GL20.glUniform1i(uTexMatrix, vTexMatrix = on); }
        if (on != 0 && vTexLinear != SceneTex.linear(s[SceneGl.TEX_MATRIX])) {
            float[] l = vTexLinear = SceneTex.linear(s[SceneGl.TEX_MATRIX]);
            GL20.glUniform4f(uTexLinear, l[0], l[1], l[2], l[3]);
        }
        if (vLightmap != s[SceneGl.TEX1]) { GL20.glUniform1i(uLightmap, vLightmap = s[SceneGl.TEX1]); }
    }

    static void release() {
        boolean same = context == GLContext.getCapabilities();
        if (same) {
            if (program != 0) {
                GL20.glDeleteProgram(program);
                GL15.glDeleteBuffers(instances);
                GL15.glDeleteBuffers(commands);
                GL33.glDeleteSamplers(nearest);
            }
            if (vao != 0) { GL30.glDeleteVertexArrays(vao); }
        }
        SceneMeshes.release(same);
        program = vao = instances = commands = nearest = 0;
    }

    private static final String VERTEX = String.join("\n",
        "#version 150 compatibility",
        "in vec4 iRow0;",
        "in vec4 iRow1;",
        "in vec4 iRow2;",
        "in vec4 iColor;",
        "in vec2 iLight;",
        "in vec4 iOverlay;",
        "in vec4 iNormal;",
        "in vec2 iShift;",
        "uniform bool rwLighting;",
        "uniform int rwNormalMode;",
        "uniform int rwLights;",
        "uniform bool rwFogRadial;",
        "uniform bool rwTexMatrix;",
        "uniform vec4 rwTexLinear;",
        "out vec4 rwColor;",
        "out vec2 rwUv;",
        "out vec2 rwLm;",
        "out float rwFogDist;",
        "flat out vec4 rwOverlay;",
        "vec4 rwLight(gl_LightSourceParameters s, vec3 n, vec3 eye, vec4 c) {",
        "    vec3 l;",
        "    float att = 1.0;",
        "    if (s.position.w == 0.0) {",
        "        l = normalize(s.position.xyz);",
        "    } else {",
        "        vec3 d = s.position.xyz - eye;",
        "        float dist = length(d);",
        "        l = d / dist;",
        "        att = 1.0 / (s.constantAttenuation + s.linearAttenuation * dist + s.quadraticAttenuation * dist * dist);",
        "    }",
        "    return att * (s.ambient * c + max(dot(n, l), 0.0) * s.diffuse * c);",
        "}",
        "void main() {",
        "    vec4 p = vec4(gl_Vertex.xyz, 1.0);",
        "    vec3 eye = vec3(dot(iRow0, p), dot(iRow1, p), dot(iRow2, p));",
        "    gl_Position = gl_ProjectionMatrix * vec4(eye, 1.0);",
        "    vec4 c = gl_Color * iColor;",
        "    if (rwLighting) {",
        // Inverse transpose of the model-view 3x3 by cofactors.
        "        vec3 a0 = vec3(iRow0.x, iRow1.x, iRow2.x), a1 = vec3(iRow0.y, iRow1.y, iRow2.y), a2 = vec3(iRow0.z, iRow1.z, iRow2.z);",
        "        vec3 c0 = cross(a1, a2), c1 = cross(a2, a0), c2 = cross(a0, a1);",
        "        float det = dot(a0, c0);",
        // Geometry without normals takes the current normal, sent with the instance (w > 0).
        "        vec3 m = iNormal.w > 0.0 ? iNormal.xyz : gl_Normal;",
        "        vec3 n = (c0 * m.x + c1 * m.y + c2 * m.z) / det;",
        "        if (rwNormalMode == 2) { n = normalize(n); }",
        // GL_RESCALE_NORMAL: 1 / |third row of the inverse model-view 3x3|.
        "        else if (rwNormalMode == 1) { n *= abs(det) * inversesqrt(dot(c2, c2)); }",
        "        vec4 lit = gl_FrontMaterial.emission + gl_LightModel.ambient * c;",
        "        if ((rwLights & 1) != 0) { lit += rwLight(gl_LightSource[0], n, eye, c); }",
        "        if ((rwLights & 2) != 0) { lit += rwLight(gl_LightSource[1], n, eye, c); }",
        "        c = clamp(vec4(lit.rgb, c.a), 0.0, 1.0);",
        "    }",
        "    rwColor = c;",
        "    vec2 uv = gl_MultiTexCoord0.st;",
        "    if (rwTexMatrix) { uv = vec2(dot(rwTexLinear.xy, uv), dot(rwTexLinear.zw, uv)) + iShift / 65536.0; }",
        "    rwUv = uv;",
        "    rwLm = (gl_TextureMatrix[1] * vec4(iLight, 0.0, 1.0)).st;",
        "    rwFogDist = rwFogRadial ? length(eye) : abs(eye.z);",
        "    rwOverlay = iOverlay;",
        "}");

    private static final String FRAGMENT = String.join("\n",
        "#version 150 compatibility",
        "uniform sampler2D rwTex;",
        "uniform sampler2D rwLightmap;",
        "uniform bool rwTextureOn;",
        "uniform bool rwLightmapOn;",
        "uniform bool rwBlackFog;",
        "uniform int rwFogMode;",
        "in vec4 rwColor;",
        "in vec2 rwUv;",
        "in vec2 rwLm;",
        "in float rwFogDist;",
        "flat in vec4 rwOverlay;",
        "void main() {",
        "    vec4 t = rwTextureOn ? texture2D(rwTex, rwUv) : vec4(1.0);",
        "    vec4 c = rwColor * t;",
        // RenderLivingBase.setBrightness: tint between texture and light map, alpha of the texture alone.
        "    if (rwOverlay.a > 0.0) { c = vec4(mix(c.rgb, rwOverlay.rgb, rwOverlay.a), rwTextureOn ? t.a : rwColor.a); }",
        "    if (rwLightmapOn) { c *= texture2D(rwLightmap, rwLm); }",
        "    if (rwFogMode != 0) {",
        "        float f;",
        "        if (rwFogMode == 1) { f = (gl_Fog.end - rwFogDist) * gl_Fog.scale; }",
        "        else if (rwFogMode == 2) { f = exp(-gl_Fog.density * rwFogDist); }",
        "        else { float e = gl_Fog.density * rwFogDist; f = exp(-e * e); }",
        "        c.rgb = mix(rwBlackFog ? vec3(0.0) : gl_Fog.color.rgb, c.rgb, clamp(f, 0.0, 1.0));",
        "    }",
        "    gl_FragColor = c;",
        "}");
}
