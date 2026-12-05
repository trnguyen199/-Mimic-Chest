package com.example.monsterchest.platform;

import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.platform.services.IClientPlatformHelper;
import com.mojang.blaze3d.vertex.PoseStack;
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
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class NeoForgeClientPlatformHelper implements IClientPlatformHelper {
    private static final Map<Identifier, StandaloneModelKey<BlockStateModel>> KEYS = new ConcurrentHashMap<>();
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
    public void registerExtraModels(Collection<Identifier> models) {
        for (Identifier id : models) {
            KEYS.putIfAbsent(id, new StandaloneModelKey<>(id::toString));
        }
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
        StandaloneModelKey<BlockStateModel> key = KEYS.get(id);
        BlockStateModel model = key != null ? client.getModelManager().getStandaloneModel(key) : null;
        if (model != null) {
            List<BlockStateModelPart> parts = new ArrayList<>();
            model.collectParts(RandomSource.create(0), parts);
            collector.submitBlockModel(matrices,
                    RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS),
                    parts, new int[0], light, overlay, outlineColor);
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
