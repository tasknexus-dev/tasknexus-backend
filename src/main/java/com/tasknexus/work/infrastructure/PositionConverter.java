package com.tasknexus.work.infrastructure;

import java.math.BigDecimal;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import com.tasknexus.work.domain.task.Position;

@Converter(autoApply = true)
public class PositionConverter implements AttributeConverter<Position, BigDecimal> {

	@Override
	public BigDecimal convertToDatabaseColumn(Position position) {
		return position == null ? null : position.value();
	}

	@Override
	public Position convertToEntityAttribute(BigDecimal value) {
		return value == null ? null : new Position(value);
	}

}
