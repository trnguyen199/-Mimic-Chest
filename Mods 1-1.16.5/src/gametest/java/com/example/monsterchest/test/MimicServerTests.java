package com.example.monsterchest.test;

import com.example.monsterchest.MonsterChestGameTests;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;

import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamWriter;

/** Runs the port's behavior checks on a dedicated 1.16.5 server; excluded from the release JAR. */
public final class MimicServerTests implements ModInitializer {
    private final List<Case> cases = new ArrayList<>();
    private boolean started;
    private boolean finished;
    private int warmupTicks;
    private boolean invoked;
    private final MonsterChestGameTests tests = new MonsterChestGameTests();

    @Override
    public void onInitialize() {
        if (System.getProperty("monster_chest.server_test") == null) return;
        ServerLifecycleEvents.SERVER_STARTED.register(this::start);
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    private void start(MinecraftServer server) {
        ServerWorld world = server.getOverworld();
        server.setDifficulty(Difficulty.NORMAL, true);
        world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
        world.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false, server);
        world.setTimeOfDay(6000);
        Method[] methods = MonsterChestGameTests.class.getDeclaredMethods();
        Arrays.sort(methods, Comparator.comparing(Method::getName));
        for (Method method : methods) {
            GameTest metadata = method.getAnnotation(GameTest.class);
            if (metadata == null) continue;
            TestContext context = new TestContext(world, new BlockPos(cases.size() * 64, 80, 0), metadata);
            Case test = new Case(method, context);
            cases.add(test);
            try {
                context.prepare();
            } catch (Throwable failure) {
                test.fail(failure instanceof InvocationTargetException ? failure.getCause() : failure);
            }
        }
        started = true;
        System.out.println("MIMIC TEST ARENAS PREPARED: waiting for forced chunks to begin ticking.");
    }

    private void tick(MinecraftServer server) {
        if (!started || finished) return;
        if (!invoked) {
            if (++warmupTicks <= 40) return;
            boolean ready = true;
            for (Case test : cases) if (test.failure == null && !test.context.isReady()) ready = false;
            if (!ready && warmupTicks < 600) return;
            invoked = true;
            for (Case test : cases) {
                if (test.failure != null) continue;
                if (!test.context.isReady()) {
                    test.fail(new AssertionError("Arena did not become entity-ticking during setup"));
                    continue;
                }
                try { test.method.invoke(tests, test.context); }
                catch (Throwable failure) { test.fail(failure instanceof InvocationTargetException ? failure.getCause() : failure); }
            }
            System.out.println("MIMIC INTEGRATION TESTS STARTED: " + cases.size() + ", Java " + System.getProperty("java.version"));
            return;
        }
        boolean allComplete = true;
        for (Case test : cases) {
            if (test.failure == null && !test.context.isCompleted()) {
                try { test.context.advance(); } catch (Throwable failure) { test.fail(failure); }
            }
            if (test.failure == null && !test.context.isCompleted()) allComplete = false;
        }
        if (!allComplete) return;
        finished = true;
        int failures = 0;
        for (Case test : cases) {
            if (test.failure != null) ++failures;
            System.out.println("MIMIC TEST " + (test.failure == null ? "PASS: " : "FAIL: ") + test.name
                    + (test.failure == null ? "" : " -- " + test.failure));
        }
        try { writeReport(failures); } catch (Exception error) { throw new RuntimeException(error); }
        System.out.println("MIMIC INTEGRATION TESTS COMPLETE: " + (cases.size() - failures) + "/" + cases.size()
                + " passed, Java " + System.getProperty("java.version"));
        server.stop(false);
    }

    private void writeReport(int failures) throws Exception {
        Path report = Paths.get(System.getProperty("monster_chest.test_report"));
        Files.createDirectories(report.getParent());
        try (OutputStream output = Files.newOutputStream(report)) {
            XMLStreamWriter xml = XMLOutputFactory.newFactory().createXMLStreamWriter(output, "UTF-8");
            xml.writeStartDocument("UTF-8", "1.0");
            xml.writeStartElement("testsuite");
            xml.writeAttribute("tests", String.valueOf(cases.size()));
            xml.writeAttribute("failures", String.valueOf(failures));
            xml.writeAttribute("java", System.getProperty("java.version"));
            for (Case test : cases) {
                xml.writeStartElement("testcase");
                xml.writeAttribute("name", test.name);
                if (test.failure != null) {
                    xml.writeEmptyElement("failure");
                    xml.writeAttribute("message", test.failure.toString());
                }
                xml.writeEndElement();
            }
            xml.writeEndElement();
            xml.writeEndDocument();
            xml.close();
        }
        String json = "{\"tests\":" + cases.size() + ",\"failures\":" + failures + "}";
        Files.write(report.resolveSibling("integration-results.json"), json.getBytes(StandardCharsets.UTF_8));
    }

    private static final class Case {
        final String name;
        final Method method;
        final TestContext context;
        Throwable failure;
        Case(Method method, TestContext context) { this.name = method.getName(); this.method = method; this.context = context; }
        void fail(Throwable error) { failure = error; error.printStackTrace(); }
    }
}
