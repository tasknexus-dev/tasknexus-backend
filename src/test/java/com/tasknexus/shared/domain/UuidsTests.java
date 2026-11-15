package com.tasknexus.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class UuidsTests {

	@Test
	void generatesVersion7WithRfcVariant() {
		UUID id = Uuids.v7();
		assertThat(id.version()).isEqualTo(7);
		assertThat(id.variant()).isEqualTo(2);
	}

	@Test
	void embedsCurrentTimestampInFirst48Bits() {
		long before = System.currentTimeMillis();
		UUID id = Uuids.v7();
		long after = System.currentTimeMillis();
		long embedded = id.getMostSignificantBits() >>> 16;
		assertThat(embedded).isBetween(before, after);
	}

	@Test
	void generatesUniqueValues() {
		Set<UUID> ids = new HashSet<>();
		for (int i = 0; i < 10_000; i++) {
			ids.add(Uuids.v7());
		}
		assertThat(ids).hasSize(10_000);
	}

}
