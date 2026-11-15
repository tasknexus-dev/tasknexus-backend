package com.tasknexus.projects.infrastructure;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import com.tasknexus.projects.domain.ProjectKey;

@Converter(autoApply = true)
public class ProjectKeyConverter implements AttributeConverter<ProjectKey, String> {

	@Override
	public String convertToDatabaseColumn(ProjectKey key) {
		return key == null ? null : key.value();
	}

	@Override
	public ProjectKey convertToEntityAttribute(String value) {
		return value == null ? null : new ProjectKey(value);
	}

}
