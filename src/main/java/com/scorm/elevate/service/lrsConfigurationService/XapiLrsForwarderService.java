package com.scorm.elevate.service.lrsConfigurationService;

import com.scorm.elevate.entity.lrsConfiguration.LrsConfiguration;
import com.scorm.elevate.entity.xapiStatement.XapiStatement;
import com.scorm.elevate.repository.xapiStatementRepository.XapiStatementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class XapiLrsForwarderService {

    private static final int MAX_RETRY_COUNT = 5;

    private final XapiStatementRepository xapiStatementRepository;
    private final LrsConfigurationService lrsConfigurationService;
    private final XapiLrsClient xapiLrsClient;

    @Async
    public void forwardStatementAsync(UUID statementId) {
        try {
            forwardStatement(statementId);
        } catch (Exception ex) {
            log.error("Unexpected error forwarding xAPI statement {}", statementId, ex);
        }
    }

    @Transactional
    public void forwardStatement(UUID statementId) {
        XapiStatement statement = xapiStatementRepository.findById(statementId).orElse(null);
        if (statement == null) {
            return;
        }

        if ("delivered".equals(statement.getLrsDeliveryStatus())
                || "skipped".equals(statement.getLrsDeliveryStatus())) {
            return;
        }

        LrsConfiguration config = lrsConfigurationService.getActiveConfiguration();
        if (config == null) {
            statement.setLrsDeliveryStatus("skipped");
            statement.setLrsErrorMessage("LRS forwarding is not configured or disabled");
            xapiStatementRepository.save(statement);
            return;
        }

        String password = "basic".equalsIgnoreCase(config.getAuthType())
                ? lrsConfigurationService.decryptPassword(config)
                : null;
        String bearerToken = "bearer".equalsIgnoreCase(config.getAuthType())
                ? lrsConfigurationService.decryptBearerToken(config)
                : null;

        XapiLrsClient.LrsDeliveryResult result = xapiLrsClient.deliverStatement(
                config.getEndpointUrl(),
                config.getAuthType(),
                config.getUsername(),
                password,
                bearerToken,
                statement.getRawStatementJson()
        );

        statement.setLrsResponseCode(result.statusCode());
        statement.setRetryCount(statement.getRetryCount() + 1);

        if (result.success()) {
            statement.setLrsDeliveryStatus("delivered");
            statement.setLrsErrorMessage(null);
        } else if (statement.getRetryCount() >= MAX_RETRY_COUNT) {
            statement.setLrsDeliveryStatus("failed");
            statement.setLrsErrorMessage(result.message());
        } else {
            statement.setLrsDeliveryStatus("pending");
            statement.setLrsErrorMessage(result.message());
        }

        xapiStatementRepository.save(statement);
    }
}
