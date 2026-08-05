package com.scorm.elevate.dtos.apiStatementRequest;
import java.util.List;
public record XapiStatementsPagedResponseDto(
        List<XapiStatementResponseDto> statements,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext
) {}