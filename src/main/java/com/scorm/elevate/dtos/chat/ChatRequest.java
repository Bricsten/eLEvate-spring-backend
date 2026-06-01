package com.scorm.elevate.dtos.chat;
import jakarta.validation.constraints.NotBlank;
public record ChatRequest( @NotBlank String message) {}