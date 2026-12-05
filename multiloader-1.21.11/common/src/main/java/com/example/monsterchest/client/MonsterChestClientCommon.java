package com.example.monsterchest.client;

import com.example.monsterchest.MonsterChestCommon;

public class MonsterChestClientCommon {
    public static void init() {
        ClientServices.CLIENT.registerExtraModels(MonsterChestRenderer.MODELS);
        ClientServices.CLIENT.registerEntityRenderer(MonsterChestCommon.MIMIC, MonsterChestRenderer::new);
    }
}
