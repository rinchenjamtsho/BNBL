package com.pms.system.pms.converter;

import java.util.Locale;

import com.pms.system.enums.AppraisalCycleType;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class AppraisalCycleTypeConverter implements AttributeConverter<AppraisalCycleType, String> {

	@Override
	public String convertToDatabaseColumn(AppraisalCycleType cycleType) {
		return cycleType == null ? null : cycleType.name();
	}

	@Override
	public AppraisalCycleType convertToEntityAttribute(String value) {
		if (value == null || value.isBlank()) {
			return AppraisalCycleType.ANNUAL;
		}

		String normalized = value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
		return switch (normalized) {
		case "QUARTER", "QUARTERLY_REVIEW" -> AppraisalCycleType.QUARTERLY;
		case "MIDYEAR", "MID_YEAR_REVIEW" -> AppraisalCycleType.MID_YEAR;
		case "YEARLY", "YEAR_END", "ANNUAL_REVIEW" -> AppraisalCycleType.ANNUAL;
		case "MONTHLY_INFORMAL", "MONTHLY_CHECK_IN", "MONTHLY_CHECKIN" -> AppraisalCycleType.MONTHLY;
		default -> {
			try {
				yield AppraisalCycleType.valueOf(normalized);
			} catch (IllegalArgumentException e) {
				throw new IllegalArgumentException("Unknown appraisal cycle type in database: '" + value
						+ "'. Expected QUARTERLY, MID_YEAR, ANNUAL, or MONTHLY.", e);
			}
		}
		};
	}
}
