package com.example.monsterchest;

import com.example.monsterchest.client.MonsterChestClientCommon;
import net.fabricmc.api.ClientModInitializer;

public class MonsterChestFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MonsterChestClientCommon.init();
    }
}
