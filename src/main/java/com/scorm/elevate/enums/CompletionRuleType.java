package com.scorm.elevate.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum CompletionRuleType {
	COMPLETED,
	UNCOMPLETED,
	ALL_MODULES,
	ALL_QUIZZES,
	ALL_QUESTIONS,
	MINIMUM_SCORE,
	OTHERS;

	@JsonCreator
	public static CompletionRuleType fromValue(String value) {
		if (value == null) return null;
		try {
			return CompletionRuleType.valueOf(value.toUpperCase());
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException(
					"Invalid completion rule: '" + value + "'. Accepted values are: "
							+ java.util.Arrays.toString(CompletionRuleType.values())
			);
		}
	}
	
	@JsonValue
	public String toValue() {
		return this.name();
	}
}