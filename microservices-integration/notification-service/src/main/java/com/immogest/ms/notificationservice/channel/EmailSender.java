package com.immogest.ms.notificationservice.channel;

public interface EmailSender {

    boolean sendEmail(String toEmail, String subject, String htmlOrTextContent);
}
