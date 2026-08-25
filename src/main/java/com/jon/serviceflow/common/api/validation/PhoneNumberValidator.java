package com.jon.serviceflow.common.api.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

public final class PhoneNumberValidator implements ConstraintValidator<PhoneNumber, String> {

    private static final int MAX_LENGTH = 30;
    private static final int MIN_DIGITS = 7;
    private static final Pattern ALLOWED_CHARACTERS = Pattern.compile("[0-9+()./\\- xXeEtT]+");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank() || value.length() > MAX_LENGTH
                || !ALLOWED_CHARACTERS.matcher(value).matches()) {
            return false;
        }
        return value.chars().filter(Character::isDigit).count() >= MIN_DIGITS;
    }
}
