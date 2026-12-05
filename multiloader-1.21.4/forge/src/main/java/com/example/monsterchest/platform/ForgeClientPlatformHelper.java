package com.example.monsterchest.platform;

import com.example.monsterchest.Constants;
import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.platform.services.IClientPlatformHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.block.model.TextureSlots;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.SpriteGetter;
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

    @SuppressWarnings("deprecation")
    private static BakedModel bakeStandalone(Minecraft client, ResourceLocation id) {
        ResourceLocation fileId = ResourceLocation.fromNamespaceAndPath(
                id.getNamespace(), "models/" + id.getPath() + ".json");
        try (Reader reader = client.getResourceManager().openAsReader(fileId)) {
            BlockModel model = BlockModel.fromStream(reader);
            ModelDebugName debugName = id::toString;
            TextureSlots slots = new TextureSlots.Resolver().addLast(model.getTextureSlots()).resolve(debugName);
            SpriteGetter sprites = new SpriteGetter() {
                @Override
                public TextureAtlasSprite get(Material mat) {
                    return client.getTextureAtlas(mat.atlasLocation()).apply(mat.texture());
                }

                @Override
                public TextureAtlasSprite reportMissingReference(String name) {
                    return client.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                            .apply(MissingTextureAtlasSprite.getLocation());
                }
            };
            ModelBaker baker = new ModelBaker() {
                @Override
                public BakedModel bake(ResourceLocation key, ModelState state) {
                    return client.getModelManager().getMissingModel();
                }

                @Override
                public SpriteGetter sprites() {
                    return sprites;
                }

                @Override
                public ModelDebugName rootName() {
                    return debugName;
                }
            };
            return model.bake(slots, baker, BlockModelRotation.X0_Y0, true, false, ItemTransforms.NO_TRANSFORMS);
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
