package com.construction.construction_management.otp;

import com.construction.construction_management.entity.OtpPurpose;
import com.construction.construction_management.exception.BadRequestException;
import com.construction.construction_management.exception.OtpDeliveryException;
import com.construction.construction_management.util.Identifier;
import jakarta.annotation.PostConstruct;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Delivers an OTP. How it is delivered is decided purely by configuration:
 *   otp.delivery.phone = DISABLED | SMS | CONSOLE   (SMS uses MSG91; email is free)
 *   otp.delivery.email = EMAIL | CONSOLE
 * Email is the default because it is free. CONSOLE prints the code in the server log
 * and is for development only.
 */
@Component
public class OtpDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OtpDispatcher.class);

    private final String phoneMode;
    private final String emailMode;
    private final String mailFrom;
    private final String msg91AuthKey;
    private final String msg91TemplateId;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final RestClient restClient = RestClient.create();

    public OtpDispatcher(@Value("${otp.delivery.phone:DISABLED}") String phoneMode,
                         @Value("${otp.delivery.email:CONSOLE}") String emailMode,
                         @Value("${otp.mail.from:no-reply@localhost}") String mailFrom,
                         @Value("${otp.sms.msg91.auth-key:}") String msg91AuthKey,
                         @Value("${otp.sms.msg91.template-id:}") String msg91TemplateId,
                         ObjectProvider<JavaMailSender> mailSender) {
        this.phoneMode = phoneMode.trim().toUpperCase();
        this.emailMode = emailMode.trim().toUpperCase();
        this.mailFrom = mailFrom;
        this.msg91AuthKey = msg91AuthKey;
        this.msg91TemplateId = msg91TemplateId;
        this.mailSender = mailSender;
    }

    @PostConstruct
    void logConfiguration() {
        log.info("OTP delivery -> phone: {}, email: {}", phoneMode, emailMode);
        if ("CONSOLE".equals(phoneMode) || "CONSOLE".equals(emailMode)) {
            log.warn("OTP CONSOLE delivery is ON: codes are printed in this log. Use it for development only.");
        }
    }

    public void send(Identifier to, OtpPurpose purpose, String code, int expiryMinutes) {
        if (to.email()) {
            if ("EMAIL".equals(emailMode)) {
                sendEmail(to.value(), purpose, code, expiryMinutes);
            } else if ("CONSOLE".equals(emailMode)) {
                printToConsole(to, purpose, code);
            } else {
                throw new OtpDeliveryException("Email OTP delivery is not configured");
            }
        } else {
            if ("SMS".equals(phoneMode)) {
                sendSms(to.value(), code, expiryMinutes);
            } else if ("CONSOLE".equals(phoneMode)) {
                printToConsole(to, purpose, code);
            } else if ("DISABLED".equals(phoneMode)) {
                throw new BadRequestException(
                        "Phone OTP is not enabled. Please use the email address on your account.");
            } else {
                throw new OtpDeliveryException("Phone OTP delivery is not configured");
            }
        }
    }

    private void printToConsole(Identifier to, OtpPurpose purpose, String code) {
        log.warn("[DEV OTP] {} for {} -> {}", purpose, to.value(), code);
    }

    // ---------------- Email (SMTP) ----------------
    private void sendEmail(String to, OtpPurpose purpose, String code, int expiryMinutes) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            throw new OtpDeliveryException("Email delivery is switched on but SMTP is not configured (spring.mail.*)");
        }
        try {
            String subject = getSubject(purpose, code);
            String plainText = getPlainText(purpose, code, expiryMinutes);
            String htmlText = getHtml(purpose, code, expiryMinutes);

            MimeMessage mimeMessage = null;
            try {
                mimeMessage = sender.createMimeMessage();
            } catch (Exception ex) {
                log.debug("createMimeMessage returned null or threw exception; falling back to SimpleMailMessage: {}", ex.getMessage());
            }

            if (mimeMessage != null) {
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
                try {
                    helper.setFrom(new InternetAddress(mailFrom, "BuildTrack"));
                } catch (Exception ignored) {
                    helper.setFrom(mailFrom);
                }
                helper.setTo(to);
                helper.setSubject(subject);
                helper.setText(plainText, htmlText);
                sender.send(mimeMessage);
            } else {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setFrom(mailFrom);
                msg.setTo(to);
                msg.setSubject(subject);
                msg.setText(plainText);
                sender.send(msg);
            }
        } catch (Exception e) {
            log.error("Failed to send OTP email to {}", to, e);
            throw new OtpDeliveryException("Could not send the email right now. Please try again.", e);
        }
    }

    private String getSubject(OtpPurpose purpose, String code) {
        return switch (purpose) {
            case REGISTER -> "Verify your BuildTrack account: " + code;
            case LOGIN -> "BuildTrack sign-in code: " + code;
            case RESET_PASSWORD -> "Reset your BuildTrack password: " + code;
            case EMAIL_VERIFY -> "Verify your BuildTrack email: " + code;
        };
    }

    private String getPlainText(OtpPurpose purpose, String code, int expiryMinutes) {
        return switch (purpose) {
            case REGISTER -> "Welcome to BuildTrack!\n\n"
                    + "Your verification code is: " + code + "\n\n"
                    + "It is valid for " + expiryMinutes + " minutes. Do not share it with anyone.\n\n"
                    + "If you did not request this, you can safely ignore this email.";
            case LOGIN -> "Your BuildTrack sign-in code is: " + code + "\n\n"
                    + "It is valid for " + expiryMinutes + " minutes. Do not share it with anyone.\n\n"
                    + "Security Notice: If you did not request this code, someone may be attempting to access your account.";
            case RESET_PASSWORD -> "Your password reset code is: " + code + "\n\n"
                    + "It is valid for " + expiryMinutes + " minutes. Do not share it with anyone.\n\n"
                    + "Security Notice: If you did not request a password reset, you can safely ignore this email.";
            case EMAIL_VERIFY -> "Your email verification code is: " + code + "\n\n"
                    + "It is valid for " + expiryMinutes + " minutes. Do not share it with anyone.";
        };
    }

    private String getHtml(OtpPurpose purpose, String code, int expiryMinutes) {
        String heading;
        String intro;
        String securityNote;

        switch (purpose) {
            case REGISTER -> {
                heading = "Verify your email address";
                intro = "Thank you for joining BuildTrack. Please use the verification code below to confirm your email and complete your registration:";
                securityNote = "Never share this code with anyone. BuildTrack employees will never ask for your code.";
            }
            case LOGIN -> {
                heading = "Sign-in Verification";
                intro = "We received a sign-in request for your BuildTrack account. Enter the verification code below to proceed:";
                securityNote = "Never share this code with anyone. If you did not make this request, someone may have entered your email by mistake.";
            }
            case RESET_PASSWORD -> {
                heading = "Reset your password";
                intro = "We received a request to reset the password for your BuildTrack account. Enter the code below to choose a new password:";
                securityNote = "If you did not request a password reset, you can safely disregard this email. Your password will remain unchanged.";
            }
            case EMAIL_VERIFY -> {
                heading = "Confirm email change";
                intro = "You recently requested to update the email address on your BuildTrack account. Enter the verification code below to confirm:";
                securityNote = "Never share this code with anyone.";
            }
            default -> {
                heading = "Your verification code";
                intro = "Use the verification code below to complete your action:";
                securityNote = "Never share this code with anyone.";
            }
        }

        String template = """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>BuildTrack Verification</title>
                </head>
                <body style="margin: 0; padding: 0; background-color: #f8fafc; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; color: #334155;">
                  <table role="presentation" border="0" cellpadding="0" cellspacing="0" width="100%" style="background-color: #f8fafc; padding: 32px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" border="0" cellpadding="0" cellspacing="0" width="100%" style="max-width: 520px; background-color: #ffffff; border-radius: 12px; border: 1px solid #e2e8f0; box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.05); overflow: hidden;">
                          <!-- Header -->
                          <tr>
                            <td style="background-color: #0f172a; padding: 24px 32px; text-align: left;">
                              <table role="presentation" border="0" cellpadding="0" cellspacing="0">
                                <tr>
                                  <td style="vertical-align: middle;">
                                    <div style="background-color: #f59e0b; width: 32px; height: 32px; border-radius: 8px; text-align: center; line-height: 32px; font-weight: bold; color: #0f172a; font-size: 18px; margin-right: 12px;">B</div>
                                  </td>
                                  <td style="vertical-align: middle;">
                                    <span style="font-size: 20px; font-weight: 700; color: #ffffff; letter-spacing: -0.5px;">BuildTrack</span>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <!-- Body Content -->
                          <tr>
                            <td style="padding: 32px;">
                              <h2 style="margin: 0 0 12px; font-size: 20px; font-weight: 600; color: #0f172a;">{{heading}}</h2>
                              <p style="margin: 0 0 24px; font-size: 15px; line-height: 1.5; color: #475569;">
                                {{intro}}
                              </p>
                              
                              <!-- OTP Box -->
                              <table role="presentation" border="0" cellpadding="0" cellspacing="0" width="100%" style="margin: 24px 0;">
                                <tr>
                                  <td align="center">
                                    <div style="background-color: #f1f5f9; border: 2px dashed #cbd5e1; border-radius: 10px; padding: 18px 24px; display: inline-block;">
                                      <span style="font-family: 'Courier New', Courier, monospace; font-size: 32px; font-weight: 700; letter-spacing: 8px; color: #0f172a; display: block;">{{code}}</span>
                                    </div>
                                  </td>
                                </tr>
                              </table>

                              <p style="margin: 0 0 16px; font-size: 14px; text-align: center; color: #64748b;">
                                This code expires in <strong style="color: #0f172a;">{{expiryMinutes}} minutes</strong>.
                              </p>

                              <hr style="border: none; border-top: 1px solid #e2e8f0; margin: 24px 0;" />

                              <p style="margin: 0 0 8px; font-size: 13px; line-height: 1.5; color: #64748b;">
                                <strong>Security Notice:</strong> {{securityNote}}
                              </p>
                              <p style="margin: 0; font-size: 13px; line-height: 1.5; color: #94a3b8;">
                                If you did not request this email, no action is needed. You can safely ignore this message.
                              </p>
                            </td>
                          </tr>
                          <!-- Footer -->
                          <tr>
                            <td style="background-color: #f8fafc; border-top: 1px solid #e2e8f0; padding: 20px 32px; text-align: center;">
                              <p style="margin: 0; font-size: 12px; color: #94a3b8;">
                                &copy; BuildTrack &bull; Construction Site Management Platform
                              </p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """;

        return template
                .replace("{{heading}}", heading)
                .replace("{{intro}}", intro)
                .replace("{{code}}", code)
                .replace("{{expiryMinutes}}", String.valueOf(expiryMinutes))
                .replace("{{securityNote}}", securityNote);
    }

    // ---------------- SMS (MSG91) ----------------
    private void sendSms(String phone, String code, int expiryMinutes) {
        if (msg91AuthKey.isBlank() || msg91TemplateId.isBlank()) {
            throw new OtpDeliveryException("SMS delivery is switched on but MSG91 is not configured");
        }
        try {
            // MSG91 expects the number with country code and no '+'
            restClient.post()
                    .uri("https://control.msg91.com/api/v5/otp"
                            + "?template_id={tpl}&mobile={mobile}&authkey={key}&otp={otp}&otp_expiry={exp}&otp_length=6",
                            msg91TemplateId, "91" + phone, msg91AuthKey, code, expiryMinutes)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            log.error("Failed to send OTP SMS", e);
            throw new OtpDeliveryException("Could not send the SMS right now. Please try again.", e);
        }
    }
}
