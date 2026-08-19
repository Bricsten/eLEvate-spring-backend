package com.scorm.elevate.controller.profileController;

import com.scorm.elevate.dtos.auth.ChangePasswordRequestDto;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.unAuthorizedException.UnAuthorizedException;
import com.scorm.elevate.service.userService.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;

@ExtendWith(MockitoExtension.class)
class PasswordControllerTest {

    @Mock
    private UserService userService;

    @Mock
    private Authentication authentication;

    private PasswordController controller;

    @BeforeEach
    void setUp() {
        controller = new PasswordController(userService);
    }

    @Test
    void changePassword_delegatesToServiceAndReturnsOk() {
        String email = "admin@elevateym.org";
        String currentPassword = "CurrentPass123!";
        String newPassword = "NewPass123!";

        when(authentication.getName()).thenReturn(email);

        var response = controller.changePassword(
                authentication,
                new ChangePasswordRequestDto(currentPassword, newPassword, newPassword)
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo("Password updated successfully");
        verify(userService).changePassword(email, new ChangePasswordRequestDto(currentPassword, newPassword, newPassword));
    }

    @Test
    void changePassword_rejectsMissingAuthentication() {
        assertThatThrownBy(() -> controller.changePassword(
                null,
                new ChangePasswordRequestDto("CurrentPass123!", "NewPass123!", "NewPass123!")
        ))
                .isInstanceOf(UnAuthorizedException.class);

        verify(userService, never()).changePassword(anyString(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void changePassword_rejectsBlankEmail() {
        when(authentication.getName()).thenReturn("  ");

        assertThatThrownBy(() -> controller.changePassword(
                authentication,
                new ChangePasswordRequestDto("CurrentPass123!", "NewPass123!", "NewPass123!")
        ))
                .isInstanceOf(UnAuthorizedException.class);

        verify(userService, never()).changePassword(anyString(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void changePassword_propagatesServiceErrors() {
        when(authentication.getName()).thenReturn("student@elevateym.org");
        org.mockito.Mockito.doThrow(new BadRequestException("Current password is incorrect"))
                .when(userService).changePassword(anyString(), org.mockito.ArgumentMatchers.any());

        assertThatThrownBy(() -> controller.changePassword(
                authentication,
                new ChangePasswordRequestDto("WrongCurrent123!", "NewPass123!", "NewPass123!")
        ))
                .isInstanceOf(BadRequestException.class);

        verify(userService).changePassword(anyString(), org.mockito.ArgumentMatchers.any());
    }
}