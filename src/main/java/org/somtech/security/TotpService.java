package org.somtech.security;

import com.warrenstrange.googleauth.GoogleAuthenticator;
import com.warrenstrange.googleauth.GoogleAuthenticatorConfig;
import com.warrenstrange.googleauth.GoogleAuthenticatorKey;
import com.warrenstrange.googleauth.GoogleAuthenticatorQRGenerator;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Service
public class TotpService {
    private static final int CODE_DIGITS = 6;
    private static final int TIME_STEP_SECONDS = 30;
    private static final String ISSUER = "AttendanceSystem";

    private final GoogleAuthenticatorConfig config = new GoogleAuthenticatorConfig.GoogleAuthenticatorConfigBuilder()
            .setCodeDigits(CODE_DIGITS)
            .setTimeStepSizeInMillis(TIME_STEP_SECONDS * 1000L)
            .build();

    public String generateNewSecret() {
        GoogleAuthenticator gAuth = new GoogleAuthenticator();
        GoogleAuthenticatorKey key = gAuth.createCredentials();

        return key.getKey();
    }

    public String generateQrCodeUrl(String secret, String username) {
        GoogleAuthenticatorKey key = new GoogleAuthenticatorKey.Builder(secret)
                .setConfig(config)
                .build();
        return GoogleAuthenticatorQRGenerator.getOtpAuthURL(
                ISSUER,
                username,
                key);
    }

    public boolean validateCode(String secret, int code) {
        GoogleAuthenticator ga = new GoogleAuthenticator(config);
        return ga.authorize(secret, code);
    }

    public boolean validateCode(String secret, String code) {
        try {
            return validateCode(secret, Integer.parseInt(code));
        } catch (NumberFormatException e) {
            return false;
        }
    }
    public String generateOtpAuthUri(String secret, String username) {
        return String.format("otpauth://totp/%s:%s?secret=%s&issuer=%s&algorithm=SHA1&digits=6&period=30",
                ISSUER,
                username,
                secret,
                ISSUER);
    }
}