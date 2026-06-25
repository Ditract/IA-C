package com.sanez.app;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

class ModularityTests {

    private static final ApplicationModules MODULES = ApplicationModules.of(AclApplication.class);

    @Test
    void verifyModularity() {
        MODULES.verify();
    }

    @Test
    void createModuleDocumentation() {
        new Documenter(MODULES).writeDocumentation();
    }

}
