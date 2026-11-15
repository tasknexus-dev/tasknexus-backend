package com.tasknexus.work.domain.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PositionTests {

	@Test
	void emptyColumnStartsAtFirst() {
		assertThat(Position.between(null, null)).isEqualTo(Position.first());
	}

	@Test
	void appendGoesAfterLast() {
		assertThat(Position.between(Position.of("1024"), null)).isEqualTo(Position.of("2048"));
	}

	@Test
	void prependGoesBeforeFirst() {
		assertThat(Position.between(null, Position.of("1024"))).isEqualTo(Position.of("512"));
	}

	@Test
	void insertGoesToMidpoint() {
		Position middle = Position.between(Position.of("1024"), Position.of("2048"));
		assertThat(middle).isEqualTo(Position.of("1536"));
		assertThat(middle).isGreaterThan(Position.of("1024")).isLessThan(Position.of("2048"));
	}

	@Test
	void equalityIgnoresScale() {
		assertThat(Position.of("1024")).isEqualTo(Position.of("1024.000"));
	}

	@Test
	void neighboursMustBeOrdered() {
		assertThatThrownBy(() -> Position.between(Position.of("2048"), Position.of("1024"))).extracting("code")
			.isEqualTo("task.position.invalid");
	}

	@Test
	void mustBePositive() {
		assertThatThrownBy(() -> Position.of("0")).extracting("code").isEqualTo("task.position.invalid");
	}

	@Test
	void manyInsertionsInTheSameGapStayOrderedUntilExhausted() {
		Position low = Position.of("1");
		Position high = Position.of("2");
		int insertions = 0;
		try {
			while (true) {
				Position middle = Position.between(low, high);
				assertThat(middle).isGreaterThan(low).isLessThan(high);
				high = middle;
				insertions++;
			}
		}
		catch (com.tasknexus.shared.domain.DomainException ex) {
			assertThat(ex.code()).isEqualTo("task.position.exhausted");
		}
		// Con 18 decimales caben ~59 inserciones seguidas en el mismo hueco antes de reordenar.
		assertThat(insertions).isGreaterThan(50);
	}

}
