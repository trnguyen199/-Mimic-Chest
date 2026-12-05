package com.example.monsterchest.platform;

import com.example.monsterchest.Constants;
import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.platform.services.IClientPlatformHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.block.model.SimpleModelWrapper;
import net.minecraft.client.renderer.block.model.SingleVariant;
import net.minecraft.client.renderer.block.model.TextureSlots;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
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
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

import java.io.Reader;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class ForgeClientPlatformHelper implements IClientPlatformHelper {
    private static final Map<Identifier, BlockStateModel> MODEL_CACHE = new ConcurrentHashMap<>();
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
        // Baked lazily from ResourceManager so standalone parts work on Forge 1.21.5+.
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
        BlockStateModel model = MODEL_CACHE.computeIfAbsent(id, key -> bakeStandalone(client, key));
        if (model != null) {
            collector.submitBlockModel(matrices,
                    RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS),
                    model, 1f, 1f, 1f, light, overlay, outlineColor);
        }
    }

    @SuppressWarnings("deprecation")
    private static BlockStateModel bakeStandalone(Minecraft client, Identifier id) {
        Identifier fileId = Identifier.fromNamespaceAndPath(
                id.getNamespace(), "models/" + id.getPath() + ".json");
        try (Reader reader = client.getResourceManager().openAsReader(fileId)) {
            BlockModel model = BlockModel.fromStream(reader);
            ModelDebugName debugName = id::toString;
            TextureSlots slots = new TextureSlots.Resolver().addLast(model.textureSlots()).resolve(debugName);
            TextureAtlasSprite missing = client.getAtlasManager()
                    .get(new Material(AtlasIds.BLOCKS, MissingTextureAtlasSprite.getLocation()));
            SpriteGetter sprites = new SpriteGetter() {
                @Override
                public TextureAtlasSprite get(Material mat, ModelDebugName name) {
                    return client.getAtlasManager().get(mat);
                }

                @Override
                public TextureAtlasSprite reportMissingReference(String ref, ModelDebugName name) {
                    return missing;
                }
            };
            ModelBaker.PartCache partCache = Vector3f::new;
            BlockModelPart missingPart = new SimpleModelWrapper(QuadCollection.EMPTY, true, missing);
            ModelBaker baker = new ModelBaker() {
                @Override
                public ResolvedModel getModel(Identifier key) {
                    return null;
                }

                @Override
                public BlockModelPart missingBlockModelPart() {
                    return missingPart;
                }

                @Override
                public SpriteGetter sprites() {
                    return sprites;
                }

                @Override
                public PartCache parts() {
                    return partCache;
                }

                @Override
                public <T> T compute(SharedOperationKey<T> key) {
                    return key.compute(this);
                }
            };
            QuadCollection quads = model.geometry().bake(slots, baker, BlockModelRotation.IDENTITY, debugName);
            TextureAtlasSprite particle = sprites.get(
                    new Material(AtlasIds.BLOCKS, Identifier.withDefaultNamespace("block/oak_planks")),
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
