package com.example.monsterchest.client;

import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.MonsterChestMod;
import com.mojang.blaze3d.matrix.MatrixStack;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.texture.AtlasTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3f;

/** Separate baked pieces retain the reference model's UVs while the jaw and feet move. */
public class MonsterChestRenderer extends EntityRenderer<MonsterChestEntity> {
    public static final List<ResourceLocation> MODELS = Arrays.asList(
            part("body"), part("jaw"), part("tongue"), part("tendons"),
            part("front_left"), part("front_right"), part("rear_left"), part("rear_right")
    );

    public MonsterChestRenderer(EntityRendererManager context) {
        super(context);
        shadowRadius = 0.65f;
    }

    private static ResourceLocation part(String name) {
        return new ResourceLocation(MonsterChestMod.MOD_ID, "block/mimic/" + name);
    }

    @Override
    public void render(MonsterChestEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       IRenderTypeBuffer consumers, int light) {
        if (entity.isInvisible()) {
            super.render(entity, yaw, tickDelta, matrices, consumers, light);
            return;
        }
        float time = entity.tickCount + tickDelta;
        float stride = (entity.animationPosition - entity.animationSpeed * (1 - tickDelta)) * 2.5f;
        float speed = Math.min(1, MathHelper.lerp(tickDelta, entity.animationSpeedOld, entity.animationSpeed) * 3);
        float bite = entity.getBiteProgress(tickDelta);
        float jawOpen = (96 + MathHelper.sin(time * 0.28f) * 12 - bite * 70)
                * MathHelper.clamp(time / 10, 0.25f, 1);
        int overlay = OverlayTexture.pack(0, entity.hurtTime > 0 || entity.deathTime > 0);

        matrices.pushPose();
        float bodyYaw = MathHelper.rotLerp(tickDelta, entity.yBodyRotO, entity.yBodyRot);
        matrices.mulPose(Vector3f.YP.rotationDegrees(180 - bodyYaw));
        matrices.translate(0, Math.abs(MathHelper.sin(stride)) * 0.025 * speed, 0);
        if (entity.deathTime > 0) {
            matrices.mulPose(Vector3f.ZP.rotationDegrees(
                    Math.min(90, (entity.deathTime + tickDelta) * 6)));
        }
        matrices.translate(-0.5, 0, -0.5);
        draw("body", matrices, consumers, light, overlay);

        matrices.pushPose();
        pivot(matrices, 8, 10, 14);
        matrices.mulPose(Vector3f.XP.rotationDegrees(jawOpen - 112.5f));
        pivot(matrices, -8, -10, -14);
        draw("jaw", matrices, consumers, light, overlay);
        matrices.popPose();

        matrices.pushPose();
        pivot(matrices, 8, 9, 12);
        matrices.scale(1, 1 - bite * 0.4f, 1 - bite * 0.15f);
        matrices.mulPose(Vector3f.XP.rotationDegrees(MathHelper.sin(time * 0.22f) * 4));
        pivot(matrices, -8, -9, -12);
        draw("tongue", matrices, consumers, light, overlay);
        matrices.popPose();

        matrices.pushPose();
        pivot(matrices, 8, 10, 14);
        matrices.scale(1, MathHelper.clamp(jawOpen / 100, 0.2f, 1.1f), 1);
        pivot(matrices, -8, -10, -14);
        draw("tendons", matrices, consumers, light, overlay);
        matrices.popPose();

        foot("front_left", 0.85f, 1.05f, stride, speed, matrices, consumers, light, overlay);
        foot("front_right", 15.15f, 1.05f, stride + (float) Math.PI, speed, matrices, consumers, light, overlay);
        foot("rear_left", 0.85f, 14.8f, stride + (float) Math.PI, speed, matrices, consumers, light, overlay);
        foot("rear_right", 15.15f, 14.8f, stride, speed, matrices, consumers, light, overlay);
        matrices.popPose();
        super.render(entity, yaw, tickDelta, matrices, consumers, light);
    }

    private void foot(String name, float x, float z, float phase, float speed, MatrixStack matrices,
                      IRenderTypeBuffer consumers, int light, int overlay) {
        matrices.pushPose();
        pivot(matrices, x, 1.4f, z);
        matrices.mulPose(Vector3f.XP.rotationDegrees(MathHelper.sin(phase) * 22 * speed));
        pivot(matrices, -x, -1.4f, -z);
        draw(name, matrices, consumers, light, overlay);
        matrices.popPose();
    }

    private static void pivot(MatrixStack matrices, float x, float y, float z) {
        matrices.translate(x / 16, y / 16, z / 16);
    }

    @SuppressWarnings("deprecation")
    private void draw(String name, MatrixStack matrices, IRenderTypeBuffer consumers, int light, int overlay) {
        Minecraft client = Minecraft.getInstance();
        client.getBlockRenderer().getModelRenderer().renderModel(matrices.last(),
                consumers.getBuffer(RenderType.entityCutout(AtlasTexture.LOCATION_BLOCKS)),
                null, client.getModelManager().getModel(part(name)), 1, 1, 1, light, overlay);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(MonsterChestEntity entity) {
        return AtlasTexture.LOCATION_BLOCKS;
    }
}
