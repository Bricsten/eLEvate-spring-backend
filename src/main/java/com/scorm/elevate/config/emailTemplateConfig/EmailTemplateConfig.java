package com.scorm.elevate.config.emailTemplateConfig;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import java.security.SecureRandom;
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailTemplateConfig {

		private final JavaMailSender mailSender;
		
		@Value("${mailtrap.from-email}")
		private String fromEmail;
		
		@Value("${mailtrap.from-name}")
		private String fromName;
		
		public String generateOtp() {
			SecureRandom random = new SecureRandom();
			return String.valueOf(100000 + random.nextInt(900000));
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
			try {
				MimeMessage message = mailSender.createMimeMessage();
				MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
				
				helper.setFrom(fromEmail, fromName);
				helper.setTo(toEmail);
				helper.setSubject("You're invited to join Elevate");
				helper.setText(buildInvitationHtml(inviteUrl), true);
				
				mailSender.send(message);
				
			} catch (Exception ex) {
				throw new BadRequestException("Failed to send invitation to: " + toEmail, ex);
			}
		}
		
		public void sendMagicLinkEmail(String toEmail, String studentName, String token) {
			try {
				String magicLinkUrl = "http://localhost:3000/api/v1/auth/magic-link/verify?token=" + token;
				
				MimeMessage message = mailSender.createMimeMessage();
				MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
				
				helper.setFrom(fromEmail, fromName);
				helper.setTo(toEmail);
				helper.setSubject("✨ Your Magic Link Login – Elevate");
				helper.setText(buildMagicLinkEmailBody(studentName, magicLinkUrl), true);
				
				mailSender.send(message);
				log.info("Magic link email sent to {}", toEmail);
				
			} catch (Exception e) {
				log.error("Failed to send magic link email to {}: {}", toEmail, e.getMessage());
				throw new BadRequestException("Failed to send magic link email", e);
			}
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
		try {
			
			String setupUrl = "https://localhost:/api/v1/auth/create-password?token=" + token;
			
			MimeMessage message = mailSender.createMimeMessage();
			MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
			
			helper.setFrom(fromEmail, fromName);
			helper.setTo(toEmail);
			helper.setSubject("🔐 Set Your Password – Elevate");
			helper.setText(buildSetPasswordEmailBody(studentName, setupUrl), true);
			
			mailSender.send(message);
			
			log.info("Set-password email sent to {}", toEmail);
			
		} catch (Exception e) {
			log.error("Failed to send set-password email to {}: {}", toEmail, e.getMessage());
			throw new BadRequestException("Failed to send set-password email", e);
		}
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
		
		public void sendPasswordResetOtpEmail(String toEmail, String studentName, String otpCode) {
			try {
				MimeMessage message = mailSender.createMimeMessage();
				MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
				
				helper.setFrom(fromEmail, fromName);
				helper.setTo(toEmail);
				helper.setSubject("🔑 Password Reset OTP – Elevate");
				helper.setText(buildPasswordResetEmailBody(studentName, otpCode), true);
				
				mailSender.send(message);
				log.info("Password reset OTP email sent to {}", toEmail);
				
			} catch (Exception e) {
				log.error("Failed to send password reset email to {}: {}", toEmail, e.getMessage());
				throw new BadRequestException("Failed to send password reset email", e);
			}
		}
		
		private String buildPasswordResetEmailBody(String studentName, String otpCode) {
			return """
					            <!DOCTYPE html>
					            <html lang="en">
					            <head>
					                <meta charset="UTF-8" />
					                <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
					                <title>Password Reset – Elevate</title>
					                <style>
					                    * { margin: 0; padding: 0; box-sizing: border-box; }
					                    body {
					                        font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;
					                        background-color: #f0f4f8;
					                        padding: 40px 20px;
					                        color: #333333;
					                    }
					                    .wrapper { max-width: 620px; margin: 0 auto; }
					                    .card {
					                        background-color: #ffffff;
					                        border-radius: 16px;
					                        overflow: hidden;
					                        box-shadow: 0 8px 30px rgba(0, 0, 0, 0.08);
					                    }
					                    .header {
					                        background: linear-gradient(135deg, #e53935 0%%, #b71c1c 100%%);
					                        padding: 40px 40px 32px;
					                        text-align: center;
					                    }
					                    .header .logo { font-size: 28px; font-weight: 800; color: #ffffff; letter-spacing: 1px; }
					                    .header .logo span { color: #ef9a9a; }
					                    .header .tagline { color: #ffcdd2; font-size: 13px; margin-top: 6px; }
					                    .header .icon { font-size: 52px; margin-top: 20px; }
					                    .body { padding: 40px; }
					                    .greeting { font-size: 22px; font-weight: 700; color: #1a1a2e; margin-bottom: 12px; }
					                    .message { font-size: 15px; color: #555555; line-height: 1.7; margin-bottom: 32px; }
					                    .otp-section {
					                        background: linear-gradient(135deg, #ffebee 0%%, #fce4ec 100%%);
					                        border: 2px dashed #e53935;
					                        border-radius: 12px;
					                        padding: 28px;
					                        text-align: center;
					                        margin-bottom: 32px;
					                    }
					                    .otp-label { font-size: 12px; font-weight: 600; color: #e53935; text-transform: uppercase; letter-spacing: 2px; margin-bottom: 12px; }
					                    .otp-code { font-size: 48px; font-weight: 900; color: #b71c1c; letter-spacing: 12px; font-family: 'Courier New', monospace; }
					                    .otp-timer { margin-top: 12px; font-size: 13px; color: #e53935; font-weight: 600; }
					                    .divider { height: 1px; background: linear-gradient(to right, transparent, #e0e0e0, transparent); margin: 28px 0; }
					                    .info-box { background-color: #fff8e1; border-left: 4px solid #f9a825; border-radius: 6px; padding: 14px 18px; margin-bottom: 28px; }
					                    .info-box p { font-size: 13px; color: #795548; line-height: 1.6; }
					                    .footer { background-color: #f8f9fa; padding: 24px 40px; text-align: center; border-top: 1px solid #eeeeee; }
					                    .footer p { font-size: 12px; color: #9e9e9e; line-height: 1.8; }
					                    .footer .brand { font-weight: 700; color: #e53935; }
					                    .footer .links { margin-top: 10px; }
					                    .footer .links a { color: #e53935; text-decoration: none; font-size: 12px; margin: 0 8px; }
					                </style>
					            </head>
					            <body>
					                <div class="wrapper">
					                    <div class="card">
					                        <div class="header">
					                            <div class="logo">Elevate<span>Tech</span></div>
					                            <div class="tagline">Elevate Management Platform</div>
					                            <div class="icon">🔑</div>
					                        </div>
					                        <div class="body">
					                            <p class="greeting">Hello, %s 👋</p>
					                            <p class="message">
					                                We received a request to <strong>reset your password</strong> on the
					                                Elevate Student Management Platform. Use the OTP below to proceed.
					                                This code is valid for <strong>5 minutes</strong>.
					                            </p>
					                            <div class="otp-section">
					                                <div class="otp-label">🔑 Password Reset Code</div>
					                                <div class="otp-code">%s</div>
					                                <div class="otp-timer">⏱ Expires in 5 minutes</div>
					                            </div>
					                            <div class="info-box">
					                                <p>⚠️ <strong>Security Notice:</strong> If you did not request a password
					                                reset, please ignore this email and secure your account immediately.
					                                Never share this code with anyone — including Elevate staff.</p>
					                            </div>
					                            <div class="divider"></div>
					                            <p style="font-size: 13px; color: #9e9e9e; text-align: center;">
					                                Didn't request this? You can safely ignore this email. Your account remains secure.
					                            </p>
					                        </div>
					                        <div class="footer">
					                            <p>© 2026 <span class="brand">Elevate</span> —Management Platform<br/>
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
					            """.formatted(studentName, otpCode);
		}
}