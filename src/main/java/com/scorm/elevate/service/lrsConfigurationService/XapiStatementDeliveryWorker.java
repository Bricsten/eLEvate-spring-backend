package com.scorm.elevate.service.lrsConfigurationService;

import com.scorm.elevate.entity.xapiStatement.XapiStatement;
import com.scorm.elevate.repository.xapiStatementRepository.XapiStatementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class XapiStatementDeliveryWorker {

    private static final int BATCH_SIZE = 25;

    private final XapiStatementRepository xapiStatementRepository;
    private final XapiLrsForwarderService xapiLrsForwarderService;

    @Scheduled(fixedDelayString = "${app.xapi.lrs-retry-delay-ms:60000}")
    public void retryPendingDeliveries() {
        List<XapiStatement> pending = xapiStatementRepository
                .findTop25ByLrsDeliveryStatusOrderByRecordedAtAsc("pending");

        if (pending.isEmpty()) {
            return;
        }

        log.debug("Retrying {} pending xAPI LRS deliveries", pending.size());
        for (XapiStatement statement : pending) {
            if (statement.getRetryCount() != null && statement.getRetryCount() >= 5) {
                continue;
            }
            xapiLrsForwarderService.forwardStatement(statement.getId());
        }
    }
}
