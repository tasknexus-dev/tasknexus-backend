package com.tasknexus.work.domain.task;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

import com.tasknexus.shared.domain.DomainException;

/**
 * Orden de una tarea dentro de su columna. Para colocar una tarjeta entre otras dos se usa el punto
 * medio, así nunca hay que renumerar la columna entera.
 */
public record Position(BigDecimal value) implements Comparable<Position> {

	public static final int SCALE = 18;

	private static final BigDecimal STEP = new BigDecimal("1024");

	private static final BigDecimal TWO = BigDecimal.valueOf(2);

	public Position {
		Objects.requireNonNull(value, "value");
		if (value.signum() <= 0) {
			throw new DomainException("task.position.invalid", "La posición debe ser positiva");
		}
		value = value.setScale(SCALE, RoundingMode.HALF_UP);
	}

	public static Position of(String value) {
		return new Position(new BigDecimal(value));
	}

	/** Posición para la primera tarjeta de una columna vacía. */
	public static Position first() {
		return new Position(STEP);
	}

	/** Posición al final de la columna, detrás de {@code last}. */
	public static Position after(Position last) {
		return new Position(last.value.add(STEP));
	}

	/** Posición al principio de la columna, delante de {@code first}. */
	public static Position before(Position first) {
		return midpoint(BigDecimal.ZERO, first.value);
	}

	/**
	 * Posición entre dos tarjetas vecinas; cualquiera de las dos puede ser {@code null}
	 * (principio o final de la columna).
	 */
	public static Position between(Position previous, Position next) {
		if (previous == null && next == null) {
			return first();
		}
		if (previous == null) {
			return before(next);
		}
		if (next == null) {
			return after(previous);
		}
		if (previous.compareTo(next) >= 0) {
			throw new DomainException("task.position.invalid", "La tarjeta anterior debe ir antes que la siguiente");
		}
		return midpoint(previous.value, next.value);
	}

	private static Position midpoint(BigDecimal low, BigDecimal high) {
		BigDecimal middle = low.add(high).divide(TWO, SCALE, RoundingMode.HALF_UP);
		if (middle.compareTo(low) <= 0 || middle.compareTo(high) >= 0) {
			throw new DomainException("task.position.exhausted",
					"No queda espacio entre las dos tarjetas; hay que reordenar la columna");
		}
		return new Position(middle);
	}

	@Override
	public int compareTo(Position other) {
		return value.compareTo(other.value);
	}

}
