package com.scorm.elevate.repository.xapiStatementRepository;
import com.scorm.elevate.entity.xapiStatement.XapiStatement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.UUID;

public interface XapiStatementRepository
        extends JpaRepository<XapiStatement, UUID>, JpaSpecificationExecutor<XapiStatement> {

    boolean existsByStatementId(String statementId);

    long countByLrsDeliveryStatus(String lrsDeliveryStatus);

    @Query("select count(distinct s.scormContentId) from XapiStatement s")
    long countDistinctScormContentId();

    List<XapiStatement> findTop25ByLrsDeliveryStatusOrderByRecordedAtAsc(String lrsDeliveryStatus);

    long countByScormContentIdAndVersionNumberAndVerb(UUID scormContentId, Integer versionNumber, String verb);

    List<XapiStatement> findByRegistrationId(UUID registrationId);

    List<XapiStatement> findByScormContentIdOrderByRecordedAtAsc(UUID scormContentId);

    @Query("select distinct s.hostOrigin from XapiStatement s where s.scormContentId = :scormContentId and s.hostOrigin is not null")
    List<String> findDistinctHostOriginsByScormContentId(UUID scormContentId);
}
