package com.example.monsterchest.client;

import com.example.monsterchest.MonsterChestMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.ModelLoadingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class MonsterChestClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModelLoadingRegistry.INSTANCE.registerModelProvider((manager, out) -> MonsterChestRenderer.MODELS.forEach(out));
        EntityRendererRegistry.register(MonsterChestMod.MIMIC, MonsterChestRenderer::new);
    }
}
