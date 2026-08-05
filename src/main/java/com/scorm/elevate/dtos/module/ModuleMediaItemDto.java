package com.scorm.elevate.dtos.module;

/** A single piece of module media (a video or a PDF) that a learner can open as a lesson. */
public record ModuleMediaItemDto(
        String type,
        String url,
        String title
) {}
