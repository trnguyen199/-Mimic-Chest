package com.example.monsterchest;

import com.example.monsterchest.client.MonsterChestClientCommon;
import com.example.monsterchest.platform.NeoForgePlatformHelper;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(Constants.MOD_ID)
public class MonsterChestNeoForge {
    public MonsterChestNeoForge(IEventBus modEventBus) {
        MonsterChestCommon.init();
        NeoForgePlatformHelper.registerAll(modEventBus);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            MonsterChestClientCommon.init();
        }
    }
}
