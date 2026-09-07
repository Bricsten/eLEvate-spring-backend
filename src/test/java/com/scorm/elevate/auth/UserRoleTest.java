package com.scorm.elevate.auth;

import com.scorm.elevate.enums.UserRole;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The enum declares thirty-one roles but authorisation only recognises five, so
 * an account in any of the other twenty-six signs in successfully and is then
 * refused by every endpoint that checks a role.
 *
 * <p>These tests keep the enum's own account of which roles work in step with
 * what SecurityConfig actually enforces, by reading the rules rather than
 * trusting a list someone remembered to update.
 */
class UserRoleTest {

	private static final Path SECURITY_CONFIG = Path.of(
			"src/main/java/com/scorm/elevate/config/securityConfig/SecurityConfig.java"
	);

	/** Every role named in a hasRole/hasAnyRole rule in SecurityConfig. */
	private Set<UserRole> rolesUsedInSecurityRules() throws IOException {
		String source = Files.readString(SECURITY_CONFIG, StandardCharsets.UTF_8);

		Set<UserRole> found = new LinkedHashSet<>();
		Matcher calls = Pattern.compile("has(?:Any)?Role\\s*\\(([^)]*)\\)").matcher(source);

		while (calls.find()) {
			Matcher names = Pattern.compile("\"([A-Z_]+)\"").matcher(calls.group(1));
			while (names.find()) {
				Arrays.stream(UserRole.values())
						.filter(role -> role.name().equals(names.group(1)))
						.forEach(found::add);
			}
		}
		return found;
	}

	@Test
	void everyRoleTheRulesEnforceIsMarkedFunctional() throws IOException {
		Set<UserRole> enforced = rolesUsedInSecurityRules();

		assertThat(enforced).isNotEmpty();
		assertThat(enforced).allSatisfy(role ->
				assertThat(role.isFunctional())
						.as("%s appears in an authorisation rule but is not marked functional", role)
						.isTrue()
		);
	}

	@Test
	void noRoleIsMarkedFunctionalWithoutAppearingInARule() throws IOException {
		Set<UserRole> enforced = rolesUsedInSecurityRules();

		List<UserRole> functionalButUnused = Arrays.stream(UserRole.values())
				.filter(UserRole::isFunctional)
				.filter(role -> !enforced.contains(role))
				.collect(Collectors.toList());

		// Claiming a role works when nothing grants it anything is the same lie in
		// the other direction.
		assertThat(functionalButUnused).isEmpty();
	}

	@Test
	void onlyFunctionalRolesCanBeAssigned() {
		assertThat(UserRole.assignable()).isNotEmpty();
		assertThat(UserRole.assignable()).allMatch(UserRole::isFunctional);
	}

	@Test
	void mostRolesGrantNothingAndAreNotOffered() {
		List<UserRole> inert = Arrays.stream(UserRole.values())
				.filter(role -> !role.isFunctional())
				.toList();

		// Recorded rather than asserted at an exact number, so adding a role to the
		// enum does not fail this test -- only assigning one that grants nothing does.
		assertThat(inert).isNotEmpty();
		assertThat(UserRole.assignable()).doesNotContainAnyElementsOf(inert);
	}

	@Test
	void everyAssignableRoleExplainsItself() {
		// An administrator choosing between roles needs to know what each permits.
		assertThat(UserRole.assignable()).allSatisfy(role ->
				assertThat(role.describe())
						.as("%s has no description", role)
						.isNotBlank()
						.doesNotContain("no permissions")
		);
	}

	@Test
	void anInertRoleSaysSoPlainly() {
		assertThat(UserRole.LIBRARIAN.isFunctional()).isFalse();
		assertThat(UserRole.LIBRARIAN.describe()).contains("no permissions");
	}
}
