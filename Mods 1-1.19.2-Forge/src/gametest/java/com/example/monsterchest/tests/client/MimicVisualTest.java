package com.example.monsterchest.tests.client;

import com.example.monsterchest.MonsterChestBlock;
import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.MonsterChestMod;
import com.example.monsterchest.client.MonsterChestRenderer;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Isolated, self-closing client smoke test. Never included in the release JAR. */
public class MimicVisualTest {
    private boolean started;
    private boolean prepared;
    private boolean sawBite;
    private int ticks;
    private int lastCapturedTick = -1;
    private volatile int mimicId = -1;
    private volatile Throwable serverFailure;

    public void initialize() {
        if (System.getProperty("monster_chest.visual_test") == null) {
            return;
        }
        MinecraftForge.EVENT_BUS.addListener(this::clientTick);
        MinecraftForge.EVENT_BUS.addListener(this::renderLevel);
    }

    private void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) tick(Minecraft.getInstance());
    }

    private void renderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER) capture(Minecraft.getInstance());
    }

    private void tick(Minecraft client) {
        if (serverFailure != null) throw new IllegalStateException("Integrated-server verification failed", serverFailure);
        if (!started && client.getOverlay() == null && client.screen instanceof TitleScreen) {
            for (var id : MonsterChestRenderer.MODELS) {
                var model = client.getModelManager().getModel(id);
                if (model == null || model == client.getModelManager().getMissingModel()
                        || model.getQuads(null, null, RandomSource.create()).isEmpty()) {
                    throw new IllegalStateException("Missing mimic part: " + id);
                }
                for (var quad : model.getQuads(null, null, RandomSource.create())) {
                    if (quad.getSprite().getName().getPath().equals("missingno")) {
                        throw new IllegalStateException("Missing texture on mimic part: " + id);
                    }
                }
            }
            started = true;
            client.options.pauseOnLostFocus = false;
            client.options.hideGui = true;
            client.options.renderDistance().set(2);
            client.options.framerateLimit().set(60);
            client.options.fov().set(55);
            var registries = RegistryAccess.builtinCopy();
            client.createWorldOpenFlows().createFreshLevel(
                    "mimic-visual-" + System.currentTimeMillis(),
                    new LevelSettings("Mimic Visual Test", GameType.CREATIVE, false, Difficulty.NORMAL,
                            true, new GameRules(), DataPackConfig.DEFAULT),
                    registries,
                    registries.registryOrThrow(Registry.WORLD_PRESET_REGISTRY).get(WorldPresets.FLAT)
                            .createWorldGenSettings(1, false, false));
        }
        if (!started || client.level == null || client.player == null || client.getSingleplayerServer() == null) {
            return;
        }
        if (!prepared) {
            prepared = true;
            client.setScreen(null);
            onServer(client.getSingleplayerServer(), () -> prepare(client.getSingleplayerServer()));
        }
        ++ticks;
        if (ticks == 100) {
            onServer(client.getSingleplayerServer(), () -> awaken(client.getSingleplayerServer()));
        }
        if (ticks >= 130 && ticks <= 190 && ticks % 20 == 10) {
            onServer(client.getSingleplayerServer(), () -> {
                var entity = client.getSingleplayerServer().overworld().getEntity(mimicId);
                if (entity != null) {
                    entity.getCommandSenderWorld().broadcastEntityEvent(entity, (byte) 100);
                }
            });
        }
        if (client.level.getEntity(mimicId) instanceof MonsterChestEntity mimic
                && mimic.getBiteProgress(0) > 0.5) {
            sawBite = true;
        }
        if (ticks > 205) {
            if (!sawBite) {
                throw new IllegalStateException("Bite animation was not synchronized to the client");
            }
            System.out.println("MIMIC VISUAL TEST PASSED: all eight models loaded, block awakened, bite synchronized.");
            client.stop();
        }
    }

    private void onServer(IntegratedServer server, Runnable task) {
        server.execute(() -> {
            try {
                task.run();
            } catch (Throwable failure) {
                serverFailure = failure;
            }
        });
    }

    private void prepare(IntegratedServer server) {
        ServerLevel world = server.overworld();
        world.setDayTime(6000);
        world.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        world.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        world.setWeatherParameters(0, 100000, false, false);
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                world.setBlockAndUpdate(new BlockPos(x, 63, z), Blocks.SMOOTH_STONE.defaultBlockState());
            }
        }
        var chest = MonsterChestMod.MONSTER_CHEST.get().defaultBlockState().setValue(MonsterChestBlock.FACING, Direction.NORTH);
        world.setBlockAndUpdate(new BlockPos(-1, 64, 0), chest);
        world.setBlockAndUpdate(new BlockPos(1, 64, 0), chest);
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        var commands = server.getCommands();
        var source = player.createCommandSourceStack().withPermission(4);
        if (commands.performPrefixedCommand(source, "give @s monster_chest:monster_chest") != 1
                || player.getInventory().countItem(MonsterChestMod.MONSTER_CHEST_ITEM.get()) != 1) {
            throw new IllegalStateException("Original /give command failed");
        }
        if (commands.performPrefixedCommand(source, "summon monster_chest:mimic 6 64 6 {NoAI:1b}") != 1) {
            throw new IllegalStateException("Original /summon command failed");
        }
        var summoned = world.getEntitiesOfClass(MonsterChestEntity.class,
                new net.minecraft.world.phys.AABB(5, 63, 5, 7, 67, 7), entity -> true);
        if (summoned.size() != 1) {
            throw new IllegalStateException("/summon did not create the original mimic entity");
        }
        summoned.forEach(MonsterChestEntity::discard);
        System.out.println("MIMIC COMMAND TESTS PASSED: /give and /summon retain their original IDs.");
        player.setGameMode(GameType.SPECTATOR);
        player.teleportTo(world, 3.8, 65, -5.8, 29.5f, 16);
    }

    private void awaken(IntegratedServer server) {
        ServerLevel world = server.overworld();
        BlockPos pos = new BlockPos(1, 64, 0);
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        world.getBlockState(pos).use(world, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        for (var entity : world.getEntitiesOfClass(MonsterChestEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(2), entity -> true)) {
            entity.setNoAi(true);
            mimicId = entity.getId();
        }
    }

    private void capture(Minecraft client) {
        if (!prepared || client.level == null || ticks == lastCapturedTick) {
            return;
        }
        String name;
        if (ticks == 80) {
            name = "before.png";
        } else if (ticks == 123) {
            name = "after.png";
        } else if (ticks >= 130 && ticks <= 190 && ticks % 2 == 0) {
            name = "frame-" + ticks + ".png";
        } else {
            return;
        }
        lastCapturedTick = ticks;
        Path output = client.gameDirectory.toPath().resolve("captures").resolve(name);
        try {
            Files.createDirectories(output.getParent());
            try (NativeImage image = Screenshot.takeScreenshot(client.getMainRenderTarget())) {
                image.writeToFile(output);
            }
        } catch (IOException e) {
            throw new RuntimeException("Could not save visual test frame", e);
        }
    }
}
