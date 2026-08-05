package com.scorm.elevate.repository.xapiStateDocumentRepository;

import com.scorm.elevate.entity.xapiStateDocument.XapiStateDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface XapiStateDocumentRepository extends JpaRepository<XapiStateDocument, UUID> {

    Optional<XapiStateDocument> findByActivityIdAndAgentAndRegistrationIdAndStateId(
            String activityId, String agent, UUID registrationId, String stateId);

    List<XapiStateDocument> findByActivityIdAndAgentAndRegistrationId(
            String activityId, String agent, UUID registrationId);

    void deleteByActivityIdAndAgentAndRegistrationIdAndStateId(
            String activityId, String agent, UUID registrationId, String stateId);

    void deleteByActivityIdAndAgentAndRegistrationId(
            String activityId, String agent, UUID registrationId);
}
