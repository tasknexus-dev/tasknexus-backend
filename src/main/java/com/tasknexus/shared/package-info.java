/**
 * Shared kernel: piezas comunes a todos los contextos (bloques base de DDD, manejo de errores,
 * configuración de seguridad). Módulo abierto: cualquier contexto puede depender de él.
 */
@ApplicationModule(displayName = "Shared Kernel", type = ApplicationModule.Type.OPEN)
package com.tasknexus.shared;

import org.springframework.modulith.ApplicationModule;
