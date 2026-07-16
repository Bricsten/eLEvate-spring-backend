package com.scorm.elevate.repository.xapiStatementRepository;
import com.scorm.elevate.entity.xapiStatement.XapiStatement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface XapiStatementRepository extends JpaRepository<XapiStatement, UUID> {

    long countByScormContentIdAndVersionNumberAndVerb(UUID scormContentId, Integer versionNumber, String verb);

    List<XapiStatement> findByRegistrationId(UUID registrationId);

    @org.springframework.data.jpa.repository.Query(
            "select distinct s.hostOrigin from XapiStatement s where s.scormContentId = :scormContentId and s.hostOrigin is not null"
    )
    List<String> findDistinctHostOriginsByScormContentId(UUID scormContentId);
}