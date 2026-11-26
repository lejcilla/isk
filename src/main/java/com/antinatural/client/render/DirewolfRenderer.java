package com.antinatural.client.render;

import com.antinatural.AntiNatural;
import com.antinatural.client.model.DirewolfModel;
import com.antinatural.entity.Direwolf;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public class DirewolfRenderer extends GeoEntityRenderer<Direwolf> {
    private static final ResourceLocation[] BLEEDING = new ResourceLocation[4];

    static {
        for (int i = 0; i < 4; i++) BLEEDING[i] = AntiNatural.id("textures/entity/direwolf/adult/bleeding" + i + ".png");
    }

    public DirewolfRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new DirewolfModel());
        this.shadowRadius = 0.7f;
        // Bedrock: Array.bleeding[clamp(health / 4, 0, 3)] = bleeding3..bleeding0
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, Direwolf wolf, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                               VertexConsumer buffer, float partialTick, int light, int overlay) {
                if (wolf.isBaby() || wolf.getHealth() >= wolf.getMaxHealth() * 0.75f) return;
                int idx = Mth.clamp((int) (wolf.getHealth() / 4f), 0, 3);
                RenderType rt = RenderType.entityTranslucent(BLEEDING[3 - idx]);
                getRenderer().reRender(model, poseStack, buffers, wolf, rt, buffers.getBuffer(rt), partialTick, light, overlay, 1, 1, 1, 1);
            }
        });
    }

    @Override
    public void preRender(PoseStack poseStack, Direwolf wolf, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer,
                          boolean isReRender, float partialTick, int light, int overlay, float r, float g, float b, float a) {
        super.preRender(poseStack, wolf, model, buffers, buffer, isReRender, partialTick, light, overlay, r, g, b, a);
        if (!isReRender && !wolf.isBaby()) poseStack.scale(1.3f, 1.3f, 1.3f);
    }

    @Override
    public RenderType getRenderType(Direwolf wolf, ResourceLocation texture, @Nullable MultiBufferSource buffers, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }
}
