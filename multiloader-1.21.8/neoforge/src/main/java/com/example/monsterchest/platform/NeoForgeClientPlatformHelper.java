package com.example.monsterchest.platform;

import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.platform.services.IClientPlatformHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class NeoForgeClientPlatformHelper implements IClientPlatformHelper {
    private static final Map<ResourceLocation, StandaloneModelKey<BlockStateModel>> KEYS = new ConcurrentHashMap<>();
    private static Supplier<EntityType<MonsterChestEntity>> mimicType;
    private static EntityRendererProvider<MonsterChestEntity> mimicRenderer;

    @Override
    public void registerEntityRenderer(
            Supplier<EntityType<MonsterChestEntity>> entityType,
            EntityRendererProvider<MonsterChestEntity> provider) {
        mimicType = entityType;
        mimicRenderer = provider;
    }

    @Override
    public void registerExtraModels(Collection<ResourceLocation> models) {
        for (ResourceLocation id : models) {
            KEYS.putIfAbsent(id, new StandaloneModelKey<>(id::toString));
        }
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
        StandaloneModelKey<BlockStateModel> key = KEYS.get(id);
        BlockStateModel model = key != null ? client.getModelManager().getStandaloneModel(key) : null;
        if (model != null) {
            ModelBlockRenderer.renderModel(matrices.last(),
                    consumers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS)),
                    model, 1, 1, 1, light, overlay);
        }
    }

    public static void registerModels(ModelEvent.RegisterStandalone event) {
        KEYS.forEach((id, key) -> event.register(key, SimpleUnbakedStandaloneModel.blockStateModel(id)));
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (mimicType != null && mimicRenderer != null) {
            event.registerEntityRenderer(mimicType.get(), mimicRenderer);
        }
    }
}
