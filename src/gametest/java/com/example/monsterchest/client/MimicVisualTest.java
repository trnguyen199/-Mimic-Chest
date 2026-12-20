package com.example.monsterchest.client;

import com.example.monsterchest.MonsterChestBlock;
import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.MonsterChestMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Isolated, self-closing client smoke test. Never included in the release JAR. */
public class MimicVisualTest implements ClientModInitializer {
    private boolean started;
    private boolean prepared;
    private boolean sawBite;
    private boolean sawTongue;
    private int ticks;
    private int lastCapturedTick = -1;
    private volatile int mimicId = -1;

    @Override
    public void onInitializeClient() {
        if (System.getProperty("monster_chest.visual_test") == null) {
            return;
        }
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        WorldRenderEvents.END.register(context -> capture(MinecraftClient.getInstance()));
    }

    private void tick(MinecraftClient client) {
        if (!started && client.isFinishedLoading() && client.getOverlay() == null) {
            for (var id : MonsterChestRenderer.MODELS) {
                var model = client.getBakedModelManager().getModel(id);
                if (model == client.getBakedModelManager().getMissingModel()
                        || model.getQuads(null, null, Random.create()).isEmpty()) {
                    throw new IllegalStateException("Missing mimic part: " + id);
                }
            }
            started = true;
            client.options.pauseOnLostFocus = false;
            client.options.hudHidden = true;
            client.options.getViewDistance().setValue(2);
            client.options.getMaxFps().setValue(60);
            client.options.getFov().setValue(55);
            client.createIntegratedServerLoader().createAndStart(
                    "mimic-visual-" + System.currentTimeMillis(),
                    new LevelInfo("Mimic Visual Test", GameMode.CREATIVE, false, Difficulty.NORMAL,
                            true, new GameRules(), DataConfiguration.SAFE_MODE),
                    new GeneratorOptions(1, false, false),
                    registries -> registries.get(RegistryKeys.WORLD_PRESET).get(WorldPresets.FLAT)
                            .createDimensionsRegistryHolder(), new TitleScreen());
        }
        if (!started || client.world == null || client.player == null || client.getServer() == null) {
            return;
        }
        if (!prepared) {
            prepared = true;
            client.setScreen(null);
            client.getServer().execute(() -> prepare(client.getServer()));
        }
        ++ticks;
        if (ticks == 100) {
            client.getServer().execute(() -> awaken(client.getServer()));
        }
        if (ticks >= 130 && ticks <= 190 && ticks % 20 == 10) {
            client.getServer().execute(() -> {
                var entity = client.getServer().getOverworld().getEntityById(mimicId);
                if (entity != null) {
                    entity.getWorld().sendEntityStatus(entity, (byte) 100);
                }
            });
        }
        if (ticks == 195) {
            client.getServer().execute(() -> {
                var entity = client.getServer().getOverworld().getEntityById(mimicId);
                if (entity != null) {
                    entity.getWorld().sendEntityStatus(entity, (byte) 101);
                }
            });
        }
        if (ticks == 210) {
            client.getServer().execute(() -> {
                var entity = client.getServer().getOverworld().getEntityById(mimicId);
                if (entity != null) {
                    entity.getWorld().sendEntityStatus(entity, (byte) 102);
                }
            });
        }
        if (client.world.getEntityById(mimicId) instanceof MonsterChestEntity mimic) {
            if (mimic.getBiteProgress(0) > 0.5) {
                sawBite = true;
            }
            if (mimic.getTongueProgress(0) > 0.5) {
                sawTongue = true;
            }
        }
        if (ticks > 225) {
            if (!sawBite || !sawTongue) {
                throw new IllegalStateException("Bite or tongue animation was not synchronized to the client");
            }
            System.out.println("MIMIC VISUAL TEST PASSED: all eight models loaded, block awakened, bite and tongue synchronized.");
            client.scheduleStop();
        }
    }

    private void prepare(IntegratedServer server) {
        ServerWorld world = server.getOverworld();
        world.setTimeOfDay(6000);
        world.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false, server);
        world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
        world.setWeather(0, 100000, false, false);
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                world.setBlockState(new BlockPos(x, 63, z), Blocks.SMOOTH_STONE.getDefaultState());
            }
        }
        var chest = MonsterChestMod.MONSTER_CHEST.getDefaultState().with(MonsterChestBlock.FACING, Direction.NORTH);
        world.setBlockState(new BlockPos(-1, 64, 0), chest);
        world.setBlockState(new BlockPos(1, 64, 0), chest);
        if (!"Chest".equals(MonsterChestMod.MONSTER_CHEST.getName().getString())) {
            throw new IllegalStateException("Expected disguised block name 'Chest', got: "
                    + MonsterChestMod.MONSTER_CHEST.getName().getString());
        }
        ServerPlayerEntity player = server.getPlayerManager().getPlayerList().getFirst();
        player.getInventory().setStack(0, new net.minecraft.item.ItemStack(MonsterChestMod.MIMIC_FANG));
        player.getInventory().setStack(1, new net.minecraft.item.ItemStack(MonsterChestMod.MIMIC_SHIELD));
        player.getInventory().setStack(2, new net.minecraft.item.ItemStack(MonsterChestMod.MIMIC_CHARM));
        player.changeGameMode(GameMode.SPECTATOR);
        player.teleport(world, 3.8, 65, -5.8, 29.5f, 16);
    }

    private void awaken(IntegratedServer server) {
        ServerWorld world = server.getOverworld();
        BlockPos pos = new BlockPos(1, 64, 0);
        ServerPlayerEntity player = server.getPlayerManager().getPlayerList().getFirst();
        world.getBlockState(pos).onUse(world, player,
                new BlockHitResult(Vec3d.ofCenter(pos), Direction.NORTH, pos, false));
        for (var entity : world.getEntitiesByClass(MonsterChestEntity.class,
                new net.minecraft.util.math.Box(pos).expand(2), entity -> true)) {
            entity.setAiDisabled(true);
            mimicId = entity.getId();
        }
    }

    private void capture(MinecraftClient client) {
        if (!prepared || client.world == null || ticks == lastCapturedTick) {
            return;
        }
        String name;
        if (ticks == 80) {
            name = "before.png";
        } else if (ticks == 123) {
            name = "after.png";
        } else if (ticks >= 130 && ticks <= 190 && ticks % 2 == 0) {
            name = "frame-" + ticks + ".png";
        } else if (ticks == 200) {
            name = "tongue.png";
        } else if (ticks == 214) {
            name = "lunge.png";
        } else if (ticks == 220) {
            client.options.hudHidden = false;
            name = "v120_items.png";
        } else {
            return;
        }
        lastCapturedTick = ticks;
        Path output = client.runDirectory.toPath().resolve("captures").resolve(name);
        try {
            Files.createDirectories(output.getParent());
            try (NativeImage image = ScreenshotRecorder.takeScreenshot(client.getFramebuffer())) {
                image.writeTo(output);
            }
        } catch (IOException e) {
            throw new RuntimeException("Could not save visual test frame", e);
        }
    }
}
