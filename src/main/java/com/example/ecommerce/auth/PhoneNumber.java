package com.example.ecommerce.auth;

/** Normalises user-entered phone numbers to the E.164 form SMS providers need. */
final class PhoneNumber {
    private PhoneNumber() {
    }

    static String normalize(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        boolean explicitCountryCode = trimmed.startsWith("+");
        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) {
            throw new InvalidPhoneNumberException();
        }
        if (explicitCountryCode) {
            if (digits.length() < 8 || digits.length() > 15) {
                throw new InvalidPhoneNumberException();
            }
            return "+" + digits;
        }
        if (digits.length() == 10) {
            return "+91" + digits;
        }
        if (digits.length() == 11 && digits.startsWith("0")) {
            return "+91" + digits.substring(1);
        }
        if (digits.length() == 12 && digits.startsWith("91")) {
            return "+" + digits;
        }
        if (digits.length() >= 8 && digits.length() <= 15) {
            return "+" + digits;
        }
        throw new InvalidPhoneNumberException();
    }

    static String mask(String e164) {
        if (e164 == null || e164.length() <= 4) {
            return "****";
        }
        String lastFour = e164.substring(e164.length() - 4);
        String prefix = e164.length() >= 3 ? e164.substring(0, 3) : "";
        return prefix + "****" + lastFour;
    }
}
