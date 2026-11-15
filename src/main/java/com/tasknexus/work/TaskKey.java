package com.tasknexus.work;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.tasknexus.shared.domain.DomainException;

/** Código legible de una tarea: clave del proyecto + número (p. ej. {@code TN-42}). */
public record TaskKey(String projectKey, int number) {

	private static final Pattern FORMAT = Pattern.compile("^([A-Z][A-Z0-9]{1,9})-([1-9][0-9]*)$");

	public TaskKey {
		if (projectKey == null || number < 1) {
			throw new DomainException("task.key.invalid", "Código de tarea no válido");
		}
	}

	public static TaskKey parse(String value) {
		Matcher matcher = value == null ? null : FORMAT.matcher(value.strip().toUpperCase());
		if (matcher == null || !matcher.matches()) {
			throw new DomainException("task.key.invalid", "Código de tarea no válido: " + value);
		}
		return new TaskKey(matcher.group(1), Integer.parseInt(matcher.group(2)));
	}

	@Override
	public String toString() {
		return projectKey + "-" + number;
	}

}
