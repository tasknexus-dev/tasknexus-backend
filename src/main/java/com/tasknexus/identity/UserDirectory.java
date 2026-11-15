package com.tasknexus.identity;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * API pública de identity para consultar usuarios desde otros contextos. Solo lectura: nunca expone
 * el hash de la contraseña ni permite modificar cuentas.
 */
public interface UserDirectory {

	/** Usuario activo con ese ID; vacío si no existe o está desactivado. */
	Optional<UserSummary> findActive(UserId id);

	/** Usuarios con esos IDs, activos o no (para mostrar nombres de miembros antiguos). */
	Map<UserId, UserSummary> findAll(Collection<UserId> ids);

	/**
	 * Usuarios activos cuyo nombre contiene el texto o cuyo correo empieza por él, sin distinguir
	 * mayúsculas. Con menos de {@value #SEARCH_MIN_LENGTH} caracteres devuelve una lista vacía.
	 */
	List<UserSummary> search(String text, int limit);

	int SEARCH_MIN_LENGTH = 2;

}
