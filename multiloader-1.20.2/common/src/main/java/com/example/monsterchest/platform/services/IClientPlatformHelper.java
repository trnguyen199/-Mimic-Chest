package com.example.monsterchest.platform.services;

import com.example.monsterchest.MonsterChestEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.Collection;
import java.util.function.Supplier;

public interface IClientPlatformHelper {
    void registerEntityRenderer(
            Supplier<EntityType<MonsterChestEntity>> entityType,
            EntityRendererProvider<MonsterChestEntity> provider
    );

    void registerExtraModels(Collection<ResourceLocation> models);

    BakedModel getBakedModel(Minecraft client, ResourceLocation id);
}
