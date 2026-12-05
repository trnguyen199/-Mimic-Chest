package com.example.monsterchest.platform.services;

import com.example.monsterchest.MonsterChestEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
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

    void submitModelPart(
            Minecraft client,
            ResourceLocation id,
            PoseStack matrices,
            SubmitNodeCollector collector,
            int light,
            int overlay,
            int outlineColor
    );
}
