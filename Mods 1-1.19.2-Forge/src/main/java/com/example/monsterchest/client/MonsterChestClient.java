package com.example.monsterchest.client;

import com.example.monsterchest.MonsterChestMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MonsterChestMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class MonsterChestClient {
    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        MonsterChestRenderer.MODELS.forEach(event::register);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MonsterChestMod.MIMIC.get(), MonsterChestRenderer::new);
    }
}
