package com.scorm.elevate.utils.displayNames;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Builds human-readable names from parts that may be null or blank.
 *
 * <p>Concatenating name fields directly (<code>first + " " + last</code>) yields
 * the literal text {@code "null null"} when a user has set neither, which then
 * reaches user-visible output such as printed certificates.
 */
public final class DisplayNames {

	private DisplayNames() {}

	/** Joins the supplied name parts with single spaces, skipping null/blank ones. */
	public static String join(String... parts) {
		if (parts == null) {
			return "";
		}
		return Stream.of(parts)
				.filter(Objects::nonNull)
				.map(String::trim)
				.filter(part -> !part.isEmpty())
				.reduce((first, second) -> first + " " + second)
				.orElse("");
	}

	/**
	 * Falls back to the local part of an email when no name is available, so a
	 * record is still identifiable rather than blank.
	 */
	public static String joinOrEmailLocalPart(String email, String... parts) {
		String joined = join(parts);
		if (!joined.isEmpty()) {
			return joined;
		}
		return email == null ? "" : email.split("@")[0].trim();
	}
}
