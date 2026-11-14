package com.tasknexus;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Falla si un contexto accede a clases internas de otro o si hay dependencias cíclicas.
 */
class ModularityTests {

	private final ApplicationModules modules = ApplicationModules.of(TaskNexusApplication.class);

	@Test
	void verifiesModularStructure() {
		modules.verify();
	}

}
