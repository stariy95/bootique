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

package io.bootique.di;

import io.bootique.BQModule;

import java.util.List;

/**
 * An immutable descriptor of a single DI binding ("service"), exposing its provenance and a few cheap, high-value
 * attributes. Obtained from {@link Injector#getBindingMetadata(Key)}, and combined with {@link Injector#getKeys()}
 * lets tooling enumerate every DI service and explain how it resolved.
 *
 * @since 4.0
 */
public class BindingMetadata {

    private final Key<?> key;
    private final Class<? extends BQModule> module;
    private final List<Class<? extends BQModule>> overriddenBy;
    private final boolean overridden;
    private final boolean singleton;
    private final boolean eager;
    private final boolean optional;
    private final boolean decorated;
    private final String source;

    private BindingMetadata(
            Key<?> key,
            Class<? extends BQModule> module,
            List<Class<? extends BQModule>> overriddenBy,
            boolean overridden,
            boolean singleton,
            boolean eager,
            boolean optional,
            boolean decorated,
            String source) {

        this.key = key;
        this.module = module;
        this.overriddenBy = overriddenBy;
        this.overridden = overridden;
        this.singleton = singleton;
        this.eager = eager;
        this.optional = optional;
        this.decorated = decorated;
        this.source = source;
    }

    public static Builder builder(Key<?> key) {
        return new Builder(key);
    }

    /**
     * @return the binding key this metadata describes.
     */
    public Key<?> getKey() {
        return key;
    }

    /**
     * Returns the module that contributed this binding. May be {@code null} for framework self-bindings (such as the
     * {@link Injector} itself) and for purely dynamic (runtime-resolved) bindings that were never declared by a module.
     * For collection bindings ({@code bindSet}/{@code bindMap}) this is the <em>first</em> contributing module; later
     * contributors are additive and are not tracked here.
     *
     * @return the contributing module, or {@code null} if not attributable to a module.
     */
    public Class<? extends BQModule> getModule() {
        return module;
    }

    /**
     * @return true if a complete binding was replaced by another complete binding.
     */
    public boolean isOverridden() {
        return overridden;
    }

    /**
     * @return an immutable list of overriding modules in order; empty if the binding was not overridden.
     */
    public List<Class<? extends BQModule>> getOverriddenBy() {
        return overriddenBy;
    }

    /**
     * @return true if the binding is in the singleton scope.
     */
    public boolean isSingleton() {
        return singleton;
    }

    /**
     * @return true if the binding was marked for eager (startup) initialization. Implies singleton.
     */
    public boolean isEager() {
        return eager;
    }

    /**
     * @return true if the binding originated from an optional binding ({@code bindOptional(...)}).
     */
    public boolean isOptional() {
        return optional;
    }

    /**
     * @return true if one or more decorators ({@code decorate(...)}) apply to this key.
     */
    public boolean isDecorated() {
        return decorated;
    }

    /**
     * @return a best-effort, human-readable description of the binding's provider (e.g. a {@code @Provides} method
     * description or a provider class name). May be {@code null} for incomplete (reservation-only) bindings.
     */
    public String getSource() {
        return source;
    }

    public static class Builder {

        private final Key<?> key;
        private Class<? extends BQModule> module;
        private List<Class<? extends BQModule>> overriddenBy = List.of();
        private boolean overridden;
        private boolean singleton;
        private boolean eager;
        private boolean optional;
        private boolean decorated;
        private String source;

        private Builder(Key<?> key) {
            this.key = key;
        }

        // Read accessors used to carry provenance forward from a previous binding's builder when a binding is
        // overridden (the carrying code lives in a different package and can't see the private fields directly).

        public Class<? extends BQModule> getModule() {
            return module;
        }

        public List<Class<? extends BQModule>> getOverriddenBy() {
            return overriddenBy;
        }

        public boolean isOverridden() {
            return overridden;
        }

        public boolean isEager() {
            return eager;
        }

        public BindingMetadata build() {
            return new BindingMetadata(
                    key,
                    module,
                    overriddenBy != null ? overriddenBy : List.of(),
                    overridden,
                    singleton,
                    eager,
                    optional,
                    decorated,
                    source);
        }

        public Builder module(Class<? extends BQModule> module) {
            this.module = module;
            return this;
        }

        public Builder overriddenBy(List<Class<? extends BQModule>> overriddenBy) {
            this.overriddenBy = overriddenBy;
            return this;
        }

        public Builder overridden(boolean overridden) {
            this.overridden = overridden;
            return this;
        }

        public Builder singleton(boolean singleton) {
            this.singleton = singleton;
            return this;
        }

        public Builder eager(boolean eager) {
            this.eager = eager;
            return this;
        }

        public Builder optional(boolean optional) {
            this.optional = optional;
            return this;
        }

        public Builder decorated(boolean decorated) {
            this.decorated = decorated;
            return this;
        }

        public Builder source(String source) {
            this.source = source;
            return this;
        }
    }
}
