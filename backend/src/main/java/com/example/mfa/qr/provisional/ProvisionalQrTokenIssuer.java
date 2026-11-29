package com.example.mfa.qr.provisional;

import com.example.mfa.qr.QrTokenIssuer;
import com.example.mfa.qr.TokenPair;
import java.util.UUID;
import org.springframework.stereotype.Component;

// PROVISOIRE : à remplacer par l'implémentation de Yannick (supprimer cette classe au branchement)
@Component
public class ProvisionalQrTokenIssuer implements QrTokenIssuer {

    @Override
    public TokenPair issueFor(UUID userId, UUID deviceId) {
        throw new IllegalStateException("QrTokenIssuer not wired");
    }
}
