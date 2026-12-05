package com.example.monsterchest.client;

import com.example.monsterchest.MonsterChestMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = MonsterChestMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class MonsterChestClient {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        RenderingRegistry.registerEntityRenderingHandler(MonsterChestMod.MIMIC.get(), MonsterChestRenderer::new);
    }

    @SubscribeEvent
    public static void onModelRegister(ModelRegistryEvent event) {
        MonsterChestRenderer.MODELS.forEach(ModelLoader::addSpecialModel);
    }
}
