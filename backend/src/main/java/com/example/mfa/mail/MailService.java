package com.example.mfa.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class MailService {

    private final JavaMailSender sender;
    private final String from;

    public MailService(JavaMailSender sender, @Value("${app.mail.from}") String from){
        this.sender = sender;
        this.from = from;
    }

    public void sendOtp(String to, String code, int ValidMinutes){
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject("Votre code de connexion à MonCoffre");
        message.setText("Votre code de vérification : \" + code + \"\\n\\n\"\n" +
                "            + \"Il est valable \" + validMinutes + \" minutes et ne peut servir qu'une fois.\\n\"\n" +
                "            + \"Si vous n'êtes pas à l'origine de cette demande, ignorez ce message et changez votre mot de passe.");
        sender.send(message);
    }
}
