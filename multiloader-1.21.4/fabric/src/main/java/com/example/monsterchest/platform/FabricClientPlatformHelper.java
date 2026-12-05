package com.example.monsterchest.platform;

import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.platform.services.IClientPlatformHelper;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.Collection;
import java.util.function.Supplier;

public class FabricClientPlatformHelper implements IClientPlatformHelper {
    @Override
    public void registerEntityRenderer(
            Supplier<EntityType<MonsterChestEntity>> entityType,
            EntityRendererProvider<MonsterChestEntity> provider) {
        EntityRendererRegistry.register(entityType.get(), provider);
    }

    @Override
    public void registerExtraModels(Collection<ResourceLocation> models) {
        ModelLoadingPlugin.register(context -> context.addModels(models));
    }

    @Override
    public BakedModel getBakedModel(Minecraft client, ResourceLocation id) {
        return client.getModelManager().getModel(id);
    }
}
