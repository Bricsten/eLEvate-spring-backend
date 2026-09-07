package com.scorm.elevate.enums;

import java.util.List;
import java.util.Set;

/**
 * Every role an account can hold.
 *
 * <p><strong>Only five of these mean anything.</strong> Authorisation across the
 * platform is expressed as {@code hasAnyRole(...)} against ADMIN, SUPER_ADMIN,
 * TEACHER, STUDENT and PRINCIPAL. The remaining values appear in no rule
 * anywhere, so an account holding one signs in successfully and is then refused
 * by every endpoint that checks a role -- inert rather than blocked, which is
 * harder to diagnose than an outright rejection.
 *
 * <p>The constants are kept rather than deleted because accounts already exist
 * in them: the seeder runs on every startup and creates nineteen. Removing a
 * value that a row still holds would fail to map on read and take the
 * application down. Retiring them properly means deciding what each existing
 * account becomes, which changes what those people can do and is not a decision
 * to make by inference.
 *
 * <p>{@link #assignable()} is what the platform should offer when someone picks
 * a role, so nothing can be assigned a role that does not work.
 */
public enum UserRole {
	ADMIN,
	SUPER_ADMIN,
	PRINCIPAL,
	VICE_PRINCIPAL,
	SCHOOL_DIRECTOR,
	SECRETARY,
	RECEPTIONIST,

	TEACHER,
	PROFESSOR,
	HEAD_OF_DEPARTMENT,
	CLASS_TEACHER,
	SUBSTITUTE_TEACHER,
	TEACHING_ASSISTANT,
	TUTOR,
	COUNSELOR,
	LIBRARIAN,

	ACCOUNTANT,
	CASHIER,
	IT_STAFF,
	SECURITY,
	NURSE,
	JANITOR,
	DRIVER,
	CANTEEN_STAFF,

	STUDENT,
	PARENT,
	GUARDIAN,

	AUDITOR,
	EXAMINER,
	GUEST;

	/**
	 * The roles that carry real permissions.
	 *
	 * <p>Kept in step with SecurityConfig by the test that asserts every role
	 * named in an authorisation rule appears here, and vice versa.
	 */
	private static final Set<UserRole> FUNCTIONAL = Set.of(
			SUPER_ADMIN, ADMIN, PRINCIPAL, TEACHER, STUDENT
	);

	/** Whether holding this role grants access to anything. */
	public boolean isFunctional() {
		return FUNCTIONAL.contains(this);
	}

	/**
	 * The roles that may be given to an account, most privileged first.
	 *
	 * <p>Offering a role that grants nothing sets someone up to sign in and find
	 * they can do nothing, with no explanation available to them or to the
	 * administrator who chose it.
	 */
	public static List<UserRole> assignable() {
		return List.of(SUPER_ADMIN, ADMIN, PRINCIPAL, TEACHER, STUDENT);
	}

	/** A description an administrator can act on when choosing between them. */
	public String describe() {
		return switch (this) {
			case SUPER_ADMIN -> "Full access, including platform settings and every course.";
			case ADMIN -> "Manages courses, packages, learners and enrolment.";
			case PRINCIPAL -> "Views staff and learners, and can block or unblock accounts.";
			case TEACHER -> "Creates and publishes courses, sets assignments, reviews submissions.";
			case STUDENT -> "Takes courses, submits assignments and earns certificates.";
			default -> "This role carries no permissions on this platform.";
		};
	}
}
