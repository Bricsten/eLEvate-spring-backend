package com.scorm.elevate.dtos.lrsConfiguration;

public record XapiAnalyticsSummaryDto(
        long totalStatements,
        long pendingLrsDelivery,
        long deliveredToLrs,
        long failedLrsDelivery,
        long distinctRegistrations,
        long distinctPackages
) {}
