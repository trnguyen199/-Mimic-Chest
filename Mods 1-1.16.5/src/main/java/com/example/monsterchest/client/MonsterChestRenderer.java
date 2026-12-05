package com.example.monsterchest.client;

import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.MonsterChestMod;
import net.minecraft.client.MinecraftClient;
import net.fabricmc.fabric.api.client.model.BakedModelManagerHelper;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3f;

import java.util.List;

/** Separate baked pieces retain the reference model's UVs while the jaw and feet move. */
public class MonsterChestRenderer extends EntityRenderer<MonsterChestEntity> {
    public static final List<Identifier> MODELS = java.util.Arrays.asList(
            part("body"), part("jaw"), part("tongue"), part("tendons"),
            part("front_left"), part("front_right"), part("rear_left"), part("rear_right")
    );

    public MonsterChestRenderer(EntityRenderDispatcher context) {
        super(context);
        shadowRadius = 0.65f;
    }

    private static Identifier part(String name) {
        return new Identifier(MonsterChestMod.MOD_ID, "block/mimic/" + name);
    }

    @Override
    public void render(MonsterChestEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider consumers, int light) {
        if (entity.isInvisible()) {
            super.render(entity, yaw, tickDelta, matrices, consumers, light);
            return;
        }
        float time = entity.age + tickDelta;
        float stride = (entity.limbAngle - entity.limbDistance * (1 - tickDelta)) * 2.5f;
        float speed = Math.min(1, MathHelper.lerp(tickDelta, entity.lastLimbDistance, entity.limbDistance) * 3);
        float bite = entity.getBiteProgress(tickDelta);
        float jawOpen = (96 + MathHelper.sin(time * 0.28f) * 12 - bite * 70)
                * MathHelper.clamp(time / 10, 0.25f, 1);
        int overlay = OverlayTexture.getUv(0, entity.hurtTime > 0 || entity.deathTime > 0);

        matrices.push();
        float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, entity.prevBodyYaw, entity.bodyYaw);
        matrices.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(180 - bodyYaw));
        matrices.translate(0, Math.abs(MathHelper.sin(stride)) * 0.025 * speed, 0);
        if (entity.deathTime > 0) {
            matrices.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(
                    Math.min(90, (entity.deathTime + tickDelta) * 6)));
        }
        matrices.translate(-0.5, 0, -0.5);
        draw("body", matrices, consumers, light, overlay);

        matrices.push();
        pivot(matrices, 8, 10, 14);
        matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(jawOpen - 112.5f));
        pivot(matrices, -8, -10, -14);
        draw("jaw", matrices, consumers, light, overlay);
        matrices.pop();

        matrices.push();
        pivot(matrices, 8, 9, 12);
        matrices.scale(1, 1 - bite * 0.4f, 1 - bite * 0.15f);
        matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(MathHelper.sin(time * 0.22f) * 4));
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
        foot("front_right", 15.15f, 1.05f, stride + (float) Math.PI, speed, matrices, consumers, light, overlay);
        foot("rear_left", 0.85f, 14.8f, stride + (float) Math.PI, speed, matrices, consumers, light, overlay);
        foot("rear_right", 15.15f, 14.8f, stride, speed, matrices, consumers, light, overlay);
        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, consumers, light);
    }

    private void foot(String name, float x, float z, float phase, float speed, MatrixStack matrices,
                      VertexConsumerProvider consumers, int light, int overlay) {
        matrices.push();
        pivot(matrices, x, 1.4f, z);
        matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(MathHelper.sin(phase) * 22 * speed));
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
                null, BakedModelManagerHelper.getModel(client.getBakedModelManager(), part(name)), 1, 1, 1, light, overlay);
    }

    @Override
    public Identifier getTexture(MonsterChestEntity entity) {
        return SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
    }
}
