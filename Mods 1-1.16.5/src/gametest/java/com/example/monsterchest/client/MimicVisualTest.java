package com.example.monsterchest.client;

import com.example.monsterchest.MonsterChestBlock;
import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.MonsterChestMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.fabricmc.fabric.api.client.model.BakedModelManagerHelper;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotUtils;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.registry.DynamicRegistryManager;
import net.minecraft.resource.DataPackSettings;
import net.minecraft.util.Hand;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import java.util.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;

import net.minecraft.world.level.LevelInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Isolated, self-closing client smoke test. Never included in the release JAR. */
public class MimicVisualTest implements ClientModInitializer {
    private boolean started;
    private boolean prepared;
    private boolean sawBite;
    private int ticks;
    private int lastCapturedTick = -1;
    private boolean capturedBefore;
    private boolean capturedAfter;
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
        if (!started && client.getOverlay() == null && client.currentScreen instanceof TitleScreen) {
            for (net.minecraft.util.Identifier id : MonsterChestRenderer.MODELS) {
                net.minecraft.client.render.model.BakedModel model = BakedModelManagerHelper.getModel(client.getBakedModelManager(), id);
                if (model == null || model == client.getBakedModelManager().getMissingModel()
                        || model.getQuads(null, null, new Random()).isEmpty()) {
                    throw new IllegalStateException("Missing mimic part: " + id);
                }
                for (net.minecraft.client.render.model.BakedQuad quad : model.getQuads(null, null, new Random())) {
                    if (client.getSpriteAtlas(net.minecraft.client.texture.SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE).apply(new net.minecraft.util.Identifier("monster_chest", "block/monster_chest")).getId().getPath().equals("missingno")) {
                        throw new IllegalStateException("Missing texture on mimic part: " + id);
                    }
                }
            }
            started = true;
            client.options.pauseOnLostFocus = false;
            client.options.hudHidden = true;
            client.options.viewDistance = 2;
            client.options.maxFps = 60;
            client.options.fov = 55;
            DynamicRegistryManager.Impl registries = DynamicRegistryManager.create();
            java.util.Properties settings = new java.util.Properties();
            settings.setProperty("level-type", "flat");
            settings.setProperty("level-seed", "1");
            settings.setProperty("generate-structures", "false");
            client.createWorld(
                    "mimic-visual-" + System.currentTimeMillis(),
                    new LevelInfo("Mimic Visual Test", GameMode.CREATIVE, false, Difficulty.NORMAL,
                            true, new GameRules(), DataPackSettings.SAFE_MODE),
                    registries,
                    GeneratorOptions.fromProperties(registries, settings));
        }
        if (!started || client.world == null || client.player == null || client.getServer() == null) {
            return;
        }
        if (!prepared) {
            prepared = true;
            client.openScreen(null);
            client.getServer().execute(() -> prepare(client.getServer()));
        }
        ++ticks;
        if (ticks == 100) {
            client.getServer().execute(() -> awaken(client.getServer()));
        }
        if (ticks >= 130 && ticks <= 190 && ticks % 20 == 10) {
            client.getServer().execute(() -> {
                net.minecraft.entity.Entity entity = client.getServer().getOverworld().getEntityById(mimicId);
                if (entity != null) {
                    entity.getEntityWorld().sendEntityStatus(entity, (byte) 100);
                }
            });
        }
        if (client.world.getEntityById(mimicId) instanceof MonsterChestEntity
                && ((MonsterChestEntity) client.world.getEntityById(mimicId)).getBiteProgress(0) > 0.5) {
            sawBite = true;
        }
        if (ticks > 205) {
            if (!sawBite) {
                throw new IllegalStateException("Bite animation was not synchronized to the client");
            }
            System.out.println("MIMIC VISUAL TEST PASSED: all eight models loaded, block awakened, bite synchronized.");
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
        net.minecraft.block.BlockState chest = MonsterChestMod.MONSTER_CHEST.getDefaultState().with(MonsterChestBlock.FACING, Direction.NORTH);
        world.setBlockState(new BlockPos(-1, 64, 0), chest);
        world.setBlockState(new BlockPos(1, 64, 0), chest);
        ServerPlayerEntity player = server.getPlayerManager().getPlayerList().get(0);
        net.minecraft.server.command.CommandManager commands = server.getCommandManager();
        net.minecraft.server.command.ServerCommandSource source = player.getCommandSource().withLevel(4);
        if (commands.execute(source, "give @s monster_chest:monster_chest") != 1
                || player.inventory.count(MonsterChestMod.MONSTER_CHEST_ITEM) != 1) {
            throw new IllegalStateException("Original /give command failed");
        }
        if (commands.execute(source, "summon monster_chest:mimic 6 64 6 {NoAI:1b}") != 1) {
            throw new IllegalStateException("Original /summon command failed");
        }
        java.util.List<MonsterChestEntity> summoned = world.getEntitiesByClass(MonsterChestEntity.class,
                new net.minecraft.util.math.Box(5, 63, 5, 7, 67, 7), entity -> true);
        if (summoned.size() != 1) {
            throw new IllegalStateException("/summon did not create the original mimic entity");
        }
        summoned.forEach(MonsterChestEntity::remove);
        System.out.println("MIMIC COMMAND TESTS PASSED: /give and /summon retain their original IDs.");
        player.setGameMode(GameMode.SPECTATOR);
        player.teleport(world, 3.8, 65, -5.8, 29.5f, 16);
    }

    private void awaken(IntegratedServer server) {
        ServerWorld world = server.getOverworld();
        BlockPos pos = new BlockPos(1, 64, 0);
        ServerPlayerEntity player = server.getPlayerManager().getPlayerList().get(0);
        world.getBlockState(pos).onUse(world, player, Hand.MAIN_HAND,
                new BlockHitResult(Vec3d.ofCenter(pos), Direction.NORTH, pos, false));
        for (MonsterChestEntity entity : world.getEntitiesByClass(MonsterChestEntity.class,
                new net.minecraft.util.math.Box(pos).expand(2), entity -> true)) {
            entity.setAiDisabled(true);
            mimicId = entity.getEntityId();
        }
    }

    private void capture(MinecraftClient client) {
        if (!prepared || client.world == null || ticks == lastCapturedTick) {
            return;
        }
        String name;
        if (!capturedBefore && ticks >= 80 && ticks < 100) {
            name = "before.png";
            capturedBefore = true;
        } else if (!capturedAfter && ticks >= 123 && ticks < 130) {
            name = "after.png";
            capturedAfter = true;
        } else if (ticks >= 130 && ticks <= 190 && ticks % 2 == 0) {
            name = "frame-" + ticks + ".png";
        } else {
            return;
        }
        lastCapturedTick = ticks;
        Path output = client.runDirectory.toPath().resolve("captures").resolve(name);
        try {
            Files.createDirectories(output.getParent());
            try (NativeImage image = ScreenshotUtils.takeScreenshot(client.getWindow().getFramebufferWidth(), client.getWindow().getFramebufferHeight(), client.getFramebuffer())) {
                image.writeFile(output);
            }
        } catch (IOException e) {
            throw new RuntimeException("Could not save visual test frame", e);
        }
    }
}
