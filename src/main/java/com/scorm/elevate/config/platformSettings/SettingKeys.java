package com.scorm.elevate.config.platformSettings;

/**
 * Keys written by the settings screen.
 *
 * <p>The screen's field ids are the keys, so these constants must match the
 * `name` attributes in SystemSettings.tsx exactly. Anything not listed here is
 * still stored, but nothing reads it.
 */
public final class SettingKeys {

	private SettingKeys() {}

	// ── General ──────────────────────────────────────────────────────
	public static final String PLATFORM_NAME = "platform-name";
	public static final String SUPPORT_EMAIL = "support-email";
	public static final String TIMEZONE = "timezone";
	public static final String DATE_FORMAT = "date-format";
	public static final String LANGUAGE = "language";
	/** Access-token lifetime in minutes. */
	public static final String SESSION_TIMEOUT = "session-timeout";

	// ── Registration and accounts ────────────────────────────────────
	public static final String ALLOW_SELF_REGISTRATION = "chk-allow-self-registration";
	public static final String REQUIRE_EMAIL_VERIFICATION = "chk-require-email-verification";
	public static final String REQUIRE_ADMIN_APPROVAL = "chk-require-admin-approval-for-new-users";

	// ── Password policy ──────────────────────────────────────────────
	public static final String MIN_PASSWORD_LENGTH = "min-password-length";
	public static final String REQUIRE_UPPERCASE = "chk-require-uppercase-letters";
	public static final String REQUIRE_NUMBERS = "chk-require-numbers";
	public static final String REQUIRE_SPECIAL = "chk-require-special-characters";

	// ── Sign-in protection ───────────────────────────────────────────
	public static final String FAILED_LOGIN_ATTEMPTS = "failed-login-attempts";
	/** Lockout duration in minutes. */
	public static final String LOCKOUT_DURATION = "lockout-duration";

	// ── Organisation / branding ──────────────────────────────────────
	public static final String ORG_NAME = "org-name";
	public static final String PRIMARY_CONTACT_EMAIL = "primary-contact-email";
	public static final String PRIMARY_BRAND_COLOR = "primary-brand-color";
	public static final String PRIMARY_FONT = "primary-font";
	public static final String HEADING_FONT = "heading-font";

	// ── SCORM ────────────────────────────────────────────────────────
	public static final String SCORM_12_ENABLED = "chk-scorm-1-2";
	public static final String SCORM_2004_3RD_ENABLED = "chk-scorm-2004-3rd-edition";
	public static final String SCORM_2004_4TH_ENABLED = "chk-scorm-2004-4th-edition";
	public static final String DEFAULT_PASSING_SCORE = "passing-score";
	public static final String DEFAULT_MAX_ATTEMPTS = "max-attempts";

	// ── Email ────────────────────────────────────────────────────────
	public static final String FROM_NAME = "from-name";
	public static final String FROM_EMAIL = "from-email";

	// ── Operations ───────────────────────────────────────────────────
	public static final String MAINTENANCE_MODE = "chk-enable-maintenance-mode";
	public static final String IP_WHITELIST_ENABLED = "chk-enable-ip-whitelisting";
	public static final String ALLOWED_IPS = "allowed-ips";
}
