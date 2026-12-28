package com.example.mfa.qr.provisional;

import com.example.mfa.qr.CallerIdentity;
import com.example.mfa.qr.CallerIdentityResolver;
import com.example.mfa.qr.UnauthenticatedCallerException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

// PROVISOIRE : à remplacer par l'implémentation de Yannick (supprimer cette classe au branchement)
@Component
public class ProvisionalCallerIdentityResolver implements CallerIdentityResolver {

    @Override
    public CallerIdentity resolveStepToken(HttpServletRequest request) {
        throw new UnauthenticatedCallerException("CallerIdentityResolver not wired");
    }

    @Override
    public CallerIdentity resolveAccessToken(HttpServletRequest request) {
        throw new UnauthenticatedCallerException("CallerIdentityResolver not wired");
    }
}
