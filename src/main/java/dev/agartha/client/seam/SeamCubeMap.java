package dev.agartha.client.seam;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.InputStream;
import java.nio.IntBuffer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.system.MemoryUtil;

/**
 * A GL cubemap built from six panorama faces (name_0.png to name_5.png), as 26.1's
 * CubeMapTexture builds it: face i of the cube (+X, -X, +Y, -Y, +Z, -Z) is the file with
 * suffix {@link #SUFFIXES}[i], flipped vertically. seam_portal.fsh samples it with (x, -y, -z)
 * to match. 1.21.1 has no cubemap texture of its own, only the six-texture title panorama.
 */
final class SeamCubeMap implements AutoCloseable {
    private static final String[] SUFFIXES = {"_1.png", "_3.png", "_5.png", "_4.png", "_0.png", "_2.png"};

    private int id;

    private SeamCubeMap(int id) {
        this.id = id;
    }

    int id() {
        return id;
    }

    /** The faces as uploaded: GL layer (+X, -X, +Y, -Y, +Z, -Z), rows in upload order. */
    record Faces(int size, int[][] layers) {
    }

    /** Reads the six faces of {@code location} (a path without the _N.png suffix) into upload
     *  order: each face file per {@link #SUFFIXES}, rows flipped. Texels are as
     *  NativeImage stores them (ABGR ints: RGBA bytes, little-endian). */
    static Faces readFaces(ResourceManager resources, ResourceLocation location) throws IOException {
        int size = -1;
        int[][] layers = new int[6][];
        for (int i = 0; i < 6; i++) {
            ResourceLocation file = location.withSuffix(SUFFIXES[i]);
            try (InputStream in = resources.open(file); NativeImage face = NativeImage.read(NativeImage.Format.RGBA, in)) {
                if (size < 0) size = face.getWidth();
                // A cubemap's faces are squares of one size; a missing or odd face is no cube.
                if (face.getWidth() != size || face.getHeight() != size || size < 16) {
                    throw new IOException("Seam panorama " + file + " is not a " + size + "x" + size + " face");
                }
                int[] texels = new int[size * size];
                for (int y = 0; y < size; y++) {
                    for (int x = 0; x < size; x++) texels[y * size + x] = face.getPixelRGBA(x, size - 1 - y);
                }
                layers[i] = texels;
            }
        }
        return new Faces(size, layers);
    }

    /** Loads the six faces of {@code location} into a GL cubemap. */
    static SeamCubeMap load(ResourceManager resources, ResourceLocation location) throws IOException {
        RenderSystem.assertOnRenderThread();
        Faces faces = readFaces(resources, location);
        int size = faces.size();
        int id = GlStateManager._genTexture();
        GL11.glBindTexture(GL13.GL_TEXTURE_CUBE_MAP, id);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);
        IntBuffer pixels = MemoryUtil.memAllocInt(size * size);
        try {
            for (int i = 0; i < 6; i++) {
                pixels.clear();
                pixels.put(faces.layers()[i]).flip();
                GL11.glTexImage2D(GL13.GL_TEXTURE_CUBE_MAP_POSITIVE_X + i, 0, GL11.GL_RGBA8, size, size, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
            }
        } finally {
            MemoryUtil.memFree(pixels);
        }
        GL11.glTexParameteri(GL13.GL_TEXTURE_CUBE_MAP, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL13.GL_TEXTURE_CUBE_MAP, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL13.GL_TEXTURE_CUBE_MAP, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL13.GL_TEXTURE_CUBE_MAP, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL13.GL_TEXTURE_CUBE_MAP, GL12.GL_TEXTURE_WRAP_R, GL12.GL_CLAMP_TO_EDGE);
        GL11.glBindTexture(GL13.GL_TEXTURE_CUBE_MAP, 0);
        return new SeamCubeMap(id);
    }

    @Override
    public void close() {
        if (id != 0) {
            RenderSystem.deleteTexture(id);
            id = 0;
        }
    }
}
