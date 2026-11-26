package com.antinatural.client.render;

import com.antinatural.AntiNatural;
import com.antinatural.client.model.UnicornModel;
import com.antinatural.entity.Unicorn;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.HashMap;
import java.util.Map;

/** Bedrock render controller: skin, then wool overlay (unless sheared), then rope reins. */
public class UnicornRenderer extends GeoEntityRenderer<Unicorn> {
    private static final Map<String, ResourceLocation> WOOL = new HashMap<>();
    private static final ResourceLocation REINS = AntiNatural.id("textures/entity/unicorn/rope_rein.png");

    public UnicornRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new UnicornModel());
        this.shadowRadius = 0.8f;
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, Unicorn unicorn, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                               VertexConsumer buffer, float partialTick, int light, int overlay) {
                if (unicorn.isSheared() || unicorn.getWool() <= 0) return;
                ResourceLocation tex = WOOL.computeIfAbsent(unicorn.getWoolName(), n -> AntiNatural.id("textures/entity/unicorn/" + n + ".png"));
                RenderType rt = RenderType.entityCutoutNoCull(tex);
                getRenderer().reRender(model, poseStack, buffers, unicorn, rt, buffers.getBuffer(rt), partialTick, light, overlay, 1, 1, 1, 1);
            }
        });
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, Unicorn unicorn, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                               VertexConsumer buffer, float partialTick, int light, int overlay) {
                if (!unicorn.hasReins()) return;
                RenderType rt = RenderType.entityCutoutNoCull(REINS);
                getRenderer().reRender(model, poseStack, buffers, unicorn, rt, buffers.getBuffer(rt), partialTick, light, overlay, 1, 1, 1, 1);
            }
        });
    }

    @Override
    public void preRender(PoseStack poseStack, Unicorn unicorn, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer,
                          boolean isReRender, float partialTick, int light, int overlay, float r, float g, float b, float a) {
        super.preRender(poseStack, unicorn, model, buffers, buffer, isReRender, partialTick, light, overlay, r, g, b, a);
        if (!isReRender && unicorn.isBaby()) poseStack.scale(0.6f, 0.6f, 0.6f);
    }

    @Override
    public RenderType getRenderType(Unicorn unicorn, ResourceLocation texture, @Nullable MultiBufferSource buffers, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }
}
