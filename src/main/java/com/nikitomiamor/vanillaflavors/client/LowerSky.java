package com.nikitomiamor.vanillaflavors.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * The flat disc below the horizon. Until 26.3 the game had one of its own (renderDarkDisc) that the mod reused;
 * 26.4 replaced it with a full screen occluder, so the mod keeps its own geometry. Same size as the game's sky disc
 * and same pipeline, so it fades into the fog toward the horizon.
 */
public final class LowerSky {
    private static final float RADIUS = 512.0F;
    private static final int SIDES = 8;

    private static GpuBuffer vertices;
    private static int vertexCount;

    private LowerSky() {}

    /** Uploads the disc the first time. Called outside the render pass. */
    public static void prepare() {
        if (vertices != null) return;
        try (ByteBufferBuilder storage = new ByteBufferBuilder(256)) {
            BufferBuilder builder = new BufferBuilder(storage, PrimitiveTopology.TRIANGLE_FAN, DefaultVertexFormat.POSITION);
            builder.addVertex(0.0F, 0.0F, 0.0F);
            for (int i = 0; i <= SIDES; i++) {
                double angle = -2.0 * Math.PI * i / SIDES; // faces up, it is seen from above
                builder.addVertex((float) Math.cos(angle) * RADIUS, 0.0F, (float) Math.sin(angle) * RADIUS);
            }
            try (MeshData mesh = builder.buildOrThrow()) {
                vertexCount = mesh.drawState().vertexCount();
                vertices = RenderSystem.getDevice().createBuffer(() -> "Vanilla Flavors lower sky",
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, mesh.vertexBuffer());
            }
        }
    }

    public static void render(RenderPass renderPass, float height, Vector4f color) {
        if (vertices == null) return;
        Matrix4f modelView = RenderSystem.getModelViewMatrixCopy().translate(0.0F, height, 0.0F);
        var pipeline = RenderPipelines.sky(new RenderPipelines.SkyParameters(SkyRenderer.SkyElement.SKY_DISC));
        renderPass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, renderPass.activeSubpass()));
        renderPass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(modelView, color));
        renderPass.setVertexBuffer(0, vertices.slice());
        renderPass.draw(vertexCount, 1, 0, 0); // not indexed, like the game's sky disc
    }
}
