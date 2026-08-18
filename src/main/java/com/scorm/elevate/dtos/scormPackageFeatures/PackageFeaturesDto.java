package com.scorm.elevate.dtos.scormPackageFeatures;

/** The xAPI activity settings for one package (certificate, participation, submission). */
public record PackageFeaturesDto(
        boolean certificateEnabled,
        boolean participationEnabled,
        String participationPrompt,
        boolean submissionEnabled,
        String submissionLabel,
        String submissionUrl
) {
    public static PackageFeaturesDto defaults() {
        return new PackageFeaturesDto(true, false, null, false, null, null);
    }
}
