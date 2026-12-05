package com.example.monsterchest;

import com.example.monsterchest.platform.NeoForgePlatformHelper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(Constants.MOD_ID)
public class MonsterChestNeoForge {
    public MonsterChestNeoForge(IEventBus modEventBus) {
        MonsterChestCommon.init();
        NeoForgePlatformHelper.registerAll(modEventBus);
    }
}
