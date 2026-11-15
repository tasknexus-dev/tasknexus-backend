package com.tasknexus.identity.infrastructure;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import com.tasknexus.identity.domain.Email;

@Converter(autoApply = true)
public class EmailConverter implements AttributeConverter<Email, String> {

	@Override
	public String convertToDatabaseColumn(Email email) {
		return email == null ? null : email.value();
	}

	@Override
	public Email convertToEntityAttribute(String value) {
		return value == null ? null : new Email(value);
	}

}
