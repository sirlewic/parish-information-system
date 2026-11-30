package com.parish.parishis.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Sends plain-text mail. If SMTP is not configured (spring.mail.host empty) nothing is sent and the
 * message is written to the server log instead, so you can test locally. Never run production that way:
 * the log would then contain live reset links.
 */
@Slf4j
@Service
public class MailService {

    private final ObjectProvider<JavaMailSender> sender;
    private final String from;
    private final boolean smtpConfigured;

    public MailService(ObjectProvider<JavaMailSender> sender,
                       @Value("${parish.mail.from:no-reply@localhost}") String from,
                       @Value("${spring.mail.host:}") String smtpHost) {
        this.sender = sender;
        this.from = from;
        // Spring builds a mail sender even when the host is an empty string, so check the host ourselves.
        this.smtpConfigured = smtpHost != null && !smtpHost.isBlank();
    }

    /** @return true if the message was handed to the mail server */
    public boolean send(String to, String subject, String body) {
        JavaMailSender s = smtpConfigured ? sender.getIfAvailable() : null;
        if (s == null) {
            log.warn("Mail is not configured. Would have sent to {}:\n{}\n{}", to, subject, body);
            return false;
        }
        try {
            SimpleMailMessage m = new SimpleMailMessage();
            m.setFrom(from);
            m.setTo(to);
            m.setSubject(subject);
            m.setText(body);
            s.send(m);
            return true;
        } catch (MailException e) {
            log.error("Could not send mail to {}", to, e);
            return false;
        }
    }
}
