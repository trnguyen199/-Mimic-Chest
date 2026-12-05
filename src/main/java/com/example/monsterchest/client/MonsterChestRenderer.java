package com.example.monsterchest.client;

import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.MonsterChestMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

import java.util.List;

/** Separate baked pieces retain the reference model's UVs while the jaw, tongue, and feet animate. */
public class MonsterChestRenderer extends EntityRenderer<MonsterChestEntity> {
    public static final List<Identifier> MODELS = List.of(
            part("body"), part("jaw"), part("tongue"), part("tendons"),
            part("front_left"), part("front_right"), part("rear_left"), part("rear_right")
    );

    public MonsterChestRenderer(EntityRendererFactory.Context context) {
        super(context);
        shadowRadius = 0.65f;
    }

    private static Identifier part(String name) {
        return Identifier.of(MonsterChestMod.MOD_ID, "block/mimic/" + name);
    }

    @Override
    public void render(MonsterChestEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider consumers, int light) {
        if (entity.isInvisible()) {
            super.render(entity, yaw, tickDelta, matrices, consumers, light);
            return;
        }
        float time = entity.age + tickDelta;
        float stride = entity.limbAnimator.getPos(tickDelta) * 2.5f;
        float speed = Math.min(1, entity.limbAnimator.getSpeed(tickDelta) * 3);
        float bite = entity.getBiteProgress(tickDelta);
        float tongue = entity.getTongueProgress(tickDelta);
        float windup = entity.getLungeWindupProgress(tickDelta);
        boolean lunging = entity.isLunging();

        float jawOpen = (96 + MathHelper.sin(time * 0.28f) * 12 - bite * 70)
                * MathHelper.clamp(time / 10, 0.25f, 1);
        jawOpen = Math.max(jawOpen, 100 * Math.max(tongue, windup));
        int overlay = OverlayTexture.getUv(0, entity.hurtTime > 0 || entity.deathTime > 0);

        matrices.push();
        float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, entity.prevBodyYaw, entity.bodyYaw);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 - bodyYaw));
        matrices.translate(0, Math.abs(MathHelper.sin(stride)) * 0.025 * speed - windup * 0.08, 0);
        if (windup > 0) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-12 * windup));
        } else if (lunging) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(15));
        }
        if (entity.deathTime > 0) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(
                    Math.min(90, (entity.deathTime + tickDelta) * 6)));
        }
        matrices.translate(-0.5, 0, -0.5);
        draw("body", matrices, consumers, light, overlay);

        matrices.push();
        pivot(matrices, 8, 10, 14);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(jawOpen - 112.5f));
        pivot(matrices, -8, -10, -14);
        draw("jaw", matrices, consumers, light, overlay);
        matrices.pop();

        matrices.push();
        pivot(matrices, 8, 9, 12);
        matrices.scale(1 + tongue * 0.15f, 1 - bite * 0.4f, 1 - bite * 0.15f + tongue * 3.2f);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.sin(time * 0.22f) * 4));
        pivot(matrices, -8, -9, -12);
        draw("tongue", matrices, consumers, light, overlay);
        matrices.pop();

        matrices.push();
        pivot(matrices, 8, 10, 14);
        matrices.scale(1, MathHelper.clamp(jawOpen / 100, 0.2f, 1.1f), 1);
        pivot(matrices, -8, -10, -14);
        draw("tendons", matrices, consumers, light, overlay);
        matrices.pop();

        foot("front_left", 0.85f, 1.05f, stride, speed, matrices, consumers, light, overlay);
        foot("front_right", 15.15f, 1.05f, stride + MathHelper.PI, speed, matrices, consumers, light, overlay);
        foot("rear_left", 0.85f, 14.8f, stride + MathHelper.PI, speed, matrices, consumers, light, overlay);
        foot("rear_right", 15.15f, 14.8f, stride, speed, matrices, consumers, light, overlay);
        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, consumers, light);
    }

    private void foot(String name, float x, float z, float phase, float speed, MatrixStack matrices,
                      VertexConsumerProvider consumers, int light, int overlay) {
        matrices.push();
        pivot(matrices, x, 1.4f, z);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.sin(phase) * 22 * speed));
        pivot(matrices, -x, -1.4f, -z);
        draw(name, matrices, consumers, light, overlay);
        matrices.pop();
    }

    private static void pivot(MatrixStack matrices, float x, float y, float z) {
        matrices.translate(x / 16, y / 16, z / 16);
    }

    private void draw(String name, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.getBlockRenderManager().getModelRenderer().render(matrices.peek(),
                consumers.getBuffer(RenderLayer.getEntityCutout(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE)),
                null, client.getBakedModelManager().getModel(part(name)), 1, 1, 1, light, overlay);
    }

    @Override
    public Identifier getTexture(MonsterChestEntity entity) {
        return SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
    }
}
