package com.example.monsterchest.client;

import com.example.monsterchest.MonsterChestMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class MonsterChestClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModelLoadingPlugin.register(context -> context.addModels(MonsterChestRenderer.MODELS));
        EntityRendererRegistry.register(MonsterChestMod.MIMIC, MonsterChestRenderer::new);
    }
}
