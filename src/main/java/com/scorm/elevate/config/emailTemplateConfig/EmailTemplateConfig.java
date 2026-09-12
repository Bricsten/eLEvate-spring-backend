package com.scorm.elevate.config.emailTemplateConfig;
import com.resend.Resend;
import com.resend.core.exception.ResendException;
import com.resend.services.emails.model.CreateEmailOptions;
import com.resend.services.emails.model.CreateEmailResponse;
import com.scorm.elevate.config.platformSettings.SettingKeys;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.service.platformSettingService.PlatformSettingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Slf4j
@Component
public class EmailTemplateConfig {

	/** Resend allows two requests a second; a burst is worth retrying, not reporting. */
	private static final int  MAX_SEND_ATTEMPTS          = 3;
	private static final long RATE_LIMIT_BACKOFF_MILLIS  = 600;

	private final Resend resend;

	/** Lazy: the settings service is not needed until an email is actually sent. */
	@Autowired
	@Lazy
	private PlatformSettingService platformSettingService;

	@Value("${resend.sender-email}")
	private String senderEmail;

	@Value("${resend.sender-name}")
	private String senderName;

	@Value("${app.frontend.base-url:http://localhost:3000}")
	private String frontendBaseUrl;

	private final org.springframework.beans.factory.ObjectProvider<com.scorm.elevate.service.auditService.AuditService> auditServiceProvider;

	public EmailTemplateConfig(
			@Value("${resend.api-key}") String resendApiKey,
			/* Looked up lazily rather than injected. This bean is built early and
			   the audit service reaches the database, so taking it as a hard
			   dependency would drag persistence into the startup order for the
			   sake of a failure path that usually never runs. */
			org.springframework.beans.factory.ObjectProvider<com.scorm.elevate.service.auditService.AuditService> auditServiceProvider
	) {
		this.resend = new Resend(resendApiKey);
		this.auditServiceProvider = auditServiceProvider;
	}

	/**
	 * The configured sender wins over the deployment default, so an administrator
	 * can change the name and address recipients see without a redeploy.
	 *
	 * <p>The address still has to be verified with the email provider, so a blank
	 * or unset value falls back rather than sending from something undeliverable.
	 */
	private String fromHeader() {
		String name = platformSettingService.getString(SettingKeys.FROM_NAME, senderName);
		String address = platformSettingService.getString(SettingKeys.FROM_EMAIL, senderEmail);
		return "%s <%s>".formatted(name, address);
	}

	/**
	 * The address the deployment itself was configured with, which is the one
	 * verified with the email provider.
	 */
	private String deploymentFromHeader() {
		return "%s <%s>".formatted(senderName, senderEmail);
	}

	/**
	 * Sends, and works around the two ways the provider refuses a message that is
	 * otherwise fine.
	 *
	 * <p>The settings screen lets an administrator type any sender address, and it
	 * shipped holding a placeholder on an unowned domain. Resend rejects the send
	 * outright ("This API key is not authorized to send emails from ..."), so every
	 * email the platform sent failed while the deployment's own verified sender sat
	 * unused. A refused sender now falls back to that verified address rather than
	 * dropping the message.
	 *
	 * <p>Resend also allows two requests a second and answers a burst with 429,
	 * which is transient and worth retrying rather than reporting as a failure.
	 */
	private void sendEmail(String toEmail, String subject, String htmlBody, String logContext) {
		String configuredFrom = fromHeader();

		try {
			dispatch(configuredFrom, toEmail, subject, htmlBody, logContext);
		} catch (ResendException e) {
			String deploymentFrom = deploymentFromHeader();

			if (isSenderRefused(e) && !deploymentFrom.equalsIgnoreCase(configuredFrom)) {
				log.warn("Resend refused the configured sender {} ({}); retrying as {}. "
						         + "Correct the sender address on the settings screen.",
						configuredFrom, e.getMessage(), deploymentFrom);
				try {
					dispatch(deploymentFrom, toEmail, subject, htmlBody, logContext);
					return;
				} catch (ResendException fallbackFailure) {
					throw sendFailure(logContext, toEmail, configuredFrom, fallbackFailure);
				}
			}

			throw sendFailure(logContext, toEmail, configuredFrom, e);
		}
	}

