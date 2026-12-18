package org.famille.finances;

import io.quarkiverse.fx.QuarkusFxApplication;
import io.quarkus.runtime.Quarkus;
import io.quarkus.runtime.QuarkusApplication;
import io.quarkus.runtime.annotations.QuarkusMain;

import java.util.Locale;

@QuarkusMain
public class Main {
    static void main(final String... args) {
        Quarkus.run(MyMainApp.class, args);
    }

    public static class MyMainApp implements QuarkusApplication {
        @Override
        public int run(final String... args) {
            // Before
            Locale.setDefault(Locale.FRANCE);
            return new QuarkusFxApplication().run(args);
        }
    }
}