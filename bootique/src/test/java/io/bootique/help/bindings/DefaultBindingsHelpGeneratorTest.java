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
import io.bootique.BQModule;
import io.bootique.di.Binder;
import io.bootique.di.DIBootstrap;
import io.bootique.di.Injector;
import io.bootique.jackson.JacksonService;
import jakarta.inject.Singleton;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DefaultBindingsHelpGeneratorTest {

    private static final JacksonService JACKSON = ObjectMapper::new;

    private static Injector injectorWithService() {
        BQModule module = new ServiceModule();
        return DIBootstrap.injectorBuilder(module).build();
    }

    @Test
    public void append_Text() {
        Injector injector = injectorWithService();
        DefaultBindingsHelpGenerator generator = new DefaultBindingsHelpGenerator(injector, JACKSON, 300);

        StringBuilder out = new StringBuilder();
        generator.append(out, false);
        String text = out.toString();

        assertNotNull(text);
        assertTrue(text.contains("BINDINGS"), text);

        // ServiceModule is the contributing module of the Service binding, and the binding is a singleton
        assertTrue(text.contains(ServiceModule.class.getName()), text);
        assertTrue(text.contains(Service.class.getName()), text);
        assertTrue(text.contains("scope: singleton"), text);
    }

    @Test
    public void append_Json() throws IOException {
        Injector injector = injectorWithService();
        DefaultBindingsHelpGenerator generator = new DefaultBindingsHelpGenerator(injector, JACKSON, 300);

        StringBuilder out = new StringBuilder();
        generator.append(out, true);
        String json = out.toString();

        JsonNode root = new ObjectMapper().readTree(json);
        assertTrue(root.has("bindings"));
        assertTrue(root.get("bindings").isArray());
        assertTrue(root.has("count"));
        assertEquals(root.get("bindings").size(), root.get("count").asInt());

        boolean foundService = false;
        for (JsonNode b : root.get("bindings")) {
            if (Service.class.getName().equals(b.get("type").asText())) {
                foundService = true;
                assertTrue(b.get("singleton").asBoolean());
                assertEquals(ServiceModule.class.getName(), b.get("module").asText());
            }
        }
        assertTrue(foundService, "Service binding not found in JSON output");
    }

    public interface Service {
    }

    @Singleton
    public static class ServiceImpl implements Service {
    }

    public static class ServiceModule implements BQModule {
        @Override
        public void configure(Binder binder) {
            binder.bind(Service.class).to(ServiceImpl.class);
        }
    }
}
