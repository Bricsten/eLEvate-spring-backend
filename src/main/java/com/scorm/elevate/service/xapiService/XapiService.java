package com.scorm.elevate.service.xapiService;
import com.scorm.elevate.dtos.apiStatementRequest.XapiStatementRequestDto;
import com.scorm.elevate.entity.xapiStatement.XapiStatement;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.scormRegistrationRepository.ScormRegistrationRepository;
import com.scorm.elevate.repository.xapiStatementRepository.XapiStatementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
@Service
@Slf4j
@RequiredArgsConstructor
public class XapiService {

    private final XapiStatementRepository xapiStatementRepository;
    private final ScormRegistrationRepository scormRegistrationRepository;

    public void record(XapiStatementRequestDto dto, String origin) {
        if (dto.scormContentId() == null || dto.registrationId() == null || dto.verb() == null) {
            log.warn("Rejected malformed xAPI statement: missing scormContentId/registrationId/verb");
            return;
        }

        if (!scormRegistrationRepository.existsById(dto.registrationId())) {
            log.warn("Rejected xAPI statement for unknown registrationId: {}", dto.registrationId());
            throw new NotFoundException("No SCORM registration found with id: " + dto.registrationId());
        }

        XapiStatement statement = XapiStatement.builder()
                .scormContentId(dto.scormContentId())
                .versionNumber(dto.versionNumber())
                .registrationId(dto.registrationId())
                .verb(dto.verb())
                .actorIdentifier(dto.actorIdentifier())
                .completion(dto.completion())
                .scoreScaled(dto.scoreScaled())
                .hostOrigin(origin)
                .build();

        xapiStatementRepository.save(statement);
    }
}