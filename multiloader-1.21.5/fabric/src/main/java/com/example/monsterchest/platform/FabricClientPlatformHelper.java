package com.example.monsterchest.platform;

import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.platform.services.IClientPlatformHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class FabricClientPlatformHelper implements IClientPlatformHelper {
    private static final Map<ResourceLocation, ExtraModelKey<BlockStateModel>> KEYS = new ConcurrentHashMap<>();

    @Override
    public void registerEntityRenderer(
            Supplier<EntityType<MonsterChestEntity>> entityType,
            EntityRendererProvider<MonsterChestEntity> provider) {
        EntityRendererRegistry.register(entityType.get(), provider);
    }

    @Override
    public void registerExtraModels(Collection<ResourceLocation> models) {
        for (ResourceLocation id : models) {
            KEYS.putIfAbsent(id, ExtraModelKey.create(id::toString));
        }
        ModelLoadingPlugin.register(context ->
                KEYS.forEach((id, key) -> context.addModel(key, SimpleUnbakedExtraModel.blockStateModel(id))));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void renderModelPart(
            Minecraft client,
            ResourceLocation id,
            PoseStack matrices,
            MultiBufferSource consumers,
            int light,
            int overlay) {
        ExtraModelKey<BlockStateModel> key = KEYS.get(id);
        BlockStateModel model = key != null ? client.getModelManager().getModel(key) : null;
        if (model != null) {
            ModelBlockRenderer.renderModel(matrices.last(),
                    consumers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS)),
                    model, 1, 1, 1, light, overlay);
        }
    }
}
