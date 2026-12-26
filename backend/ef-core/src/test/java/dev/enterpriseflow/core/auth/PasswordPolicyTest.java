package dev.enterpriseflow.core.auth;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.enterpriseflow.core.common.InvalidRequestException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordPolicyTest {

    @ParameterizedTest
    @ValueSource(strings = {"short1", "allletters", "12345678", ""})
    void rejectsWeakPasswords(String password) {
        assertThatThrownBy(() -> PasswordPolicy.check(password, "password"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Invoice2026", "abcdefg1"})
    void acceptsReasonablePasswords(String password) {
        assertThatCode(() -> PasswordPolicy.check(password, "password")).doesNotThrowAnyException();
    }
}
