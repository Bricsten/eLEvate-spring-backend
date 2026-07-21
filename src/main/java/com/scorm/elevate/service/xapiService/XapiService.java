package com.scorm.elevate.service.xapiService;

import com.fasterxml.jackson.databind.JsonNode;
import com.scorm.elevate.dtos.apiStatementRequest.XapiStatementQueryDto;
import com.scorm.elevate.dtos.apiStatementRequest.XapiStatementRequestDto;
import com.scorm.elevate.dtos.apiStatementRequest.XapiStatementResponseDto;
import com.scorm.elevate.dtos.apiStatementRequest.XapiStatementsPagedResponseDto;
import com.scorm.elevate.entity.scormRegistration.ScormRegistration;
import com.scorm.elevate.entity.xapiStatement.XapiStatement;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.exception.unAuthorizedException.UnAuthorizedException;
import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.repository.scormContentRepository.ScormContentRepository;
import com.scorm.elevate.repository.scormRegistrationRepository.ScormRegistrationRepository;
import com.scorm.elevate.repository.xapiStatementRepository.XapiStatementRepository;
import com.scorm.elevate.service.lrsConfigurationService.XapiLrsForwarderService;
import com.scorm.elevate.utils.xapiValidation.XapiStatementValidator;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class XapiService {

    private final XapiStatementRepository xapiStatementRepository;
    private final ScormRegistrationRepository scormRegistrationRepository;
    private final ScormContentRepository scormContentRepository;
    private final XapiStatementValidator xapiStatementValidator;
    private final XapiLrsForwarderService xapiLrsForwarderService;

    @Transactional
    public void record(JsonNode rawStatement, String ingestToken, String origin, String rawJson) {
        if (ingestToken == null || ingestToken.isBlank()) {
            throw new UnAuthorizedException("Missing registration token");
        }

        XapiStatementValidator.ValidationResult validation = xapiStatementValidator.validate(rawStatement);
        if (!validation.isValid()) {
            log.warn("Rejected invalid xAPI statement: {}", validation.errors());
            return;
        }

        XapiStatementRequestDto dto = XapiStatementRequestDto.fromJson(rawStatement);
        if (dto.scormContentId() == null || dto.registrationId() == null || dto.verb() == null) {
            log.warn("Rejected xAPI statement: missing scormContentId, registrationId, or verb");
            return;
        }

        ScormRegistration registration = scormRegistrationRepository.findById(dto.registrationId())
                .orElseThrow(() -> new NotFoundException(
                        "No SCORM registration found with id: " + dto.registrationId()));

        if (registration.getIngestToken() == null
                || !registration.getIngestToken().equals(ingestToken)) {
            throw new UnAuthorizedException("Invalid registration token");
        }

        if (dto.statementId() != null
                && xapiStatementRepository.existsByStatementId(dto.statementId())) {
            log.debug("Duplicate xAPI statement ignored: {}", dto.statementId());
            return;
        }

        String actorIdentifier = dto.actorIdentifier() != null && !dto.actorIdentifier().isBlank()
                ? dto.actorIdentifier()
                : "anonymous";

        XapiStatement statement = XapiStatement.builder()
                .scormContentId(dto.scormContentId())
                .versionNumber(dto.versionNumber() != null ? dto.versionNumber() : registration.getVersionNumber())
                .registrationId(dto.registrationId())
                .verb(dto.verb())
                .statementId(dto.statementId())
                .actorIdentifier(actorIdentifier)
                .completion(dto.completion())
                .scoreScaled(dto.scoreScaled())
                .success(dto.success())
                .objectId(dto.objectId())
                .objectName(dto.objectName())
                .hostOrigin(origin)
                .rawStatementJson(rawJson)
                .lrsDeliveryStatus("pending")
                .retryCount(0)
                .build();

        XapiStatement saved = xapiStatementRepository.save(statement);
        xapiLrsForwarderService.forwardStatementAsync(saved.getId());
    }

    @Transactional(readOnly = true)
    public XapiStatementsPagedResponseDto queryStatements(XapiStatementQueryDto query) {
        int limit = query.limit() > 0 ? query.limit() : 50;
        int offset = Math.max(query.offset(), 0);
        PageRequest pageRequest = PageRequest.of(
                offset / limit,
                limit,
                Sort.by(Sort.Direction.DESC, "recordedAt")
        );

        Page<XapiStatement> page = xapiStatementRepository.findAll(buildFilterSpec(query), pageRequest);

        Map<UUID, String> titlesByContentId = resolvePackageTitles(page.getContent());

        List<XapiStatementResponseDto> statements = page.getContent().stream()
                .map(statement -> XapiStatementResponseDto.fromEntity(
                        statement,
                        titlesByContentId.getOrDefault(statement.getScormContentId(), "Deleted package")))
                .toList();

        return new XapiStatementsPagedResponseDto(
                statements,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext()
        );
    }

    /** Resolves the SCORM content ids referenced by a batch of statements to their titles in one query. */
    private Map<UUID, String> resolvePackageTitles(List<XapiStatement> statements) {
        Set<UUID> contentIds = statements.stream()
                .map(XapiStatement::getScormContentId)
                .collect(Collectors.toSet());
        if (contentIds.isEmpty()) {
            return Map.of();
        }
        return scormContentRepository.findAllById(contentIds).stream()
                .collect(Collectors.toMap(ScormContent::getId, content ->
                        content.getTitle() != null ? content.getTitle() : "Untitled package"));
    }

    /**
     * Builds the statement filter dynamically so that only the filters actually supplied
     * are added to the SQL. This avoids the PostgreSQL "could not determine data type of
     * parameter" error caused by the (:param is null or column = :param) pattern, where a
     * bind parameter appears alone in an "is null" check with no column to infer its type.
     */
    private Specification<XapiStatement> buildFilterSpec(XapiStatementQueryDto query) {
        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query.scormContentId() != null) {
                predicates.add(cb.equal(root.get("scormContentId"), query.scormContentId()));
            }
            if (query.registrationId() != null) {
                predicates.add(cb.equal(root.get("registrationId"), query.registrationId()));
            }
            if (query.verb() != null && !query.verb().isBlank()) {
                predicates.add(cb.equal(root.get("verb"), query.verb()));
            }
            if (query.actorIdentifier() != null && !query.actorIdentifier().isBlank()) {
                predicates.add(cb.equal(root.get("actorIdentifier"), query.actorIdentifier()));
            }
            if (query.since() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("recordedAt"), query.since()));
            }
            if (query.until() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("recordedAt"), query.until()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
