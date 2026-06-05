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

import io.bootique.di.BindingMetadata;
import io.bootique.di.Key;

import java.util.List;

/**
 * An immutable, serialization-friendly descriptor of a single DI binding, combining a {@link Key} with its
 * {@link BindingMetadata}. Used by {@link BindingsHelpGenerator} to render the {@code di-bindings} report as either
 * text or JSON.
 *
 * @since 4.0
 */
public record BindingInfo(
        String type,
        String rawType,
        String qualifier,
        String module,
        boolean singleton,
        boolean eager,
        boolean optional,
        boolean decorated,
        boolean overridden,
        List<String> overriddenBy,
        String source) {

    /**
     * Builds a {@link BindingInfo} from a binding key and its (possibly null) metadata.
     */
    public static BindingInfo of(Key<?> key, BindingMetadata md) {

        String qualifier = key.getBindingName() != null
                ? "'" + key.getBindingName() + "'"
                : (key.getBindingAnnotation() != null ? "@" + key.getBindingAnnotation().getName() : null);

        // guard against a null metadata: keys come from Injector.getKeys() so it should be non-null, but a dynamic
        // key could race
        if (md == null) {
            return new BindingInfo(
                    key.getType().toString(),
                    key.getType().getRawType().getName(),
                    qualifier,
                    null,
                    false,
                    false,
                    false,
                    false,
                    false,
                    List.of(),
                    null);
        }

        String module = md.getModule() != null ? md.getModule().getName() : null;

        List<String> overriddenBy = md.getOverriddenBy()
                .stream()
                .map(Class::getName)
                .toList();

        return new BindingInfo(
                key.getType().toString(),
                key.getType().getRawType().getName(),
                qualifier,
                module,
                md.isSingleton(),
                md.isEager(),
                md.isOptional(),
                md.isDecorated(),
                md.isOverridden(),
                overriddenBy,
                md.getSource());
    }
}
