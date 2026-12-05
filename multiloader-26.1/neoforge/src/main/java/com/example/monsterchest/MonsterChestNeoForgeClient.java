package com.example.monsterchest;

import com.example.monsterchest.client.MonsterChestClientCommon;
import com.example.monsterchest.platform.NeoForgeClientPlatformHelper;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public final class MonsterChestNeoForgeClient {
    static {
        MonsterChestClientCommon.init();
    }

    private MonsterChestNeoForgeClient() {}

    @SubscribeEvent
    public static void onRegisterStandalone(ModelEvent.RegisterStandalone event) {
        NeoForgeClientPlatformHelper.registerModels(event);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        NeoForgeClientPlatformHelper.registerRenderers(event);
    }
}
