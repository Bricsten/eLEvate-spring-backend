package com.scorm.elevate.dtos.apiStatementRequest;
import com.scorm.elevate.entity.xapiStatement.XapiStatement;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
public record XapiStatementResponseDto(
        UUID id,
        UUID scormContentId,
        String packageTitle,
        Integer versionNumber,
        UUID registrationId,
        String verb,
        String actorIdentifier,
        String rawStatementJson,
        Boolean completion,
        Double scoreScaled,
        String hostOrigin,
        String lrsDeliveryStatus,
        Integer lrsResponseCode,
        String lrsErrorMessage,
        Instant recordedAt
) {
    public static XapiStatementResponseDto fromEntity(XapiStatement e, String packageTitle) {
        return new XapiStatementResponseDto(
                e.getId(),
                e.getScormContentId(),
                packageTitle,
                e.getVersionNumber(),
                e.getRegistrationId(),
                e.getVerb(),
                e.getActorIdentifier(),
                e.getRawStatementJson(),
                e.getCompletion(),
                e.getScoreScaled(),
                e.getHostOrigin(),
                e.getLrsDeliveryStatus(),
                e.getLrsResponseCode(),
                e.getLrsErrorMessage(),
                e.getRecordedAt()
        );
    }
}