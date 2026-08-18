package com.scorm.elevate.dtos.certificate;

import java.time.LocalDate;

/** Prefill data shown on the claim page (course + date come from the server, not the URL). */
public record ClaimInfoDto(String courseTitle, LocalDate issueDate) {}
