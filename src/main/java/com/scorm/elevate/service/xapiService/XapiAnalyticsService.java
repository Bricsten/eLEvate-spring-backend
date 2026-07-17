package com.scorm.elevate.service.xapiService;

import com.scorm.elevate.dtos.lrsConfiguration.XapiAnalyticsSummaryDto;
import com.scorm.elevate.repository.scormRegistrationRepository.ScormRegistrationRepository;
import com.scorm.elevate.repository.xapiStatementRepository.XapiStatementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class XapiAnalyticsService {

    private final XapiStatementRepository xapiStatementRepository;
    private final ScormRegistrationRepository scormRegistrationRepository;

    @Transactional(readOnly = true)
    public XapiAnalyticsSummaryDto getSummary() {
        return new XapiAnalyticsSummaryDto(
                xapiStatementRepository.count(),
                xapiStatementRepository.countByLrsDeliveryStatus("pending"),
                xapiStatementRepository.countByLrsDeliveryStatus("delivered"),
                xapiStatementRepository.countByLrsDeliveryStatus("failed"),
                scormRegistrationRepository.count(),
                xapiStatementRepository.countDistinctScormContentId()
        );
    }
}
