package org.exemple.daretbe.service;

import java.security.SecureRandom;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.repository.DaretGroupRepository;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class InviteCodeGenerator {

    private static final String URL_SAFE_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    private static final int CODE_LENGTH = 8;
    private static final int MAX_ATTEMPTS = 10;

    private final SecureRandom random = new SecureRandom();
    private final DaretGroupRepository daretGroupRepository;

    public String generateUniqueCode() {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String candidate = randomCode();
            if (!daretGroupRepository.existsByInviteCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Failed to generate a unique invite code");
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            int idx = random.nextInt(URL_SAFE_ALPHABET.length());
            sb.append(URL_SAFE_ALPHABET.charAt(idx));
        }
        return sb.toString();
    }
}
