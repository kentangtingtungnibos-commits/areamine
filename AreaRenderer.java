package com.areaminer.render;

import com.areaminer.AreaMinerClient;
import com.areaminer.area.AreaSelection;
import com.areaminer.area.MiningArea;
import com.areaminer.config.MinerConfig;
import com.areaminer.mining.MiningController;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.util.math.Vec3d;

/**
 * Draws the mining area outline, the pending selection points and the current target.
 * Only line geometry is used, so it is cheap. If a future Minecraft update changes the render API,
 * everything that touches the renderer is inside {@link #lineBuffer(VertexConsumerProvider)} and {@link #box}.
 */
public final class AreaRenderer {
    private AreaRenderer() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(AreaRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        MinerConfig cfg = AreaMinerClient.config();
        if (cfg == null || !cfg.showArea) return;

        AreaSelection sel = AreaMinerClient.selection();
        MiningController ctrl = AreaMinerClient.controller();
        MiningArea area = sel.area();
        BlockPos p1 = sel.pos1();
        BlockPos p2 = sel.pos2();
        BlockPos target = ctrl.target();
        if (area == null && p1 == null && p2 == null) return;

        MatrixStack matrices = context.matrices();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || consumers == null) return;

        Vec3d cam = context.worldState().cameraRenderState.pos;
        VertexConsumer lines = lineBuffer(consumers);

        if (area != null) {
            float r = 0.25f, g = 0.65f, b = 1.0f; // blue = idle / off
            if (ctrl.state() == MiningController.State.RUNNING) { r = 0.2f; g = 1.0f; b = 0.45f; }
            else if (ctrl.state() == MiningController.State.PAUSED) { r = 1.0f; g = 0.85f; b = 0.2f; }
            box(matrices, lines, cam,
                    area.min().getX(), area.min().getY(), area.min().getZ(),
                    area.max().getX() + 1.0, area.max().getY() + 1.0, area.max().getZ() + 1.0,
                    r, g, b, 0.95f);
        }

        // Selection points (green = point 1, red = point 2)
        if (p1 != null) pointBox(matrices, lines, cam, p1, 0.2f, 1.0f, 0.2f);
        if (p2 != null && !p2.equals(p1)) pointBox(matrices, lines, cam, p2, 1.0f, 0.3f, 0.3f);

        if (cfg.showTargetHighlight && target != null) {
            double e = 0.003;
            box(matrices, lines, cam,
                    target.getX() - e, target.getY() - e, target.getZ() - e,
                    target.getX() + 1 + e, target.getY() + 1 + e, target.getZ() + 1 + e,
                    1.0f, 0.5f, 0.1f, 1.0f); // orange
        }
    }

    private static void pointBox(MatrixStack m, VertexConsumer lines, Vec3d cam, BlockPos p, float r, float g, float b) {
        double e = 0.002;
        box(m, lines, cam, p.getX() - e, p.getY() - e, p.getZ() - e, p.getX() + 1 + e, p.getY() + 1 + e, p.getZ() + 1 + e, r, g, b, 1.0f);
    }

    private static VertexConsumer lineBuffer(VertexConsumerProvider consumers) {
        return consumers.getBuffer(RenderLayers.lines());
    }

    private static void box(MatrixStack matrices, VertexConsumer lines, Vec3d cam,
                            double x1, double y1, double z1, double x2, double y2, double z2,
                            float r, float g, float b, float a) {
        // Minecraft 1.21.11 moved the cuboid outline helper out of VertexRendering.
        // Build a VoxelShape in camera-relative coordinates and draw its outline.
        Box bounds = new Box(
                x1 - cam.x, y1 - cam.y, z1 - cam.z,
                x2 - cam.x, y2 - cam.y, z2 - cam.z
        );
        int color = ((int) (a * 255.0f) << 24)
                | ((int) (r * 255.0f) << 16)
                | ((int) (g * 255.0f) << 8)
                | (int) (b * 255.0f);
        VertexRendering.drawOutline(matrices, lines, VoxelShapes.cuboid(bounds),
                0.0, 0.0, 0.0, color, 1.0f);
    }
}
