package com.example.monsterchest.platform.services;

import com.example.monsterchest.MonsterChestEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

import java.util.Collection;
import java.util.function.Supplier;

public interface IClientPlatformHelper {
    void registerEntityRenderer(
            Supplier<EntityType<MonsterChestEntity>> entityType,
            EntityRendererProvider<MonsterChestEntity> provider
    );

    void registerExtraModels(Collection<Identifier> models);

    void submitModelPart(
            Minecraft client,
            Identifier id,
            PoseStack matrices,
            SubmitNodeCollector collector,
            int light,
            int overlay,
            int outlineColor
    );
}
