package com.scorm.elevate.dtos.certificate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UpdateCertificateTemplateRequestDto(
        @NotBlank(message = "Display name is required")
        String displayName,

        @NotBlank(message = "Template image url is required")
        String templateImageUrl,

        @NotNull(message = "Canvas width is required")
        Integer canvasWidth,

        @NotNull(message = "Canvas height is required")
        Integer canvasHeight,

        @NotNull(message = "Certificate title X position is required")
        Integer certificateTitleX,

        @NotNull(message = "Certificate title Y position is required")
        Integer certificateTitleY,

        @NotNull(message = "Certificate title font size is required")
        Integer certificateTitleFontSize,

        @NotNull(message = "Awarded to X position is required")
        Integer awardedToX,

        @NotNull(message = "Awarded to Y position is required")
        Integer awardedToY,

        @NotNull(message = "Awarded to font size is required")
        Integer awardedToFontSize,

        @NotNull(message = "Recipient name X position is required")
        Integer recipientNameX,

        @NotNull(message = "Recipient name Y position is required")
        Integer recipientNameY,

        @NotNull(message = "Recipient rule X position is required")
        Integer recipientRuleX,

        @NotNull(message = "Recipient rule Y position is required")
        Integer recipientRuleY,

        @NotNull(message = "Recipient rule width is required")
        Integer recipientRuleWidth,

        @NotNull(message = "Completion text X position is required")
        Integer completionTextX,

        @NotNull(message = "Completion text Y position is required")
        Integer completionTextY,

        @NotNull(message = "Completion text font size is required")
        Integer completionTextFontSize,

        @NotNull(message = "Issue date X position is required")
        Integer issueDateX,

        @NotNull(message = "Issue date Y position is required")
        Integer issueDateY,

        Integer courseNameX,
        Integer courseNameY,

        @NotBlank(message = "Font family is required")
        String fontFamily,

        @NotNull(message = "Recipient font size is required")
        Integer recipientFontSize,

        @NotNull(message = "Issue date font size is required")
        Integer issueDateFontSize,

        Integer courseFontSize,

        @NotBlank(message = "Font color is required")
        String fontColor,

        @NotBlank(message = "Text alignment is required")
        String textAlign,

        Boolean active
) {}
