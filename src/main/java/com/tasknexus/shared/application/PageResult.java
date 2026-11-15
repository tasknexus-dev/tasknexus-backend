package com.tasknexus.shared.application;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/** Una página de resultados. {@code page} empieza en 0. */
public record PageResult<T>(List<T> items, int page, int size, long totalItems) {

	public PageResult {
		items = List.copyOf(Objects.requireNonNull(items, "items"));
	}

	public int totalPages() {
		return size == 0 ? 0 : (int) Math.ceil((double) totalItems / size);
	}

	public <R> PageResult<R> map(Function<? super T, ? extends R> mapper) {
		return new PageResult<>(items.stream().<R>map(mapper).toList(), page, size, totalItems);
	}

}
