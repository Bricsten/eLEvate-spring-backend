package com.scorm.elevate.controller.profileController;

import com.scorm.elevate.dtos.auth.ChangePasswordRequestDto;
import com.scorm.elevate.dtos.auth.ChangePasswordResponseDto;
import com.scorm.elevate.exception.unAuthorizedException.UnAuthorizedException;
import com.scorm.elevate.service.userService.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/${api.version}/profile")
@RequiredArgsConstructor
public class PasswordController {

    private final UserService userService;

    @PostMapping("/change-password")
    public ResponseEntity<ChangePasswordResponseDto> changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequestDto request
    ) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new UnAuthorizedException("Unauthorized");
        }

        userService.changePassword(authentication.getName(), request);

        return ResponseEntity.ok(new ChangePasswordResponseDto("Password updated successfully"));
    }
}