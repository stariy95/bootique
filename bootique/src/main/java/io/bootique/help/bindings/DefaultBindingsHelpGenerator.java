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

import com.fasterxml.jackson.databind.ObjectWriter;
import io.bootique.di.Injector;
import io.bootique.help.ConsoleAppender;
import io.bootique.jackson.JacksonService;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Default {@link BindingsHelpGenerator} that extracts a deterministically sorted list of bindings from the runtime
 * {@link Injector} and renders it as text or JSON.
 *
 * @since 4.0
 */
public class DefaultBindingsHelpGenerator implements BindingsHelpGenerator {

    static final int DEFAULT_OFFSET = 6;
    static final String FRAMEWORK_GROUP = "(framework / dynamic)";

    private final Injector injector;
    private final JacksonService jacksonService;
    private final int lineWidth;

    public DefaultBindingsHelpGenerator(Injector injector, JacksonService jacksonService, int lineWidth) {
        this.injector = injector;
        this.jacksonService = jacksonService;
        this.lineWidth = lineWidth;
    }

    @Override
    public void append(Appendable out, boolean json) {
        List<BindingInfo> bindings = collectBindings();

        if (json) {
            appendJson(out, bindings);
        } else {
            appendText(out, bindings);
        }
    }

    /**
     * Builds a deterministically sorted list of all bindings in the injector. Package-private so it can be unit-tested.
     */
    List<BindingInfo> collectBindings() {
        return injector.getKeys()
                .stream()
                .map(key -> BindingInfo.of(key, injector.getBindingMetadata(key)))
                .sorted(Comparator
                        .comparing(BindingInfo::module, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(BindingInfo::type)
                        .thenComparing(BindingInfo::qualifier, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    protected void appendText(Appendable out, List<BindingInfo> bindings) {

        ConsoleAppender appender = new ConsoleAppender(out, lineWidth);

        appender.println("BINDINGS");

        ConsoleAppender bindingAppender = appender.withOffset(DEFAULT_OFFSET);
        ConsoleAppender attributeAppender = bindingAppender.withOffset(DEFAULT_OFFSET);

        // marker that is never equal to a real (possibly null) module name, so the first group always prints a header
        Object lastModule = NO_MODULE;

        for (BindingInfo b : bindings) {

            String module = b.module();
            boolean sameModule = lastModule != NO_MODULE && Objects.equals(lastModule, module);
            if (!sameModule) {
                appender.println();
                appender.println(module != null ? module : FRAMEWORK_GROUP);
                lastModule = module;
            }

            String typeLine = b.qualifier() != null ? b.type() + " " + b.qualifier() : b.type();
            bindingAppender.foldPrintln(typeLine);

            attributeAppender.println("scope: " + scope(b));

            if (b.optional()) {
                attributeAppender.println("optional");
            }
            if (b.decorated()) {
                attributeAppender.println("decorated");
            }
            if (b.overridden()) {
                attributeAppender.foldPrintln("overridden by " + b.overriddenBy());
            }
            if (b.source() != null) {
                attributeAppender.foldPrintln("source: " + b.source());
            }
        }
    }

    private static String scope(BindingInfo b) {
        if (b.eager()) {
            return "singleton, eager";
        }
        return b.singleton() ? "singleton" : "prototype";
    }

    protected void appendJson(Appendable out, List<BindingInfo> bindings) {
        ObjectWriter writer = jacksonService.newObjectMapper().writerWithDefaultPrettyPrinter();
        BindingsReport report = new BindingsReport(bindings, bindings.size());
        try {
            out.append(writer.writeValueAsString(report));
            out.append(System.lineSeparator());
        } catch (IOException e) {
            throw new RuntimeException("Error rendering DI bindings as JSON", e);
        }
    }

    // sentinel used as the initial "previous module" value so that even a null module group prints its header
    private static final Object NO_MODULE = new Object();

    record BindingsReport(List<BindingInfo> bindings, int count) {
    }
}
