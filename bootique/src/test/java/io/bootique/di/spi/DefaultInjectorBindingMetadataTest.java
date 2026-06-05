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

package io.bootique.di.spi;

import io.bootique.BQModule;
import io.bootique.di.Binder;
import io.bootique.di.BindingMetadata;
import io.bootique.di.Injector;
import io.bootique.di.Key;
import io.bootique.di.Provides;
import io.bootique.di.mock.MockImplementation1;
import io.bootique.di.mock.MockImplementation1Alt;
import io.bootique.di.mock.MockImplementation1Alt2;
import io.bootique.di.mock.MockInterface1;
import io.bootique.di.mock.MockInterface1_Decorator1;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class DefaultInjectorBindingMetadataTest {

    @Test
    public void unknownKey() {
        DefaultInjector injector = new DefaultInjector(new SimpleModule());
        assertNull(injector.getBindingMetadata(Key.get(MockInterface1Module.class)));
    }

    @Test
    public void injectorSelfBinding() {
        DefaultInjector injector = new DefaultInjector(new SimpleModule());

        BindingMetadata md = injector.getBindingMetadata(Key.get(Injector.class));
        assertNotNull(md);
        assertNull(md.getModule());
        assertFalse(md.isOverridden());
        assertTrue(md.getOverriddenBy().isEmpty());
    }

    @Test
    public void simpleInterfaceImplModule() {
        SimpleModule module = new SimpleModule();
        DefaultInjector injector = new DefaultInjector(module);

        BindingMetadata md = injector.getBindingMetadata(Key.get(MockInterface1.class));
        assertNotNull(md);
        assertEquals(SimpleModule.class, md.getModule());
        assertFalse(md.isOverridden());
        assertTrue(md.getOverriddenBy().isEmpty());
    }

    @Test
    public void reserveThenComplete() {
        // bind(MockInterface1.class).to(MockImplementation1.class) reserves a binding for the impl key,
        // then bind(MockImplementation1.class) completes it (here it's resolved dynamically)
        SimpleModule module = new SimpleModule();
        DefaultInjector injector = new DefaultInjector(module);

        // resolve to complete any reservation of the impl key
        injector.getInstance(MockInterface1.class);

        BindingMetadata md = injector.getBindingMetadata(Key.get(MockImplementation1.class));
        assertNotNull(md);
        assertEquals(SimpleModule.class, md.getModule());
        assertFalse(md.isOverridden());
    }

    @Test
    public void sameModuleRebind() {
        BQModule module = new BQModule() {
            @Override
            public void configure(Binder binder) {
                binder.bind(MockInterface1.class).to(MockImplementation1.class);
                binder.bind(MockInterface1.class).to(MockImplementation1Alt.class);
            }
        };
        DefaultInjector injector = new DefaultInjector(module);

        BindingMetadata md = injector.getBindingMetadata(Key.get(MockInterface1.class));
        assertNotNull(md);
        assertEquals(module.getClass(), md.getModule());
        assertTrue(md.isOverridden());
        assertEquals(List.of(module.getClass()), md.getOverriddenBy());
    }

    @Test
    public void crossModuleOverride() {
        M1 m1 = new M1();
        M2 m2 = new M2();
        DefaultInjector injector = new DefaultInjector(m1, m2);

        BindingMetadata md = injector.getBindingMetadata(Key.get(MockInterface1.class));
        assertNotNull(md);
        assertEquals(M1.class, md.getModule());
        assertTrue(md.isOverridden());
        assertEquals(List.of(M2.class), md.getOverriddenBy());
    }

    @Test
    public void chainedOverride() {
        M1 m1 = new M1();
        M2 m2 = new M2();
        M3 m3 = new M3();
        DefaultInjector injector = new DefaultInjector(m1, m2, m3);

        BindingMetadata md = injector.getBindingMetadata(Key.get(MockInterface1.class));
        assertNotNull(md);
        assertEquals(M1.class, md.getModule());
        assertTrue(md.isOverridden());
        assertEquals(List.of(M2.class, M3.class), md.getOverriddenBy());
    }

    @Test
    public void explicitOverride() {
        M1 m1 = new M1();
        BQModule m2 = new M2Override();
        DefaultInjector injector = new DefaultInjector(m1, m2);

        BindingMetadata md = injector.getBindingMetadata(Key.get(MockInterface1.class));
        assertNotNull(md);
        assertEquals(M1.class, md.getModule());
        assertTrue(md.isOverridden());
        assertEquals(List.of(M2Override.class), md.getOverriddenBy());
    }

    @Test
    public void reservationOverCompleteNeverCompleted() {
        // M1 contributes a complete binding; M2 lays an incomplete reservation (bind(X) with no provider) over it
        // and never completes it. The original binding must NOT be marked overridden.
        M1 m1 = new M1();
        BQModule m2 = new BQModule() {
            @Override
            public void configure(Binder binder) {
                binder.bind(MockInterface1.class);
            }
        };
        DefaultInjector injector = new DefaultInjector(m1, m2);

        BindingMetadata md = injector.getBindingMetadata(Key.get(MockInterface1.class));
        assertNotNull(md);
        assertEquals(M1.class, md.getModule());
        assertFalse(md.isOverridden());
        assertTrue(md.getOverriddenBy().isEmpty());
    }

    @Test
    public void singletonVsNoScope() {
        BQModule module = new BQModule() {
            @Override
            public void configure(Binder binder) {
                binder.bind(Key.get(MockInterface1.class, "s")).to(MockImplementation1.class).inSingletonScope();
                binder.bind(Key.get(MockInterface1.class, "n")).to(MockImplementation1.class).withoutScope();
            }
        };
        DefaultInjector injector = new DefaultInjector(module);

        assertTrue(injector.getBindingMetadata(Key.get(MockInterface1.class, "s")).isSingleton());
        assertFalse(injector.getBindingMetadata(Key.get(MockInterface1.class, "n")).isSingleton());
    }

    @Test
    public void eagerInitOnStartup() {
        BQModule module = new BQModule() {
            @Override
            public void configure(Binder binder) {
                binder.bind(Key.get(MockInterface1.class, "eager")).to(MockImplementation1.class).initOnStartup();
                binder.bind(Key.get(MockInterface1.class, "lazy")).to(MockImplementation1.class);
            }
        };
        DefaultInjector injector = new DefaultInjector(module);

        BindingMetadata eager = injector.getBindingMetadata(Key.get(MockInterface1.class, "eager"));
        assertTrue(eager.isEager());
        assertTrue(eager.isSingleton());

        BindingMetadata lazy = injector.getBindingMetadata(Key.get(MockInterface1.class, "lazy"));
        assertFalse(lazy.isEager());
    }

    @Test
    public void eagerSurvivesLaterOverride() {
        BQModule m1 = new BQModule() {
            @Override
            public void configure(Binder binder) {
                binder.bind(MockInterface1.class).to(MockImplementation1.class).initOnStartup();
            }
        };
        BQModule m2 = new BQModule() {
            @Override
            public void configure(Binder binder) {
                binder.bind(MockInterface1.class).to(MockImplementation1Alt.class);
            }
        };
        DefaultInjector injector = new DefaultInjector(m1, m2);

        BindingMetadata md = injector.getBindingMetadata(Key.get(MockInterface1.class));
        assertTrue(md.isEager());
        assertTrue(md.isOverridden());
    }

    @Test
    public void optionalBinding() {
        // an uncompleted optional binding remains optional (resolving to null) and never gets a scope;
        // completing it with .to(...) turns it into a regular non-optional binding, which is asserted elsewhere
        BQModule module = new BQModule() {
            @Override
            public void configure(Binder binder) {
                binder.bindOptional(MockInterface1.class);
            }
        };
        DefaultInjector injector = new DefaultInjector(module);

        BindingMetadata md = injector.getBindingMetadata(Key.get(MockInterface1.class));
        assertNotNull(md);
        assertTrue(md.isOptional());
        assertFalse(md.isSingleton());
    }

    @Test
    public void decorated() {
        BQModule module = new BQModule() {
            @Override
            public void configure(Binder binder) {
                binder.bind(MockInterface1.class).to(MockImplementation1.class);
                binder.decorate(MockInterface1.class).after(MockInterface1_Decorator1.class);
                binder.bind(Key.get(MockInterface1.class, "plain")).to(MockImplementation1.class);
            }
        };
        DefaultInjector injector = new DefaultInjector(module);

        assertTrue(injector.getBindingMetadata(Key.get(MockInterface1.class)).isDecorated());
        assertFalse(injector.getBindingMetadata(Key.get(MockInterface1.class, "plain")).isDecorated());
    }

    @Test
    public void dynamicBindingModuleNull() {
        DefaultInjector injector = new DefaultInjector(new SimpleModule());

        // resolve an unbound concrete class -> dynamic binding
        injector.getInstance(StandaloneConcrete.class);

        BindingMetadata md = injector.getBindingMetadata(Key.get(StandaloneConcrete.class));
        assertNotNull(md);
        assertNull(md.getModule());
        assertFalse(md.isOverridden());
    }

    @Test
    public void dynamicCompletionOfReservationCarriesModule() {
        ConcreteReservingModule module = new ConcreteReservingModule();
        DefaultInjector injector = new DefaultInjector(module);

        // the reservation bind(StandaloneConcrete.class) is incomplete; resolving it dynamically completes it
        injector.getInstance(StandaloneConcrete.class);

        BindingMetadata md = injector.getBindingMetadata(Key.get(StandaloneConcrete.class));
        assertNotNull(md);
        assertEquals(ConcreteReservingModule.class, md.getModule());
        assertFalse(md.isOverridden());
    }

    @Test
    public void setBindingTwoContributors() {
        SetContributorM1 c1 = new SetContributorM1();
        SetContributorM2 c2 = new SetContributorM2();
        DefaultInjector injector = new DefaultInjector(c1, c2);

        Key<?> setKey = Key.getSetOf(MockInterface1.class);
        BindingMetadata md = injector.getBindingMetadata(setKey);
        assertNotNull(md);
        // known limitation: only the first contributing module is attributed
        assertEquals(SetContributorM1.class, md.getModule());
        assertFalse(md.isOverridden());
        assertTrue(md.getOverriddenBy().isEmpty());
    }

    @Test
    public void providesMethod() {
        ProvidesModule module = new ProvidesModule();
        DefaultInjector injector = new DefaultInjector(module);

        BindingMetadata md = injector.getBindingMetadata(Key.get(MockInterface1.class));
        assertNotNull(md);
        assertEquals(ProvidesModule.class, md.getModule());

        String source = md.getSource();
        assertNotNull(source);
        assertTrue(source.contains("provideMockInterface1"), "Unexpected source: " + source);
        assertTrue(source.contains(ProvidesModule.class.getName()), "Unexpected source: " + source);
    }

    // ---- mock modules / classes ----

    public static class SimpleModule implements BQModule {
        @Override
        public void configure(Binder binder) {
            binder.bind(MockInterface1.class).to(MockImplementation1.class);
        }
    }

    public static class M1 implements BQModule {
        @Override
        public void configure(Binder binder) {
            binder.bind(MockInterface1.class).to(MockImplementation1.class);
        }
    }

    public static class M2 implements BQModule {
        @Override
        public void configure(Binder binder) {
            binder.bind(MockInterface1.class).to(MockImplementation1Alt.class);
        }
    }

    public static class M3 implements BQModule {
        @Override
        public void configure(Binder binder) {
            binder.bind(MockInterface1.class).to(MockImplementation1Alt2.class);
        }
    }

    public static class M2Override implements BQModule {
        @Override
        public void configure(Binder binder) {
            binder.override(MockInterface1.class).to(MockImplementation1Alt.class);
        }
    }

    // a key needed only as a type reference for the unknownKey test
    public static class MockInterface1Module implements BQModule {
        @Override
        public void configure(Binder binder) {
        }
    }

    public static class StandaloneConcrete {
    }

    public static class ConcreteReservingModule implements BQModule {
        @Override
        public void configure(Binder binder) {
            binder.bind(StandaloneConcrete.class);
        }
    }

    public static class SetContributorM1 implements BQModule {
        @Override
        public void configure(Binder binder) {
            binder.bindSet(MockInterface1.class).add(MockImplementation1.class);
        }
    }

    public static class SetContributorM2 implements BQModule {
        @Override
        public void configure(Binder binder) {
            binder.bindSet(MockInterface1.class).add(MockImplementation1Alt.class);
        }
    }

    public static class ProvidesModule implements BQModule {
        @Override
        public void configure(Binder binder) {
        }

        @Provides
        public MockInterface1 provideMockInterface1() {
            return new MockImplementation1();
        }
    }
}