	/** One send, retried while the provider is rate limiting us. */
	private void dispatch(String from, String toEmail, String subject, String htmlBody, String logContext)
			throws ResendException {
		CreateEmailOptions params = CreateEmailOptions.builder()
				.from(from)
				.to(toEmail)
				.subject(subject)
				.html(htmlBody)
				.build();

		ResendException lastFailure = null;

		for (int attempt = 1; attempt <= MAX_SEND_ATTEMPTS; attempt++) {
			try {
				CreateEmailResponse response = resend.emails().send(params);
				log.info("{} sent to {} (resend id: {})", logContext, toEmail, response.getId());
				return;
			} catch (ResendException e) {
				lastFailure = e;

				if (!isRateLimited(e) || attempt == MAX_SEND_ATTEMPTS) {
					throw e;
				}

				long backoff = RATE_LIMIT_BACKOFF_MILLIS * attempt;
				log.warn("Resend rate limited {} to {} (attempt {} of {}); retrying in {}ms",
						logContext, toEmail, attempt, MAX_SEND_ATTEMPTS, backoff);
				pause(backoff);
			}
		}

		throw lastFailure;
	}

	private void pause(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
		}
	}

	/**
	 * Says what actually went wrong.
	 *
	 * <p>Every failure used to read "Failed to send ... check the email
	 * configuration", which sent administrators to look at an API key that was
	 * working fine.
	 */
	private BadRequestException sendFailure(String logContext, String toEmail, String from, ResendException e) {
		String detail = e.getMessage() == null || e.getMessage().isBlank()
				                ? "the email provider rejected the message"
				                : e.getMessage();

		String explanation;
		if (isRateLimited(e)) {
			explanation = "the email provider is limiting how fast we send. Wait a moment and send it again.";
		} else if (isSenderRefused(e)) {
			explanation = "the sender address " + from + " is not verified with the email provider. "
					              + "Set a verified address under Settings, then send it again.";
		} else {
			explanation = detail;
		}

		log.error("Failed to send {} to {} from {}: {}", logContext, toEmail, from, detail);

		// Recorded where somebody will see it. A set-password email that never
		// arrived was known only to whoever thought to read the container logs,
		// so the learner waiting for it looked to everyone else like a learner
		// who had simply not signed in.
		com.scorm.elevate.service.auditService.AuditService auditService = auditServiceProvider.getIfAvailable();
		if (auditService != null) {
			auditService.record(
					com.scorm.elevate.service.auditService.AuditService.EMAIL_FAILED,
					"EMAIL",
					null,
					toEmail,
					logContext + ": " + detail
			);
		}

		return new BadRequestException("Could not send the " + logContext + " to " + toEmail + ": " + explanation, e);
	}

	/** Resend answers a burst over two requests a second with 429. */
	static boolean isRateLimited(ResendException e) {
		String message = lowerMessage(e);
		return message.contains("429")
				       || message.contains("rate limit")
				       || message.contains("rate_limit")
				       || message.contains("too many requests");
	}

	/** The API key may not send from the address it was handed. */
	static boolean isSenderRefused(ResendException e) {
		String message = lowerMessage(e);
		return message.contains("not authorized to send")
				       || message.contains("domain is not verified")
				       || message.contains("invalid_from")
				       || message.contains("the from address");
	}

	private static String lowerMessage(ResendException e) {
		return e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);
	}

	public String buildInvitationHtml(String inviteUrl) {
		return """
		                <!DOCTYPE html>
		                <html lang="en">
		                <head>
		                  <meta charset="UTF-8" />
		                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
		                  <title>Elevate Invitation</title>
		                </head>
		                <body style="margin:0;padding:0;background:#f4f6f8;font-family:Arial,Helvetica,sans-serif;">
		
		                  <table width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f6f8;padding:40px 0;">
		                    <tr>
		                      <td align="center">
		                        <table width="560" cellpadding="0" cellspacing="0"
		                               style="background:#ffffff;border-radius:10px;
		                                      box-shadow:0 2px 8px rgba(0,0,0,.08);overflow:hidden;">
		
		                          <!-- Header -->
		                          <tr>
		                            <td align="center"
		                                style="background:#1a73e8;padding:32px 40px;">
		                              <h1 style="margin:0;color:#ffffff;font-size:24px;letter-spacing:.5px;">
		                                Elevate
		                              </h1>
		                              <p style="margin:6px 0 0;color:#d2e3fc;font-size:13px;">
		                                Learning Management System
		                              </p>
		                            </td>
		                          </tr>
		
		                          <!-- Body -->
		                          <tr>
		                            <td style="padding:40px;">
		                              <h2 style="margin:0 0 12px;color:#1f2937;font-size:20px;">
		                                You've been invited!
		                              </h2>
		                              <p style="margin:0 0 24px;color:#4b5563;font-size:15px;line-height:1.6;">
		                                You have been invited to join <strong>Elevate</strong>
		                                — your new learning platform. Click the button below
		                                to set up your account and get started.
		                              </p>
		
		                              <!-- CTA -->
		                              <table cellpadding="0" cellspacing="0">
		                                <tr>
		                                  <td align="center"
		                                      style="background:#1a73e8;border-radius:6px;">
		                                    <a href="%s"
		                                       style="display:inline-block;padding:14px 32px;
		                                              color:#ffffff;font-size:15px;font-weight:600;
		                                              text-decoration:none;letter-spacing:.3px;">
		                                      Accept Invitation
		                                    </a>
		                                  </td>
		                                </tr>
		                              </table>
		
		                              <p style="margin:24px 0 0;color:#9ca3af;font-size:13px;">
		                                This invitation link expires in <strong>15 minutes</strong>.
		                                If you were not expecting this email, you can safely ignore it.
		                              </p>
		                            </td>
		                          </tr>
		
		                          <!-- Footer -->
		                          <tr>
		                            <td align="center"
		                                style="background:#f9fafb;padding:20px 40px;
		                                       border-top:1px solid #e5e7eb;">
		                              <p style="margin:0;color:#9ca3af;font-size:12px;">
		                                © 2025 Elevate LMS · All rights reserved
		                              </p>
		                            </td>
		                          </tr>
		
		                        </table>
		                      </td>
		                    </tr>
		                  </table>
		
		                </body>
		                </html>
		                """.formatted(inviteUrl);
	}

	public void sendInvitationEmail(String toEmail, String inviteUrl) {
		sendEmail(toEmail, "You're invited to join Elevate", buildInvitationHtml(inviteUrl), "invitation email");
	}

	/**
	 * The one message shape every notification uses.
	 *
	 * <p>Until now the only mail this platform sent was about signing in, so a
	 * reminder that work was due on Friday reached exactly the people who were
	 * already logging in to see it, and nobody else.
	 *
	 * <p>Deliberately plain: a title, the sentence the in-app notification
	 * carries, and a link back to the thing itself. A notification is a nudge to
	 * return, not a replacement for the platform, and mail that restates
	 * everything trains people to stop opening it.
	 */
	public void sendNotificationEmail(
			String toEmail,
			String recipientName,
			String title,
			String body,
			String link
	) {
		sendEmail(
				toEmail,
				title,
				buildNotificationHtml(recipientName, title, body, link),
				"notification email"
		);
	}

	private String buildNotificationHtml(String recipientName, String title, String body, String link) {
		String greeting = recipientName == null || recipientName.isBlank() ? "Hello" : "Hello " + recipientName;
		String actionUrl = link == null || link.isBlank()
				? "https://www.elevateym.org/learner"
				: "https://www.elevateym.org" + (link.startsWith("/") ? link : "/" + link);

		return """
				<!DOCTYPE html>
				<html lang="en">
				<head><meta charset="UTF-8" /><meta name="viewport" content="width=device-width, initial-scale=1.0"/></head>
				<body style="margin:0;padding:24px;background:#f8fafc;font-family:Arial,Helvetica,sans-serif;color:#0f172a;">
				  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:520px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:12px;">
				    <tr><td style="padding:28px;">
				      <p style="margin:0 0 16px;font-size:14px;color:#475569;">%s,</p>
				      <h1 style="margin:0 0 12px;font-size:20px;line-height:1.3;">%s</h1>
				      <p style="margin:0 0 24px;font-size:15px;line-height:1.5;color:#334155;">%s</p>
				      <a href="%s" style="display:inline-block;background:#0f172a;color:#ffffff;text-decoration:none;padding:12px 24px;border-radius:999px;font-size:14px;font-weight:bold;">Open eLEvate</a>
				      <p style="margin:24px 0 0;font-size:12px;color:#94a3b8;">You can turn these emails off under Security in your learner settings.</p>
				    </td></tr>
				  </table>
				</body>
				</html>
				""".formatted(greeting, title, body == null ? "" : body, actionUrl);
	}

	public void sendMagicLinkEmail(String toEmail, String studentName, String token) {
		String magicLinkUrl = "https://www.elevateym.org/api/v1/auth/magic-link/verify?token=" + token;
		sendEmail(toEmail, "✨ Your Magic Link Login – Elevate",
				buildMagicLinkEmailBody(studentName, magicLinkUrl), "magic link email");
	}

	private String buildSetPasswordEmailBody(String studentName, String setupUrl) {
		return """
		        <!DOCTYPE html>
		        <html lang="en">
		        <head>
		            <meta charset="UTF-8" />
		            <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
		            <meta http-equiv="X-UA-Compatible" content="IE=edge"/>
		            <title>Set Your Password – Elevate Learning Management System</title>
		
		            <style>
		                * {
		                    margin: 0;
		                    padding: 0;
		                    box-sizing: border-box;
		                }
		
		                body {
		                    font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;
		                    background-color: #f0f4f8;
		                    padding: 40px 20px;
		                    color: #333;
		                }
		
		                .wrapper {
		                    max-width: 640px;
		                    margin: 0 auto;
		                }
		
		                .card {
		                    background: #ffffff;
		                    border-radius: 16px;
		                    overflow: hidden;
		                    box-shadow: 0 10px 30px rgba(0,0,0,0.08);
		                }
		
		                .header {
		                    background: linear-gradient(135deg, #1a73e8 0%%, #0d47a1 100%%);
		                    padding: 40px;
		                    text-align: center;
		                    color: white;
		                }
		
		                .logo {
		                    font-size: 28px;
		                    font-weight: 800;
		                    letter-spacing: 1px;
		                }
		
		                .logo span {
		                    color: #90caf9;
		                }
		
		                .tagline {
		                    font-size: 13px;
		                    margin-top: 6px;
		                    color: #bbdefb;
		                }
		
		                .body {
		                    padding: 40px;
		                }
		
		                .greeting {
		                    font-size: 22px;
		                    font-weight: 700;
		                    margin-bottom: 12px;
		                    color: #1a1a2e;
		                }
		
		                .message {
		                    font-size: 15px;
		                    line-height: 1.7;
		                    color: #555;
		                    margin-bottom: 30px;
		                }
		
		                .btn-container {
		                    text-align: center;
		                    margin: 30px 0;
		                }
		
		                .btn {
		                    display: inline-block;
		                    padding: 14px 40px;
		                    background: linear-gradient(135deg, #1a73e8 0%%, #0d47a1 100%%);
		                    color: #fff;
		                    text-decoration: none;
		                    font-size: 15px;
		                    font-weight: 700;
		                    border-radius: 50px;
		                    box-shadow: 0 6px 18px rgba(26,115,232,0.3);
		                }
		
		                .link-box {
		                    background: #f5f5f5;
		                    border: 1px solid #e0e0e0;
		                    padding: 14px;
		                    border-radius: 8px;
		                    word-break: break-all;
		                    font-size: 12px;
		                    margin-top: 20px;
		                }
		
		                .link-box a {
		                    color: #1a73e8;
		                    text-decoration: none;
		                }
		
		                .warning {
		                    background: #fff8e1;
		                    border-left: 4px solid #f9a825;
		                    padding: 14px;
		                    border-radius: 6px;
		                    font-size: 13px;
		                    color: #795548;
		                    margin-top: 25px;
		                }
		
		                .footer {
		                    background: #f8f9fa;
		                    text-align: center;
		                    padding: 24px;
		                    font-size: 12px;
		                    color: #9e9e9e;
		                    border-top: 1px solid #eee;
		                }
		
		                .footer .brand {
		                    font-weight: 700;
		                    color: #1a73e8;
		                }
		            </style>
		        </head>
		
		        <body>
		            <div class="wrapper">
		                <div class="card">
		
		                    <!-- HEADER -->
		                    <div class="header">
		                        <div class="logo">Elevate<span>Tech</span></div>
		                        <div class="tagline">Secure Account Setup</div>
		                    </div>
		
		                    <!-- BODY -->
		                    <div class="body">
		
		                        <div class="greeting">Hello, %s 👋</div>
		
		                        <div class="message">
		                            Welcome to the Elevate platform. Your account has been successfully created.
		                            To complete your onboarding, you must set your password.
		                        </div>
		
		                        <div class="message">
		                            Click the button below to securely set your password and activate your account.
		                            This link is valid for <strong>5 minutes</strong>.
		                        </div>
		
		                        <!-- BUTTON -->
		                        <div class="btn-container">
		                            <a href="%s" class="btn">🔐 Set Your Password</a>
		                        </div>
		
		                        <!-- FALLBACK LINK -->
		                        <div class="link-box">
		                            If the button doesn’t work, copy and paste this link:
		                            <br/><br/>
		                            <a href="%s">%s</a>
		                        </div>
		
		                        <!-- WARNING -->
		                        <div class="warning">
		                            ⚠️ <strong>Security Notice:</strong> This link is unique to your account.
		                            Do not share it with anyone. If you did not request this, you can safely ignore this email.
		                        </div>
		
		                    </div>
		
		                    <!-- FOOTER -->
		                    <div class="footer">
		                        © 2026 <span class="brand">Elevate</span> — All rights reserved.<br/>
		                        This is an automated message, please do not reply.
		                    </div>
		
		                </div>
		            </div>
		        </body>
		        </html>
		    """.formatted(studentName, setupUrl, setupUrl, setupUrl);
	}

	public void sendSetPasswordEmail(String toEmail, String studentName, String token) {
		String setupUrl = frontendBaseUrl + "/api/v1/auth/create-password?token=" + token;
		sendEmail(toEmail, "🔐 Set Your Password – Elevate",
				buildSetPasswordEmailBody(studentName, setupUrl), "set-password email");
	}

	private String buildMagicLinkEmailBody(String studentName, String magicLinkUrl) {
		return """
					                <!DOCTYPE html>
					                <html lang="en">
					                <head>
					                    <meta charset="UTF-8" />
					                    <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
					                    <meta http-equiv="X-UA-Compatible" content="IE=edge"/>
					                    <title>Magic Link Login – Elevate</title>
					                    <style>
					                        * { margin: 0; padding: 0; box-sizing: border-box; }
					                        body {
					                            font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;
					                            background-color: #f0f4f8;
					                            padding: 40px 20px;
					                            color: #333333;
					                        }
					                        .wrapper { max-width: 620px; margin: 0 auto; }
					                        .card { background-color: #ffffff; border-radius: 16px; overflow: hidden; box-shadow: 0 8px 30px rgba(0,0,0,0.08); }
					                        .header {
					                            background: linear-gradient(135deg, #6a11cb 0%%, #2575fc 100%%);
					                            padding: 40px 40px 32px;
					                            text-align: center;
					                        }
					                        .header .logo { font-size: 28px; font-weight: 800; color: #ffffff; letter-spacing: 1px; }
					                        .header .logo span { color: #ce93d8; }
					                        .header .tagline { color: #e1bee7; font-size: 13px; margin-top: 6px; }
					                        .header .icon { font-size: 52px; margin-top: 20px; }
					                        .body { padding: 40px; }
					                        .greeting { font-size: 22px; font-weight: 700; color: #1a1a2e; margin-bottom: 12px; }
					                        .message { font-size: 15px; color: #555555; line-height: 1.7; margin-bottom: 32px; }
					                        .btn-container { text-align: center; margin: 32px 0; }
					                        .btn-magic {
					                            display: inline-block;
					                            background: linear-gradient(135deg, #6a11cb 0%%, #2575fc 100%%);
					                            color: #ffffff; text-decoration: none; font-size: 16px;
					                            font-weight: 700; padding: 16px 40px; border-radius: 50px;
					                            letter-spacing: 0.5px; box-shadow: 0 4px 20px rgba(106,17,203,0.35);
					                        }
					                        .timer-badge {
					                            display: inline-block; background-color: #fce4ec; color: #c62828;
					                            font-size: 13px; font-weight: 600; padding: 6px 16px;
					                            border-radius: 50px; margin-top: 14px;
					                        }
					                        .url-box {
					                            background-color: #f5f5f5; border: 1px solid #e0e0e0;
					                            border-radius: 8px; padding: 14px 18px; margin: 24px 0; word-break: break-all;
					                        }
					                        .url-box p { font-size: 11px; color: #9e9e9e; margin-bottom: 6px; text-transform: uppercase; letter-spacing: 1px; font-weight: 600; }
					                        .url-box a { font-size: 12px; color: #2575fc; text-decoration: none; word-break: break-all; }
					                        .divider { height: 1px; background: linear-gradient(to right, transparent, #e0e0e0, transparent); margin: 28px 0; }
					                        .info-box { background-color: #fff8e1; border-left: 4px solid #f9a825; border-radius: 6px; padding: 14px 18px; margin-bottom: 28px; }
					                        .info-box p { font-size: 13px; color: #795548; line-height: 1.6; }
					                        .footer { background-color: #f8f9fa; padding: 24px 40px; text-align: center; border-top: 1px solid #eeeeee; }
					                        .footer p { font-size: 12px; color: #9e9e9e; line-height: 1.8; }
					                        .footer .brand { font-weight: 700; color: #6a11cb; }
					                        .footer .links { margin-top: 10px; }
					                        .footer .links a { color: #6a11cb; text-decoration: none; font-size: 12px; margin: 0 8px; }
					                    </style>
					                </head>
					                <body>
					                    <div class="wrapper">
					                        <div class="card">
					                            <div class="header">
					                                <div class="logo"><span>Elevate</span></div>></div>
					                                <div class="tagline">Elevate Management Platform</div>
					                                <div class="icon">✨</div>
					                            </div>
					                            <div class="body">
					                                <p class="greeting">Hello, %s 👋</p>
					                                <p class="message">
					                                    You requested a <strong>Magic Link</strong> to sign in to your LeedTech
					                                    account. Click the button below to log in instantly — no password required.
					                                    This link is valid for <strong>50 minutes</strong> and can only be used once.
					                                </p>
					                                <div class="btn-container">
					                                    <a href="%s" class="btn-magic">✨ &nbsp; Login with Magic Link</a>
					                                    <br/>
					                                    <span class="timer-badge">⏱ Expires in 5 minutes</span>
					                                </div>
					                                <div class="url-box">
					                                    <p>Or copy and paste this link into your browser</p>
					                                    <a href="%s">%s</a>
					                                </div>
					                                <div class="divider"></div>
					                                <div class="info-box">
					                                    <p>⚠️ <strong>Security Notice:</strong> This link grants immediate access to
					                                    your LeedTech account. Never forward this email or share this link with anyone.
					                                    If you did not request this login, please ignore this email — your account remains secure.</p>
					                                </div>
					                                <p style="font-size: 13px; color: #9e9e9e; text-align: center;">
					                                    Didn't request this? You can safely ignore this email.
					                                </p>
					                            </div>
					                            <div class="footer">
					                                <p>© 2026 <span class="brand">Elevate</span> — Management Platform<br/>
					                                This is an automated message. Please do not reply to this email.</p>
					                                <div class="links">
					                                    <a href="#">Privacy Policy</a>
					                                    <a href="#">Terms of Service</a>
					                                    <a href="#">Support</a>
					                                </div>
					                            </div>
					                        </div>
					                    </div>
					                </body>
					                </html>
					                """.formatted(studentName, magicLinkUrl, magicLinkUrl, magicLinkUrl);
	}

	public void sendPasswordResetEmail(String toEmail, String studentName, String token) {
		String resetUrl = frontendBaseUrl + "/reset-password?token=" + token;
		sendEmail(toEmail, "🔐 Reset Your Password – Elevate",
				buildPasswordResetLinkEmailBody(studentName, resetUrl), "password reset email");
	}

	private String buildPasswordResetLinkEmailBody(String studentName, String resetUrl) {
		return """
		        <!DOCTYPE html>
		        <html lang="en">
		        <head>
		            <meta charset="UTF-8"/>
		            <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
		            <title>Reset Your Password – Elevate</title>
		        </head>
		        <body style="margin:0;padding:0;background-color:#eef2f7;font-family:'Segoe UI',Tahoma,Geneva,Verdana,sans-serif;">
		
		            <!-- OUTER WRAPPER -->
		            <table width="100%%" cellpadding="0" cellspacing="0" border="0"
		                   style="background-color:#eef2f7;padding:48px 20px;">
		                <tr>
		                    <td align="center">
		
		                        <!-- CARD -->
		                        <table width="620" cellpadding="0" cellspacing="0" border="0"
		                               style="background-color:#ffffff;border-radius:20px;
		                                      box-shadow:0 12px 40px rgba(0,0,0,0.10);overflow:hidden;">
		
		                            <!-- ── HEADER ── -->
		                            <tr>
		                                <td align="center"
		                                    style="background:linear-gradient(135deg,#1565c0 0%%,#0d47a1 100%%);
		                                           padding:44px 40px 36px;">
		                                    <p style="margin:0;font-size:30px;font-weight:900;color:#ffffff;
		                                              letter-spacing:1.5px;text-transform:uppercase;">
		                                        Elevate<span style="color:#90caf9;">LMS</span>
		                                    </p>
		                                    <p style="margin:8px 0 0;font-size:13px;color:#bbdefb;letter-spacing:0.5px;">
		                                        Secure Password Recovery
		                                    </p>
		                                    <p style="margin:20px 0 0;font-size:52px;">🛡️</p>
		                                </td>
		                            </tr>
		
		                            <!-- ── BODY ── -->
		                            <tr>
		                                <td style="padding:44px 40px;">
		
		                                    <!-- Greeting -->
		                                    <p style="margin:0 0 14px;font-size:23px;font-weight:700;color:#0d1b2a;">
		                                        Hello, %s 👋
		                                    </p>
		
		                                    <!-- Intro -->
		                                    <p style="margin:0 0 32px;font-size:15px;color:#555555;line-height:1.75;">
		                                        We received a request to <strong>reset the password</strong> for your
		                                        Elevate account. Click the button below to set a new password.
		                                        This link is valid for <strong>5 minutes</strong> and
		                                        can only be used <strong>once</strong>.
		                                    </p>
		
		                                    <!-- ── RESET BUTTON CARD ── -->
		                                    <table width="100%%" cellpadding="0" cellspacing="0" border="0"
		                                           style="background:linear-gradient(135deg,#e3f2fd 0%%,#e8eaf6 100%%);
		                                                  border:1.5px solid #90caf9;border-radius:14px;
		                                                  margin-bottom:36px;">
		                                        <tr>
		                                            <td align="center" style="padding:32px 28px;">
		
		                                                <p style="margin:0 0 20px;font-size:11px;font-weight:700;
		                                                          color:#1565c0;text-transform:uppercase;letter-spacing:2.5px;">
		                                                    🔐 &nbsp; Password Reset
		                                                </p>
		
		                                                <!-- CTA Button -->
		                                                <table cellpadding="0" cellspacing="0" border="0">
		                                                    <tr>
		                                                        <td align="center"
		                                                            style="background:linear-gradient(135deg,#1a73e8 0%%,#0d47a1 100%%);
		                                                                   border-radius:50px;
		                                                                   box-shadow:0 6px 20px rgba(26,115,232,0.38);">
		                                                            <a href="%s"
		                                                               style="display:inline-block;padding:16px 48px;
		                                                                      color:#ffffff;font-size:16px;font-weight:700;
		                                                                      text-decoration:none;letter-spacing:0.4px;
		                                                                      border-radius:50px;">
		                                                                Reset My Password
		                                                            </a>
		                                                        </td>
		                                                    </tr>
		                                                </table>
		
		                                                <!-- Expiry badge -->
		                                                <p style="margin:18px 0 0;">
		                                                    <span style="display:inline-block;
		                                                                 background-color:#fff3e0;color:#e65100;
		                                                                 font-size:12px;font-weight:600;
		                                                                 padding:5px 16px;border-radius:50px;
		                                                                 border:1px solid #ffcc80;">
		                                                        ⏱ &nbsp; Link expires in 5 minutes
		                                                    </span>
		                                                </p>
		
		                                            </td>
		                                        </tr>
		                                    </table>
		
		                                    <!-- ── HOW IT WORKS ── -->
		                                    <p style="margin:0 0 14px;font-size:14px;font-weight:700;color:#0d1b2a;">
		                                        How to reset your password:
		                                    </p>
		
		                                    <!-- Step 1 -->
		                                    <table width="100%%" cellpadding="0" cellspacing="0" border="0"
		                                           style="margin-bottom:12px;">
		                                        <tr>
		                                            <td width="36" valign="top">
		                                                <div style="width:28px;height:28px;
		                                                            background:linear-gradient(135deg,#1a73e8,#0d47a1);
		                                                            border-radius:50%%;text-align:center;
		                                                            line-height:28px;font-size:13px;
		                                                            font-weight:700;color:#ffffff;">
		                                                    1
		                                                </div>
		                                            </td>
		                                            <td style="font-size:14px;color:#555555;line-height:1.6;padding-top:4px;">
		                                                Click the <strong>Reset My Password</strong> button above.
		                                            </td>
		                                        </tr>
		                                    </table>
		
		                                    <!-- Step 2 -->
		                                    <table width="100%%" cellpadding="0" cellspacing="0" border="0"
		                                           style="margin-bottom:12px;">
		                                        <tr>
		                                            <td width="36" valign="top">
		                                                <div style="width:28px;height:28px;
		                                                            background:linear-gradient(135deg,#1a73e8,#0d47a1);
		                                                            border-radius:50%%;text-align:center;
		                                                            line-height:28px;font-size:13px;
		                                                            font-weight:700;color:#ffffff;">
		                                                    2
		                                                </div>
		                                            </td>
		                                            <td style="font-size:14px;color:#555555;line-height:1.6;padding-top:4px;">
		                                                Enter and confirm your new password on the reset page.
		                                            </td>
		                                        </tr>
		                                    </table>
		
		                                    <!-- Step 3 -->
		                                    <table width="100%%" cellpadding="0" cellspacing="0" border="0"
		                                           style="margin-bottom:36px;">
		                                        <tr>
		                                            <td width="36" valign="top">
		                                                <div style="width:28px;height:28px;
		                                                            background:linear-gradient(135deg,#1a73e8,#0d47a1);
		                                                            border-radius:50%%;text-align:center;
		                                                            line-height:28px;font-size:13px;
		                                                            font-weight:700;color:#ffffff;">
		                                                    3
		                                                </div>
		                                            </td>
		                                            <td style="font-size:14px;color:#555555;line-height:1.6;padding-top:4px;">
		                                                Log in to Elevate with your new credentials.
		                                            </td>
		                                        </tr>
		                                    </table>
		
		                                    <!-- ── FALLBACK URL ── -->
		                                    <table width="100%%" cellpadding="0" cellspacing="0" border="0"
		                                           style="background-color:#f8f9fa;border:1px solid #e0e0e0;
		                                                  border-radius:10px;margin-bottom:32px;">
		                                        <tr>
		                                            <td style="padding:16px 20px;">
		                                                <p style="margin:0 0 8px;font-size:11px;font-weight:700;
		                                                          color:#9e9e9e;text-transform:uppercase;letter-spacing:1.5px;">
		                                                    Button not working? Copy and paste this link into your browser
		                                                </p>
		                                                <a href="%s"
		                                                   style="font-size:12px;color:#1a73e8;
		                                                          text-decoration:none;word-break:break-all;line-height:1.6;">
		                                                    %s
		                                                </a>
		                                            </td>
		                                        </tr>
		                                    </table>
		
		                                    <!-- ── DIVIDER ── -->
		                                    <table width="100%%" cellpadding="0" cellspacing="0" border="0"
		                                           style="margin:28px 0;">
		                                        <tr>
		                                            <td style="height:1px;background-color:#dee2e6;font-size:0;line-height:0;">
		                                                &nbsp;
		                                            </td>
		                                        </tr>
		                                    </table>
		
		                                    <!-- ── SECURITY NOTICE ── -->
		                                    <table width="100%%" cellpadding="0" cellspacing="0" border="0"
		                                           style="background-color:#fff8e1;border-left:4px solid #f59e0b;
		                                                  border-radius:8px;margin-bottom:28px;">
		                                        <tr>
		                                            <td style="padding:16px 20px;font-size:13px;
		                                                       color:#6d4c41;line-height:1.7;">
		                                                ⚠️ <strong>Security Notice:</strong> If you did not request a
		                                                password reset, you can safely ignore this email — your account
		                                                remains completely secure. Never share this link with anyone,
		                                                including Elevate support staff. It expires automatically
		                                                after 5 minutes.
		                                            </td>
		                                        </tr>
		                                    </table>
		
		                                    <p style="margin:0;font-size:13px;color:#9e9e9e;text-align:center;">
		                                        Didn't request this? No action is needed — your account is safe.
		                                    </p>
		
		                                </td>
		                            </tr>
		
		                            <!-- ── FOOTER ── -->
		                            <tr>
		                                <td align="center"
		                                    style="background-color:#f8f9fa;padding:26px 40px;
		                                           border-top:1px solid #eeeeee;">
		                                    <p style="margin:0;font-size:12px;color:#9e9e9e;line-height:1.9;">
		                                        © 2026 <strong style="color:#1a73e8;">Elevate</strong>
		                                        — Learning Management Platform<br/>
		                                        This is an automated message. Please do not reply to this email.
		                                    </p>
		                                    <p style="margin:10px 0 0;">
		                                        <a href="#" style="color:#1a73e8;text-decoration:none;
		                                                           font-size:12px;margin:0 8px;">Privacy Policy</a>
		                                        <a href="#" style="color:#1a73e8;text-decoration:none;
		                                                           font-size:12px;margin:0 8px;">Terms of Service</a>
		                                        <a href="#" style="color:#1a73e8;text-decoration:none;
		                                                           font-size:12px;margin:0 8px;">Support</a>
		                                    </p>
		                                </td>
		                            </tr>
		
		                        </table>
		                        <!-- END CARD -->
		
		                    </td>
		                </tr>
		            </table>
		
		        </body>
		        </html>
		    """.formatted(studentName, resetUrl, resetUrl, resetUrl);
	}
}