package com.example.monsterchest.platform;

import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.platform.services.IClientPlatformHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.util.RandomSource;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class FabricClientPlatformHelper implements IClientPlatformHelper {
    private static final Map<Identifier, ExtraModelKey<BlockStateModel>> KEYS = new ConcurrentHashMap<>();

    @Override
    public void registerEntityRenderer(
            Supplier<EntityType<MonsterChestEntity>> entityType,
            EntityRendererProvider<MonsterChestEntity> provider) {
        EntityRendererRegistry.register(entityType.get(), provider);
    }

    @Override
    public void registerExtraModels(Collection<Identifier> models) {
        for (Identifier id : models) {
            KEYS.putIfAbsent(id, ExtraModelKey.create(id::toString));
        }
        ModelLoadingPlugin.register(context ->
                KEYS.forEach((id, key) -> context.addModel(key, SimpleUnbakedExtraModel.blockStateModel(id))));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void submitModelPart(
            Minecraft client,
            Identifier id,
            PoseStack matrices,
            SubmitNodeCollector collector,
            int light,
            int overlay,
            int outlineColor) {
        ExtraModelKey<BlockStateModel> key = KEYS.get(id);
        BlockStateModel model = key != null ? client.getModelManager().getModel(key) : null;
        if (model != null) {
            List<BlockStateModelPart> parts = new ArrayList<>();
            model.collectParts(RandomSource.create(0), parts);
            collector.submitBlockModel(matrices,
                    RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS),
                    parts, new int[0], light, overlay, outlineColor);
        }
    }
}
