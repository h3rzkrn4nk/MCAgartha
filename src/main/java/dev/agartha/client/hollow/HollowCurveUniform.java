package dev.agartha.client.hollow;

import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.system.MemoryStack;

/**
 * The curve's two numbers in one uniform buffer that every patched program shares, whoever compiled
 * it (vanilla, Sodium or Iris). It stays on a binding point none of them assign: they
 * number theirs from zero, and OpenGL 3.2 guarantees at least 36.
 */
public final class HollowCurveUniform {
    static final String BLOCK = "AgarthaHollow";
    private static final int BINDING = 35;
    private static int buffer;
    private static float sentCurvature = Float.NaN;

    private HollowCurveUniform() {}

    /** Points a freshly linked program at the shared buffer. Programs without the block are left alone. */
    public static void connect(int program) {
        int block = GL31C.glGetUniformBlockIndex(program, BLOCK);
        if (block != GL31C.GL_INVALID_INDEX) GL31C.glUniformBlockBinding(program, block, BINDING);
    }

    static void upload(float curvature, float flatRadius) {
        int previous = GL15C.glGetInteger(GL31C.GL_UNIFORM_BUFFER_BINDING);
        if (buffer == 0) buffer = GL15C.glGenBuffers();
        // Rebound every frame: a cheap guard against a renderer that borrowed the binding point.
        GL30C.glBindBufferBase(GL31C.GL_UNIFORM_BUFFER, BINDING, buffer);
        if (curvature != sentCurvature) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                GL15C.glBufferData(GL31C.GL_UNIFORM_BUFFER, stack.floats(curvature, flatRadius, 0.0F, 0.0F), GL15C.GL_DYNAMIC_DRAW);
            }
            sentCurvature = curvature;
        }
        GL15C.glBindBuffer(GL31C.GL_UNIFORM_BUFFER, previous);
    }
}
