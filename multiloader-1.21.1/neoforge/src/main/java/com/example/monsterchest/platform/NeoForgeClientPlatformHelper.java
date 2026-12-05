package com.example.monsterchest.platform;

import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.platform.services.IClientPlatformHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

public class NeoForgeClientPlatformHelper implements IClientPlatformHelper {
    private static final List<ResourceLocation> EXTRA_MODELS = new ArrayList<>();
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
        EXTRA_MODELS.addAll(models);
    }

    @Override
    public BakedModel getBakedModel(Minecraft client, ResourceLocation id) {
        return client.getModelManager().getModel(ModelResourceLocation.standalone(id));
    }

    public static void registerModels(ModelEvent.RegisterAdditional event) {
        for (ResourceLocation id : EXTRA_MODELS) {
            event.register(ModelResourceLocation.standalone(id));
        }
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (mimicType != null && mimicRenderer != null) {
            event.registerEntityRenderer(mimicType.get(), mimicRenderer);
        }
    }
}
