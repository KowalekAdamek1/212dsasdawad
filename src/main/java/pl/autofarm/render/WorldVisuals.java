package pl.autofarm.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import pl.autofarm.config.FarmConfig;
import pl.autofarm.farm.FarmModule;
import pl.autofarm.gui.Theme;

import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Wizualizacje 3D w świecie: pulsujący box celu z paskiem postępu, animowany pierścień zasięgu,
 * podgląd "brusha" i efekt "ghost" po zniszczeniu bloku.
 * Bazuje na oficjalnym przykładzie Fabric (custom RenderPipeline) dla 1.21.11.
 */
public final class WorldVisuals {
    private static WorldVisuals instance;

    private static final RenderPipeline THROUGH_WALLS = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("autofarm", "pipeline/filled_through_walls"))
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withCull(false)
                    .build());

    private static final RenderPipeline WITH_DEPTH = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("autofarm", "pipeline/filled_depth"))
                    .withCull(false)
                    .build());

    private static final ByteBufferBuilder allocator = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private BufferBuilder buffer;
    private MappableRingBuffer vertexBuffer;

    public static WorldVisuals get() {
        if (instance == null) instance = new WorldVisuals();
        return instance;
    }

    // ===================================================================== extraction
    public void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        FarmConfig c = FarmConfig.get();
        FarmModule farm = FarmModule.INSTANCE;
        if (mc.player == null || mc.level == null) return;
        boolean anything = c.enabled && (c.showTarget || c.showRange || c.showBrush) || (c.ghostEffect && !farm.ghosts.isEmpty());
        if (!anything) return;

        RenderPipeline pipeline = c.throughWalls ? THROUGH_WALLS : WITH_DEPTH;
        PoseStack matrices = context.matrices();
        Vec3 camera = context.worldState().cameraRenderState.pos;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        double t = (System.currentTimeMillis() % 100000L) / 1000.0;
        int accent = Theme.accent();
        float ar = ((accent >> 16) & 0xFF) / 255f, ag = ((accent >> 8) & 0xFF) / 255f, ab = (accent & 0xFF) / 255f;

        matrices.pushPose();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        Matrix4fc m = matrices.last().pose();
        buffer = new BufferBuilder(allocator, pipeline.getVertexFormatMode(), pipeline.getVertexFormat());

        if (c.enabled) {
            // ---- pierścień zasięgu (animowane segmenty)
            if (c.showRange) {
                Vec3 pos = mc.player.getPosition(pt);
                double y = pos.y + 0.03;
                int seg = 96;
                double rad = c.range;
                for (int i = 0; i < seg; i++) {
                    double a1 = i * Math.PI * 2 / seg, a2 = (i + 1) * Math.PI * 2 / seg;
                    float wave = (float) (0.5 + 0.5 * Math.sin(a1 * 6 - t * 3.0));
                    float alpha = 0.25f + 0.55f * wave;
                    flatSegment(m, pos.x + Math.cos(a1) * rad, y, pos.z + Math.sin(a1) * rad,
                            pos.x + Math.cos(a2) * rad, y, pos.z + Math.sin(a2) * rad, 0.06, ar, ag, ab, alpha);
                }
                // wewnętrzny, wolno obracający się pierścień
                double inner = Math.max(0.6, rad * 0.25);
                for (int i = 0; i < 24; i += 2) {
                    double a1 = i * Math.PI * 2 / 24 + t * 0.8, a2 = (i + 1) * Math.PI * 2 / 24 + t * 0.8;
                    flatSegment(m, pos.x + Math.cos(a1) * inner, y, pos.z + Math.sin(a1) * inner,
                            pos.x + Math.cos(a2) * inner, y, pos.z + Math.sin(a2) * inner, 0.04, 1f, 1f, 1f, 0.35f);
                }
            }

            // ---- podgląd brusha (wszystkie bloki w zasięgu)
            if (c.showBrush) {
                List<BlockPos> list = farm.candidates();
                int n = Math.min(list.size(), 160);
                for (int i = 0; i < n; i++) {
                    BlockPos b = list.get(i);
                    if (b.equals(farm.target())) continue;
                    float pulse = (float) (0.5 + 0.5 * Math.sin(t * 4 + i * 0.35));
                    box(m, b.getX() + 0.02, b.getY() + 0.02, b.getZ() + 0.02, b.getX() + 0.98, b.getY() + 0.98, b.getZ() + 0.98,
                            ar, ag, ab, 0.06f + 0.06f * pulse);
                    edges(m, b.getX(), b.getY(), b.getZ(), b.getX() + 1, b.getY() + 1, b.getZ() + 1, 0.012, ar, ag, ab, 0.45f);
                }
            }

            // ---- aktualny cel + pasek postępu
            BlockPos tg = farm.target();
            if (c.showTarget && tg != null) {
                float pulse = (float) (0.5 + 0.5 * Math.sin(t * 6));
                double e = 0.004 + 0.02 * pulse;
                box(m, tg.getX() - e, tg.getY() - e, tg.getZ() - e, tg.getX() + 1 + e, tg.getY() + 1 + e, tg.getZ() + 1 + e,
                        ar, ag, ab, 0.16f + 0.12f * pulse);
                float prog = farm.breakProgress();
                if (prog > 0) {
                    box(m, tg.getX() + 0.05, tg.getY() + 0.02, tg.getZ() + 0.05, tg.getX() + 0.95, tg.getY() + 0.02 + 0.96 * prog, tg.getZ() + 0.95,
                            1f, 1f, 1f, 0.28f);
                }
                edges(m, tg.getX() - e, tg.getY() - e, tg.getZ() - e, tg.getX() + 1 + e, tg.getY() + 1 + e, tg.getZ() + 1 + e,
                        0.025, 1f, 1f, 1f, 0.9f);
            }
        }

        // ---- ghost: zniszczony blok kurczy się, unosi i znika
        if (c.ghostEffect) {
            long now = System.currentTimeMillis();
            for (FarmModule.Ghost g : farm.ghosts) {
                float k = Math.min(1f, (now - g.time()) / 450f);
                float ease = 1f - (1f - k) * (1f - k);
                double half = 0.5 * (1f - ease);
                double cx = g.pos().getX() + 0.5, cy = g.pos().getY() + 0.5 + ease * 0.6, cz = g.pos().getZ() + 0.5;
                float a = (1f - k) * 0.55f;
                box(m, cx - half, cy - half, cz - half, cx + half, cy + half, cz + half, ar, ag, ab, a);
                edges(m, cx - half, cy - half, cz - half, cx + half, cy + half, cz + half, 0.015, 1f, 1f, 1f, a);
            }
        }

        matrices.popPose();
        draw(mc, pipeline);
    }

    // ===================================================================== geometria
    private void flatSegment(Matrix4fc m, double x1, double y, double z1, double x2, double y2, double z2,
                             double w, float r, float g, float b, float a) {
        double dx = x2 - x1, dz = z2 - z1;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1e-6) return;
        double nx = -dz / len * w / 2, nz = dx / len * w / 2;
        buffer.addVertex(m, (float) (x1 - nx), (float) y, (float) (z1 - nz)).setColor(r, g, b, a);
        buffer.addVertex(m, (float) (x1 + nx), (float) y, (float) (z1 + nz)).setColor(r, g, b, a);
        buffer.addVertex(m, (float) (x2 + nx), (float) y2, (float) (z2 + nz)).setColor(r, g, b, a);
        buffer.addVertex(m, (float) (x2 - nx), (float) y2, (float) (z2 - nz)).setColor(r, g, b, a);
    }

    /** Krawędzie boxa jako cienkie prostopadłościany (linie w 1.21.11 wymagają osobnego shadera). */
    private void edges(Matrix4fc m, double x1, double y1, double z1, double x2, double y2, double z2,
                       double th, float r, float g, float b, float a) {
        double h = th / 2;
        // 4 krawędzie wzdłuż X
        box(m, x1, y1 - h, z1 - h, x2, y1 + h, z1 + h, r, g, b, a);
        box(m, x1, y2 - h, z1 - h, x2, y2 + h, z1 + h, r, g, b, a);
        box(m, x1, y1 - h, z2 - h, x2, y1 + h, z2 + h, r, g, b, a);
        box(m, x1, y2 - h, z2 - h, x2, y2 + h, z2 + h, r, g, b, a);
        // 4 wzdłuż Y
        box(m, x1 - h, y1, z1 - h, x1 + h, y2, z1 + h, r, g, b, a);
        box(m, x2 - h, y1, z1 - h, x2 + h, y2, z1 + h, r, g, b, a);
        box(m, x1 - h, y1, z2 - h, x1 + h, y2, z2 + h, r, g, b, a);
        box(m, x2 - h, y1, z2 - h, x2 + h, y2, z2 + h, r, g, b, a);
        // 4 wzdłuż Z
        box(m, x1 - h, y1 - h, z1, x1 + h, y1 + h, z2, r, g, b, a);
        box(m, x2 - h, y1 - h, z1, x2 + h, y1 + h, z2, r, g, b, a);
        box(m, x1 - h, y2 - h, z1, x1 + h, y2 + h, z2, r, g, b, a);
        box(m, x2 - h, y2 - h, z1, x2 + h, y2 + h, z2, r, g, b, a);
    }

    private void box(Matrix4fc m, double dx1, double dy1, double dz1, double dx2, double dy2, double dz2,
                     float r, float g, float b, float a) {
        float minX = (float) dx1, minY = (float) dy1, minZ = (float) dz1, maxX = (float) dx2, maxY = (float) dy2, maxZ = (float) dz2;
        BufferBuilder bb = buffer;
        bb.addVertex(m, minX, minY, maxZ).setColor(r, g, b, a);
        bb.addVertex(m, maxX, minY, maxZ).setColor(r, g, b, a);
        bb.addVertex(m, maxX, maxY, maxZ).setColor(r, g, b, a);
        bb.addVertex(m, minX, maxY, maxZ).setColor(r, g, b, a);

        bb.addVertex(m, maxX, minY, minZ).setColor(r, g, b, a);
        bb.addVertex(m, minX, minY, minZ).setColor(r, g, b, a);
        bb.addVertex(m, minX, maxY, minZ).setColor(r, g, b, a);
        bb.addVertex(m, maxX, maxY, minZ).setColor(r, g, b, a);

        bb.addVertex(m, minX, minY, minZ).setColor(r, g, b, a);
        bb.addVertex(m, minX, minY, maxZ).setColor(r, g, b, a);
        bb.addVertex(m, minX, maxY, maxZ).setColor(r, g, b, a);
        bb.addVertex(m, minX, maxY, minZ).setColor(r, g, b, a);

        bb.addVertex(m, maxX, minY, maxZ).setColor(r, g, b, a);
        bb.addVertex(m, maxX, minY, minZ).setColor(r, g, b, a);
        bb.addVertex(m, maxX, maxY, minZ).setColor(r, g, b, a);
        bb.addVertex(m, maxX, maxY, maxZ).setColor(r, g, b, a);

        bb.addVertex(m, minX, maxY, maxZ).setColor(r, g, b, a);
        bb.addVertex(m, maxX, maxY, maxZ).setColor(r, g, b, a);
        bb.addVertex(m, maxX, maxY, minZ).setColor(r, g, b, a);
        bb.addVertex(m, minX, maxY, minZ).setColor(r, g, b, a);

        bb.addVertex(m, minX, minY, minZ).setColor(r, g, b, a);
        bb.addVertex(m, maxX, minY, minZ).setColor(r, g, b, a);
        bb.addVertex(m, maxX, minY, maxZ).setColor(r, g, b, a);
        bb.addVertex(m, minX, minY, maxZ).setColor(r, g, b, a);
    }

    // ===================================================================== drawing (wg docs Fabric 1.21.11)
    private void draw(Minecraft client, RenderPipeline pipeline) {
        MeshData builtBuffer = buffer.build();
        buffer = null;
        if (builtBuffer == null) return;
        MeshData.DrawState drawParameters = builtBuffer.drawState();
        VertexFormat format = drawParameters.format();

        int vertexBufferSize = drawParameters.vertexCount() * format.getVertexSize();
        if (vertexBuffer == null || vertexBuffer.size() < vertexBufferSize) {
            if (vertexBuffer != null) vertexBuffer.close();
            vertexBuffer = new MappableRingBuffer(() -> "autofarm visuals", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, vertexBufferSize);
        }
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        try (GpuBuffer.MappedView mappedView = commandEncoder.mapBuffer(vertexBuffer.currentBuffer().slice(0, builtBuffer.vertexBuffer().remaining()), false, true)) {
            MemoryUtil.memCopy(builtBuffer.vertexBuffer(), mappedView.data());
        }
        GpuBuffer vertices = vertexBuffer.currentBuffer();

        GpuBuffer indices;
        VertexFormat.IndexType indexType;
        if (pipeline.getVertexFormatMode() == VertexFormat.Mode.QUADS) {
            builtBuffer.sortQuads(allocator, RenderSystem.getProjectionType().vertexSorting());
            indices = pipeline.getVertexFormat().uploadImmediateIndexBuffer(builtBuffer.indexBuffer());
            indexType = builtBuffer.drawState().indexType();
        } else {
            RenderSystem.AutoStorageIndexBuffer shapeIndexBuffer = RenderSystem.getSequentialBuffer(pipeline.getVertexFormatMode());
            indices = shapeIndexBuffer.getBuffer(drawParameters.indexCount());
            indexType = shapeIndexBuffer.type();
        }

        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "autofarm visuals pass", client.getMainRenderTarget().getColorTextureView(), OptionalInt.empty(),
                        client.getMainRenderTarget().getDepthTextureView(), OptionalDouble.empty())) {
            renderPass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setVertexBuffer(0, vertices);
            renderPass.setIndexBuffer(indices, indexType);
            renderPass.drawIndexed(0, 0, drawParameters.indexCount(), 1);
        }
        builtBuffer.close();
        vertexBuffer.rotate();
    }

    public void close() {
        allocator.close();
        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }
    }
}
