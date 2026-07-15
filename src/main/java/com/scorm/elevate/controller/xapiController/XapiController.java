package com.scorm.elevate.controller.xapiController;
import com.scorm.elevate.dtos.apiStatementRequest.XapiStatementRequestDto;
import com.scorm.elevate.service.xapiService.XapiService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;
@RestController
@RequestMapping("/api/${api.version}/xapi")
@RequiredArgsConstructor
@CrossOrigin(origins = "*", allowedHeaders = "*", methods = { RequestMethod.POST })
public class XapiController {

    private final XapiService xapiService;

    @Value("${app.xapi.ingest-key}")
    private String expectedIngestKey;

    @PostMapping("/statements")
    public ResponseEntity<Void> receiveStatement(
            @RequestBody XapiStatementRequestDto dto,
            @RequestHeader(value = "X-Ingest-Key", required = false) String ingestKey,
            HttpServletRequest request
    ) {
        if (!expectedIngestKey.equals(ingestKey)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String origin = request.getHeader("Origin");
        xapiService.record(dto, origin);
        return ResponseEntity.accepted().build();
    }
}
