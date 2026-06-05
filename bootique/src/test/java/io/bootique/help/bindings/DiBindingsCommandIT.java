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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.bootique.Bootique;
import io.bootique.command.CommandOutcome;
import io.bootique.log.DefaultBootLogger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class DiBindingsCommandIT {

    private ByteArrayOutputStream out;

    @BeforeEach
    public void before() {
        this.out = new ByteArrayOutputStream();
    }

    @Test
    public void run_Text() {

        CommandOutcome outcome = Bootique.app("--di-bindings")
                .bootLogger(new DefaultBootLogger(true, new PrintStream(out), System.err))
                .createRuntime()
                .run();

        assertTrue(outcome.isSuccess());

        String text = out.toString();
        assertTrue(text.contains("BINDINGS"), text);
        assertTrue(text.contains("io.bootique.command.CommandManager"), text);
        assertTrue(text.contains("io.bootique.di.Injector"), text);
        assertTrue(text.contains("scope: singleton"), text);
    }

    @Test
    public void run_Json() throws IOException {

        CommandOutcome outcome = Bootique.app("--di-bindings", "--json")
                .bootLogger(new DefaultBootLogger(true, new PrintStream(out), System.err))
                .createRuntime()
                .run();

        assertTrue(outcome.isSuccess());

        JsonNode root = new ObjectMapper().readTree(out.toString());
        assertTrue(root.has("bindings"), out.toString());
        assertTrue(root.get("bindings").isArray());
        assertTrue(root.has("count"));

        boolean foundCommandManager = false;
        boolean foundInjector = false;
        for (JsonNode b : root.get("bindings")) {
            String type = b.get("type").asText();
            if ("io.bootique.command.CommandManager".equals(type)) {
                foundCommandManager = true;
            }
            if ("io.bootique.di.Injector".equals(type)) {
                foundInjector = true;
            }
        }

        assertTrue(foundCommandManager, "CommandManager binding not found in JSON output");
        assertTrue(foundInjector, "Injector binding not found in JSON output");
    }
}
