package com.example.monsterchest.client;

import com.example.monsterchest.Constants;
import com.example.monsterchest.MonsterChestEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.List;

/** Separate baked pieces retain the reference model's UVs while the jaw and feet move. */
public class MonsterChestRenderer extends EntityRenderer<MonsterChestEntity, MonsterChestRenderer.MimicRenderState> {
    public static final List<ResourceLocation> MODELS = List.of(
            part("body"), part("jaw"), part("tongue"), part("tendons"),
            part("front_left"), part("front_right"), part("rear_left"), part("rear_right")
    );

    public MonsterChestRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.65f;
    }

    private static ResourceLocation part(String name) {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "block/mimic/" + name);
    }

    @Override
    public MimicRenderState createRenderState() {
        return new MimicRenderState();
    }

    @Override
    public void extractRenderState(MonsterChestEntity entity, MimicRenderState state, float tickDelta) {
        super.extractRenderState(entity, state, tickDelta);
        state.time = entity.tickCount + tickDelta;
        state.stride = entity.walkAnimation.position(tickDelta) * 2.5f;
        state.speed = Math.min(1, entity.walkAnimation.speed(tickDelta) * 3);
        state.bite = entity.getBiteProgress(tickDelta);
        state.tongue = entity.getTongueProgress(tickDelta);
        state.windup = entity.getLungeWindupProgress(tickDelta);
        state.lunging = entity.isLunging();
        state.bodyYaw = Mth.rotLerp(tickDelta, entity.yBodyRotO, entity.yBodyRot);
        state.deathTime = entity.deathTime > 0 ? entity.deathTime + tickDelta : 0;
        state.hurtOrDead = entity.hurtTime > 0 || entity.deathTime > 0;
        state.isInvisible = entity.isInvisible();
    }

    @Override
    public void render(MimicRenderState state, PoseStack matrices,
                       MultiBufferSource consumers, int light) {
        if (state.isInvisible) {
            super.render(state, matrices, consumers, light);
            return;
        }
        float time = state.time;
        float stride = state.stride;
        float speed = state.speed;
        float bite = state.bite;
        float tongue = state.tongue;
        float windup = state.windup;
        boolean lunging = state.lunging;
        float jawOpen = (96 + Mth.sin(time * 0.28f) * 12 - bite * 70)
                * Mth.clamp(time / 10, 0.25f, 1);
        jawOpen = Math.max(jawOpen, 100 * Math.max(tongue, windup));
        int overlay = OverlayTexture.pack(0, state.hurtOrDead);

        matrices.pushPose();
        matrices.mulPose(Axis.YP.rotationDegrees(180 - state.bodyYaw));
        matrices.translate(0, Math.abs(Mth.sin(stride)) * 0.025 * speed - windup * 0.08, 0);
        if (windup > 0) {
            matrices.mulPose(Axis.XP.rotationDegrees(-12 * windup));
        } else if (lunging) {
            matrices.mulPose(Axis.XP.rotationDegrees(15));
        }
        if (state.deathTime > 0) {
            matrices.mulPose(Axis.ZP.rotationDegrees(Math.min(90, state.deathTime * 6)));
        }
        matrices.translate(-0.5, 0, -0.5);
        draw("body", matrices, consumers, light, overlay);

        matrices.pushPose();
        pivot(matrices, 8, 10, 14);
        matrices.mulPose(Axis.XP.rotationDegrees(jawOpen - 112.5f));
        pivot(matrices, -8, -10, -14);
        draw("jaw", matrices, consumers, light, overlay);
        matrices.popPose();

        matrices.pushPose();
        pivot(matrices, 8, 9, 12);
        matrices.scale(1 + tongue * 0.15f, 1 - bite * 0.4f, 1 - bite * 0.15f + tongue * 3.2f);
        matrices.mulPose(Axis.XP.rotationDegrees(Mth.sin(time * 0.22f) * 4));
        pivot(matrices, -8, -9, -12);
        draw("tongue", matrices, consumers, light, overlay);
        matrices.popPose();

        matrices.pushPose();
        pivot(matrices, 8, 10, 14);
        matrices.scale(1, Mth.clamp(jawOpen / 100, 0.2f, 1.1f), 1);
        pivot(matrices, -8, -10, -14);
        draw("tendons", matrices, consumers, light, overlay);
        matrices.popPose();

        foot("front_left", 0.85f, 1.05f, stride, speed, matrices, consumers, light, overlay);
        foot("front_right", 15.15f, 1.05f, stride + Mth.PI, speed, matrices, consumers, light, overlay);
        foot("rear_left", 0.85f, 14.8f, stride + Mth.PI, speed, matrices, consumers, light, overlay);
        foot("rear_right", 15.15f, 14.8f, stride, speed, matrices, consumers, light, overlay);
        matrices.popPose();
        super.render(state, matrices, consumers, light);
    }

    private void foot(String name, float x, float z, float phase, float speed, PoseStack matrices,
                      MultiBufferSource consumers, int light, int overlay) {
        matrices.pushPose();
        pivot(matrices, x, 1.4f, z);
        matrices.mulPose(Axis.XP.rotationDegrees(Mth.sin(phase) * 22 * speed));
        pivot(matrices, -x, -1.4f, -z);
        draw(name, matrices, consumers, light, overlay);
        matrices.popPose();
    }

    private static void pivot(PoseStack matrices, float x, float y, float z) {
        matrices.translate(x / 16, y / 16, z / 16);
    }

    @SuppressWarnings("deprecation")
    private void draw(String name, PoseStack matrices, MultiBufferSource consumers, int light, int overlay) {
        Minecraft client = Minecraft.getInstance();
        client.getBlockRenderer().getModelRenderer().renderModel(matrices.last(),
                consumers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS)),
                null, ClientServices.CLIENT.getBakedModel(client, part(name)), 1, 1, 1, light, overlay);
    }

    public static class MimicRenderState extends EntityRenderState {
        public float time;
        public float stride;
        public float speed;
        public float bite;
        public float tongue;
        public float windup;
        public boolean lunging;
        public float bodyYaw;
        public float deathTime;
        public boolean hurtOrDead;
        public boolean isInvisible;
    }
}
