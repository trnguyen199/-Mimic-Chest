package com.example.monsterchest;

import com.example.monsterchest.platform.ForgeClientPlatformHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Constants.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MonsterChestForgeClient {
    private MonsterChestForgeClient() {}

    @SubscribeEvent
    public static void onBakingCompleted(ModelEvent.BakingCompleted event) {
        ForgeClientPlatformHelper.clearModelCache();
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        ForgeClientPlatformHelper.registerRenderers(event);
    }
}
