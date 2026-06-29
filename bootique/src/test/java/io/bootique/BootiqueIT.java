/*
 * Licensed to ObjectStyle LLC under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ObjectStyle LLC licenses
 * this file to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package io.bootique;

import io.bootique.annotation.Args;
import io.bootique.cli.Cli;
import io.bootique.command.Command;
import io.bootique.command.CommandOutcome;
import io.bootique.di.Binder;
import io.bootique.di.Injector;
import io.bootique.di.Key;
import io.bootique.it.ItestModule2;
import io.bootique.log.BootLogger;
import io.bootique.log.DefaultBootLogger;
import io.bootique.meta.application.CommandMetadata;
import io.bootique.shutdown.DefaultShutdownManager;
import io.bootique.shutdown.ShutdownManager;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.*;

public class BootiqueIT {

    static final BootLogger logger = new DefaultBootLogger(true);
    static final ShutdownManager shutdownManager = new DefaultShutdownManager(Duration.ofSeconds(1), logger);
    static final String[] args = new String[]{"a", "b", "c"};

    @Test
    public void exec() {
        CommandOutcome outcome = Bootique.app(args).exec();
        assertTrue(outcome.isSuccess());
    }

    @Test
    public void exec_Failure() {
        CommandOutcome outcome = Bootique.app("-a").module(b ->
                BQCoreModule.extend(b).addCommand(new Command() {
                    @Override
                    public CommandOutcome run(Cli cli) {
                        return CommandOutcome.failed(-1, "it failed");
                    }

                    @Override
                    public CommandMetadata getMetadata() {
                        return CommandMetadata.builder("acommand").build();
                    }
                })
        ).exec();

        assertFalse(outcome.isSuccess());
        assertEquals(-1, outcome.getExitCode());
        assertEquals("it failed", outcome.getMessage());
    }

    @Test
    public void exec_Exception() {
        CommandOutcome outcome = Bootique.app("-a").module(b ->
                BQCoreModule.extend(b).addCommand(new Command() {
                    @Override
                    public CommandOutcome run(Cli cli) {
                        throw new RuntimeException("test exception");
                    }

                    @Override
                    public CommandMetadata getMetadata() {
                        return CommandMetadata.builder("acommand").build();
                    }
                })
        ).exec();

        assertFalse(outcome.isSuccess());
        assertEquals(1, outcome.getExitCode());
        assertNotNull(outcome.getException());
        assertEquals("test exception", outcome.getException().getMessage());
    }

    @Test
    public void autoLoadedModules() {
        List<BQModule> autoLoaded = Bootique.app(args).autoLoadedModules();

        assertEquals(1, autoLoaded.size());
        autoLoaded.forEach(m -> assertTrue(m instanceof ItestModule2));
    }

    @Test
    public void createInjector() {
        Injector i = Bootique.app(args).createInjector(shutdownManager, logger);

        String[] args = i.getInstance(Key.get(String[].class, Args.class));
        assertSame(this.args, args);
    }

    @Test
    public void createRuntime_HelpConfig_SkipsEagerSingletons() {
        assertHelpConfigSkipsEagerSingletons("--help-config");
    }

    @Test
    public void createRuntime_HelpConfigShort_SkipsEagerSingletons() {
        assertHelpConfigSkipsEagerSingletons("-H");
    }

    @Test
    public void createRuntime_HelpConfigWithValue_SkipsEagerSingletons() {
        assertHelpConfigSkipsEagerSingletons("--help-config=doesnotexist");
        assertHelpConfigSkipsEagerSingletons("-Hdoesnotexist");
    }

    private static void assertHelpConfigSkipsEagerSingletons(String arg) {
        EagerService.reset();

        CommandOutcome outcome = Bootique.app(arg)
                .bootLogger(capturingLogger())
                .module(new EagerModule())
                .createRuntime()
                .run();

        assertTrue(outcome.isSuccess());
        assertEquals(0, EagerService.created());
    }

    @Test
    public void createRuntime_DiBindings_SkipsEagerSingletons() {
        EagerService.reset();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        CommandOutcome outcome = Bootique.app("--di-bindings")
                .bootLogger(new DefaultBootLogger(true, new PrintStream(out), System.err))
                .module(new EagerModule())
                .createRuntime()
                .run();

        assertTrue(outcome.isSuccess());
        assertEquals(0, EagerService.created());
        assertTrue(out.toString().contains(EagerService.class.getName()), out.toString());
        assertTrue(out.toString().contains("singleton, eager"), out.toString());
    }

    @Test
    public void createRuntime_OtherCommand_InitializesEagerSingletons() {
        EagerService.reset();

        Bootique.app("--run")
                .bootLogger(capturingLogger())
                .module(new EagerModule())
                .module(b -> BQCoreModule.extend(b).addCommand(new RunCommand()))
                .createRuntime();

        assertEquals(1, EagerService.created());
    }

    @Test
    public void createRuntime_NoArgs_SkipsEagerSingletons() {
        EagerService.reset();

        CommandOutcome outcome = Bootique.app()
                .bootLogger(capturingLogger())
                .module(new EagerModule())
                .createRuntime()
                .run();

        // no command on the CLI falls back to the (skip-eager) help command
        assertTrue(outcome.isSuccess());
        assertEquals(0, EagerService.created());
    }

    @Test
    public void createRuntime_Help_SkipsEagerSingletons() {
        EagerService.reset();

        CommandOutcome outcome = Bootique.app("--help")
                .bootLogger(capturingLogger())
                .module(new EagerModule())
                .createRuntime()
                .run();

        assertTrue(outcome.isSuccess());
        assertEquals(0, EagerService.created());
    }

    @Test
    public void app_Collection() {
        Injector i = Bootique.app(asList(args)).createInjector(shutdownManager, logger);

        String[] args = i.getInstance(Key.get(String[].class, Args.class));
        assertArrayEquals(this.args, args);
    }

    private static BootLogger capturingLogger() {
        return new DefaultBootLogger(true, new PrintStream(new ByteArrayOutputStream()), System.err);
    }

    static class EagerModule implements BQModule {

        @Override
        public void configure(Binder binder) {
            binder.bind(EagerService.class).to(EagerService.class).initOnStartup();
        }
    }

    static class EagerService {

        private static final AtomicInteger created = new AtomicInteger();

        EagerService() {
            created.incrementAndGet();
        }

        static void reset() {
            created.set(0);
        }

        static int created() {
            return created.get();
        }
    }

    static class RunCommand implements Command {

        @Override
        public CommandOutcome run(Cli cli) {
            return CommandOutcome.succeeded();
        }

        @Override
        public CommandMetadata getMetadata() {
            return CommandMetadata.builder("run").build();
        }
    }
}
