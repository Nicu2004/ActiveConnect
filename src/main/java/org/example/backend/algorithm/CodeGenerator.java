package org.example.backend.algorithm;

import java.security.SecureRandom;

public class CodeGenerator {
    private static final SecureRandom secureRandom = new SecureRandom();

    /**
     * Generates a random numeric code of the specified length.
     *
     * @param n the number of digits the code should have
     * @return a String representing the n-digit code
     */
    public static String generateCode(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("Code length must be strictly positive.");
        }
        StringBuilder code = new StringBuilder(n);

        for (int i = 0; i < n; i++) {
            // Generates a random integer from 0 (inclusive) to 9 (inclusive)
            int randomDigit = secureRandom.nextInt(10);
            code.append(randomDigit);
        }

        return code.toString();
    }
}
