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

package io.bootique.help.bindings;

import io.bootique.cli.Cli;
import io.bootique.command.CommandOutcome;
import io.bootique.command.CommandWithMetadata;
import io.bootique.log.BootLogger;
import io.bootique.meta.application.CommandMetadata;
import io.bootique.meta.application.OptionMetadata;
import jakarta.inject.Provider;

/**
 * A command that prints all DI container bindings and their provenance (module, scope, overrides, source). Useful for
 * diagnosing which module contributed a service and whether it was overridden, and for AI agents that can consume the
 * same data as JSON via the {@code --json} flag.
 *
 * @since 4.0
 */
public class DiBindingsCommand extends CommandWithMetadata {

    private final BootLogger bootLogger;
    private final Provider<BindingsHelpGenerator> generatorProvider;

    public DiBindingsCommand(BootLogger bootLogger, Provider<BindingsHelpGenerator> generatorProvider) {
        super(CommandMetadata
                .builder(DiBindingsCommand.class)
                .description("Prints all DI container bindings and their provenance (module, scope, overrides, source). "
                        + "Use --json for machine-readable output.")
                .addOption(OptionMetadata
                        .builder("json")
                        .description("Render the report as JSON instead of human-readable text.")
                        .build())
                .skipEagerInit()
                .build());

        this.bootLogger = bootLogger;
        this.generatorProvider = generatorProvider;
    }

    @Override
    public CommandOutcome run(Cli cli) {
        boolean json = cli.hasOption("json");

        StringBuilder out = new StringBuilder();
        generatorProvider.get().append(out, json);
        bootLogger.stdout(out.toString());
        return CommandOutcome.succeeded();
    }
}
