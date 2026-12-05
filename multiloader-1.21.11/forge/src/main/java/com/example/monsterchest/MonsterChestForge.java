package com.example.monsterchest;

import com.example.monsterchest.client.MonsterChestClientCommon;
import com.example.monsterchest.platform.ForgePlatformHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(Constants.MOD_ID)
public class MonsterChestForge {
    public MonsterChestForge(FMLJavaModLoadingContext context) {
        BusGroup modBusGroup = context.getModBusGroup();
        MonsterChestCommon.init();
        ForgePlatformHelper.registerAll(modBusGroup);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            MonsterChestClientCommon.init();
        }
    }
}
