package com.jpl.jhajjar.lams.backend.auth;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class AuthEmailService {
    private final ObjectProvider<JavaMailSender> senderProvider;
    private final String smtpHost;
    private final String from;
    private final String baseUrl;

    public AuthEmailService(
            ObjectProvider<JavaMailSender> senderProvider,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${lams.auth.email-from:no-reply@localhost}") String from,
            @Value("${lams.auth.public-base-url:http://localhost:8081}") String baseUrl) {
        this.senderProvider = senderProvider;
        this.smtpHost = smtpHost;
        this.from = from;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public void sendVerification(String recipient, String token) {
        send(recipient, "Verify your LAMS email",
                "Verify your email using this one-time link: "
                        + baseUrl + "/verify-email#token=" + token);
    }

    public void sendPasswordReset(String recipient, String token) {
        send(recipient, "Reset your LAMS password",
                "Reset your password using this one-time link: "
                        + baseUrl + "/reset-password#token=" + token);
    }

    private void send(String recipient, String subject, String body) {
        JavaMailSender sender = senderProvider.getIfAvailable();
        if (smtpHost.isBlank() || sender == null) {
            throw new IllegalStateException("SMTP must be configured to send authentication email");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(body);
        sender.send(message);
    }
}
