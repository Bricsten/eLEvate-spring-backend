package com.scorm.elevate.controller.profileController;

import com.scorm.elevate.dtos.auth.ChangePasswordRequestDto;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.UserRole;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;

@ExtendWith(MockitoExtension.class)
class PasswordControllerTest {

    @Mock
    private EntityManager entityManager;

    @Mock
    private TypedQuery<User> typedQuery;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private Authentication authentication;

    private PasswordController controller;

    @BeforeEach
    void setUp() {
        controller = new PasswordController(passwordEncoder);
        ReflectionTestUtils.setField(controller, "entityManager", entityManager);
    }

    @Test
    void changePassword_updatesPasswordWhenCurrentPasswordIsCorrect() {
        String email = "admin@elevateym.org";
        String currentPassword = "CurrentPass123!";
        String newPassword = "NewPass123!";
        User user = User.builder()
                .email(email)
                .password("encoded-current")
                .role(UserRole.ADMIN)
                .build();

        when(authentication.getName()).thenReturn(email);
        when(entityManager.createQuery(anyString(), eq(User.class))).thenReturn(typedQuery);
        when(typedQuery.setParameter(eq("email"), eq(email))).thenReturn(typedQuery);
        when(typedQuery.getResultStream()).thenReturn(Stream.of(user));
        when(passwordEncoder.matches(currentPassword, "encoded-current")).thenReturn(true);
        when(passwordEncoder.matches(newPassword, "encoded-current")).thenReturn(false);
        when(passwordEncoder.encode(newPassword)).thenReturn("encoded-new");

        var response = controller.changePassword(
                authentication,
                new ChangePasswordRequestDto(currentPassword, newPassword, newPassword)
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo("Password updated successfully");
        assertThat(user.getPassword()).isEqualTo("encoded-new");
        verify(entityManager).merge(user);
        verify(entityManager).flush();
    }

    @Test
    void changePassword_rejectsMismatchedConfirmation() {
        when(authentication.getName()).thenReturn("admin@elevateym.org");

        assertThatThrownBy(() -> controller.changePassword(
                authentication,
                new ChangePasswordRequestDto("CurrentPass123!", "NewPass123!", "DifferentPass123!")
        ))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> {
                    ResponseStatusException exception = (ResponseStatusException) error;
                    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(exception.getReason()).isEqualTo("New password and confirmation do not match");
                });

        verify(entityManager, never()).createQuery(anyString(), eq(User.class));
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    void changePassword_rejectsIncorrectCurrentPassword() {
        String email = "student@elevateym.org";
        String currentPassword = "WrongCurrent123!";
        String newPassword = "NewPass123!";
        User user = User.builder()
                .email(email)
                .password("encoded-current")
                .role(UserRole.STUDENT)
                .build();

        when(authentication.getName()).thenReturn(email);
        when(entityManager.createQuery(anyString(), eq(User.class))).thenReturn(typedQuery);
        when(typedQuery.setParameter(eq("email"), eq(email))).thenReturn(typedQuery);
        when(typedQuery.getResultStream()).thenReturn(Stream.of(user));
        when(passwordEncoder.matches(currentPassword, "encoded-current")).thenReturn(false);

        assertThatThrownBy(() -> controller.changePassword(
                authentication,
                new ChangePasswordRequestDto(currentPassword, newPassword, newPassword)
        ))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> {
                    ResponseStatusException exception = (ResponseStatusException) error;
                    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(exception.getReason()).isEqualTo("Current password is incorrect");
                });

        verify(passwordEncoder, never()).encode(anyString());
        verify(entityManager, never()).merge(user);
        verify(entityManager, never()).flush();
    }
}
