package com.scorm.elevate.dtos.chat;
import java.time.Instant;
public record ChatResponse( String id, String reply, Instant timestamp) {}
