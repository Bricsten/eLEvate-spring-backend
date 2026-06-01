package com.scorm.elevate.mappers.certificateMapper;

import com.scorm.elevate.dtos.certificate.CertificateResponseDto;
import com.scorm.elevate.dtos.certificate.CertificateTemplateResponseDto;
import com.scorm.elevate.entity.certificate.Certificate;
import com.scorm.elevate.entity.certificate.CertificateTemplate;
import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(
        componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
        unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface CertificateMapper {
    CertificateResponseDto toResponseDto(Certificate certificate);
    CertificateTemplateResponseDto toTemplateResponseDto(CertificateTemplate template);
}
