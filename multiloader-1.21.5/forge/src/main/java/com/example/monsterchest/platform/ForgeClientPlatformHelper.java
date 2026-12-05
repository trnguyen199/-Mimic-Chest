package com.example.monsterchest.platform;

import com.example.monsterchest.Constants;
import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.platform.services.IClientPlatformHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.block.model.SimpleModelWrapper;
import net.minecraft.client.renderer.block.model.SingleVariant;
import net.minecraft.client.renderer.block.model.TextureSlots;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.QuadCollection;
import net.minecraft.client.resources.model.ResolvedModel;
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
    private static final Map<ResourceLocation, BlockStateModel> MODEL_CACHE = new ConcurrentHashMap<>();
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
        // Baked lazily from ResourceManager so standalone parts work on Forge 1.21.5+.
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
        BlockStateModel model = MODEL_CACHE.computeIfAbsent(id, key -> bakeStandalone(client, key));
        if (model != null) {
            ModelBlockRenderer.renderModel(matrices.last(),
                    consumers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS)),
                    model, 1, 1, 1, light, overlay);
        }
    }

    @SuppressWarnings("deprecation")
    private static BlockStateModel bakeStandalone(Minecraft client, ResourceLocation id) {
        ResourceLocation fileId = ResourceLocation.fromNamespaceAndPath(
                id.getNamespace(), "models/" + id.getPath() + ".json");
        try (Reader reader = client.getResourceManager().openAsReader(fileId)) {
            BlockModel model = BlockModel.fromStream(reader);
            ModelDebugName debugName = id::toString;
            TextureSlots slots = new TextureSlots.Resolver().addLast(model.textureSlots()).resolve(debugName);
            SpriteGetter sprites = new SpriteGetter() {
                @Override
                public TextureAtlasSprite get(Material mat, ModelDebugName name) {
                    return client.getTextureAtlas(mat.atlasLocation()).apply(mat.texture());
                }

                @Override
                public TextureAtlasSprite reportMissingReference(String ref, ModelDebugName name) {
                    return client.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                            .apply(MissingTextureAtlasSprite.getLocation());
                }
            };
            ModelBaker baker = new ModelBaker() {
                @Override
                public ResolvedModel getModel(ResourceLocation key) {
                    return null;
                }

                @Override
                public SpriteGetter sprites() {
                    return sprites;
                }

                @Override
                public <T> T compute(SharedOperationKey<T> key) {
                    return key.compute(this);
                }
            };
            QuadCollection quads = model.geometry().bake(slots, baker, BlockModelRotation.X0_Y0, debugName);
            TextureAtlasSprite particle = sprites.get(
                    new Material(TextureAtlas.LOCATION_BLOCKS, ResourceLocation.withDefaultNamespace("block/oak_planks")),
                    debugName);
            return new SingleVariant(new SimpleModelWrapper(quads, true, particle));
        } catch (Exception e) {
            Constants.LOG.error("Failed to bake standalone model {}", id, e);
            return null;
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
