package com.tasknexus.shared.domain;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * Generador de UUID versión 7 (RFC 9562): los primeros 48 bits son el instante en milisegundos,
 * así que los IDs nuevos quedan ordenados en el tiempo y los índices de PostgreSQL no se fragmentan.
 * Los agregados generan su propio ID al crearse, sin esperar a la base de datos.
 */
public final class Uuids {

	private static final SecureRandom RANDOM = new SecureRandom();

	private Uuids() {
	}

	public static UUID v7() {
		long timestamp = System.currentTimeMillis();
		byte[] random = new byte[10];
		RANDOM.nextBytes(random);

		long randA = ((random[0] & 0x0FL) << 8) | (random[1] & 0xFFL);
		long mostSignificant = (timestamp << 16) | (0x7L << 12) | randA;

		long randB = 0;
		for (int i = 2; i < 10; i++) {
			randB = (randB << 8) | (random[i] & 0xFFL);
		}
		long leastSignificant = (randB & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L;

		return new UUID(mostSignificant, leastSignificant);
	}

}
