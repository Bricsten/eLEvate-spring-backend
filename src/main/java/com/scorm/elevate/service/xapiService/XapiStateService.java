package com.scorm.elevate.service.xapiService;

import com.scorm.elevate.entity.scormRegistration.ScormRegistration;
import com.scorm.elevate.entity.xapiStateDocument.XapiStateDocument;
import com.scorm.elevate.exception.unAuthorizedException.UnAuthorizedException;
import com.scorm.elevate.repository.scormRegistrationRepository.ScormRegistrationRepository;
import com.scorm.elevate.repository.xapiStateDocumentRepository.XapiStateDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * xAPI State API: stores/retrieves arbitrary state documents keyed by
 * (activityId, agent, registration, stateId). Exported packages authenticate
 * with the same per-registration ingest token used for statements, so a package
 * can only read/write its own registration's state.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class XapiStateService {

    private final XapiStateDocumentRepository stateRepository;
    private final ScormRegistrationRepository scormRegistrationRepository;

    /** Verifies the caller owns this registration via its ingest token. */
    private ScormRegistration authorize(UUID registrationId, String token) {
        if (registrationId == null) {
            throw new UnAuthorizedException("Missing registration");
        }
        if (token == null || token.isBlank()) {
            throw new UnAuthorizedException("Missing registration token");
        }
        ScormRegistration registration = scormRegistrationRepository.findById(registrationId)
                .orElseThrow(() -> new UnAuthorizedException("Invalid registration"));
        if (registration.getIngestToken() == null || !registration.getIngestToken().equals(token)) {
            throw new UnAuthorizedException("Invalid registration token");
        }
        return registration;
    }

    /** agent is part of the state key; treat an absent agent as the empty string. */
    private static String safeAgent(String agent) {
        return agent == null ? "" : agent;
    }

    @Transactional
    public void put(String activityId, String agent, UUID registrationId, String stateId,
                    String document, String contentType, String token) {
        authorize(registrationId, token);
        String resolvedAgent = safeAgent(agent);
        XapiStateDocument doc = stateRepository
                .findByActivityIdAndAgentAndRegistrationIdAndStateId(activityId, resolvedAgent, registrationId, stateId)
                .orElseGet(() -> XapiStateDocument.builder()
                        .activityId(activityId)
                        .agent(resolvedAgent)
                        .registrationId(registrationId)
                        .stateId(stateId)
                        .build());
        doc.setDocument(document != null ? document : "");
        doc.setContentType(contentType != null && !contentType.isBlank() ? contentType : "application/json");
        stateRepository.save(doc);
    }

    @Transactional(readOnly = true)
    public XapiStateDocument get(String activityId, String agent, UUID registrationId, String stateId, String token) {
        authorize(registrationId, token);
        return stateRepository
                .findByActivityIdAndAgentAndRegistrationIdAndStateId(activityId, safeAgent(agent), registrationId, stateId)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<String> listStateIds(String activityId, String agent, UUID registrationId, String token) {
        authorize(registrationId, token);
        return stateRepository
                .findByActivityIdAndAgentAndRegistrationId(activityId, safeAgent(agent), registrationId)
                .stream()
                .map(XapiStateDocument::getStateId)
                .collect(Collectors.toList());
    }

    @Transactional
    public void delete(String activityId, String agent, UUID registrationId, String stateId, String token) {
        authorize(registrationId, token);
        String resolvedAgent = safeAgent(agent);
        if (stateId != null && !stateId.isBlank()) {
            stateRepository.deleteByActivityIdAndAgentAndRegistrationIdAndStateId(
                    activityId, resolvedAgent, registrationId, stateId);
        } else {
            stateRepository.deleteByActivityIdAndAgentAndRegistrationId(
                    activityId, resolvedAgent, registrationId);
        }
    }
}
