package org.example.backend.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class EmailServiceImpl implements EmailService{
    @Autowired
    private JavaMailSender emailSender;

    @Override
    public void sendSimpleMessage(
            String to, String subject, String text) {


        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom("noreply@activeConnect.com");
        message.setTo(to);
        message.setSubject("Your ActiveConnect verification code");
        message.setText("Your verification code is: " + text + "\nIt expires in 10 minutes.");
        emailSender.send(message);
        System.out.println("email sent");
    }
}
