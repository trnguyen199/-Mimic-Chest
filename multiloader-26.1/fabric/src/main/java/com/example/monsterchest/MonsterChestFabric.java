package com.example.monsterchest;

import net.fabricmc.api.ModInitializer;

public class MonsterChestFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        MonsterChestCommon.init();
    }
}
