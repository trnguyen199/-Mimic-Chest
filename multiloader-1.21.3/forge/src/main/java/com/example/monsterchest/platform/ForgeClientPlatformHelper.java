package com.example.monsterchest.platform;

import com.example.monsterchest.Constants;
import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.platform.services.IClientPlatformHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.client.event.EntityRenderersEvent;

import java.io.Reader;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class ForgeClientPlatformHelper implements IClientPlatformHelper {
    private static final Map<ResourceLocation, BakedModel> MODEL_CACHE = new ConcurrentHashMap<>();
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
        // Baked lazily from ResourceManager so standalone parts work on Forge 1.21.3+.
    }

    @Override
    public BakedModel getBakedModel(Minecraft client, ResourceLocation id) {
        return MODEL_CACHE.computeIfAbsent(id, key -> bakeStandalone(client, key));
    }

    private static BakedModel bakeStandalone(Minecraft client, ResourceLocation id) {
        ResourceLocation fileId = ResourceLocation.fromNamespaceAndPath(
                id.getNamespace(), "models/" + id.getPath() + ".json");
        try (Reader reader = client.getResourceManager().openAsReader(fileId)) {
            BlockModel model = BlockModel.fromStream(reader);
            return model.bake(
                    mat -> client.getTextureAtlas(mat.atlasLocation()).apply(mat.texture()),
                    BlockModelRotation.X0_Y0,
                    true);
        } catch (Exception e) {
            Constants.LOG.error("Failed to bake standalone model {}", id, e);
            return client.getModelManager().getMissingModel();
        }
    }

    public static void clearModelCache() {
        MODEL_CACHE.clear();
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (mimicType != null && mimicRenderer != null) {
            event.registerEntityRenderer(mimicType.get(), mimicRenderer);
        }
    }
}
