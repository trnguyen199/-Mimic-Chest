package com.example.monsterchest.tests;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;

@Mod("monster_chest_tests")
public class MonsterChestTestMod {
    public MonsterChestTestMod() {
        String report = System.getProperty("monster_chest.test_report");
        if (report != null) {
            try {
                net.minecraft.gametest.framework.GlobalTestReporter.replaceWith(
                        new net.minecraft.gametest.framework.JUnitLikeTestReporter(new java.io.File(report)));
            } catch (Exception e) {
                throw new IllegalStateException("Cannot create GameTest report", e);
            }
        }
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> new com.example.monsterchest.tests.client.MimicVisualTest().initialize());
    }
}
