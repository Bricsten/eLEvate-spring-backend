package com.scorm.elevate.mappers.paymentMapper;

import com.scorm.elevate.dtos.payment.PaymentRequest;
import com.scorm.elevate.dtos.payment.PaymentResponse;
import com.scorm.elevate.entity.payment.Payment;
import org.mapstruct.*;

@Mapper(
		componentModel = "spring",
		nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
		nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS
)
public interface PaymentMapper {

		@Mapping(target = "studentId",   source = "student.id")
		@Mapping(target = "studentName", expression = "java(payment.getStudent().getFirstName() + \" \" + payment.getStudent().getLastName())")
		
		
		@Mapping(target = "checkoutUrl", ignore = true)
		PaymentResponse toResponse( Payment payment);
		
		@Named("enrichWithCheckoutUrl")
		default PaymentResponse enrichWithCheckoutUrl(PaymentResponse response, String checkoutUrl) {
			return new PaymentResponse(
					response.id(),
					response.studentId(),
					response.studentName(),
					response.stripePaymentIntentId(),
					response.stripeSessionId(),
					checkoutUrl,
					response.status(),
					response.currency(),
					response.amount(),
					response.createdAt(),
					response.updatedAt()
			);
		}
		
		@Mapping(target = "id",                    ignore = true)
		@Mapping(target = "student",               ignore = true)
		@Mapping(target = "stripePaymentIntentId", ignore = true)
		@Mapping(target = "stripeSessionId",       ignore = true)
		@Mapping(target = "status",                ignore = true)
		@Mapping(target = "createdAt",             ignore = true)
		@Mapping(target = "updatedAt",             ignore = true)
		
		
		Payment toEntity( PaymentRequest request);
		
		
		@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
		@Mapping(target = "id",        ignore = true)
		@Mapping(target = "student",   ignore = true)
		@Mapping(target = "currency",  ignore = true)
		@Mapping(target = "amount",    ignore = true)
		@Mapping(target = "createdAt", ignore = true)
		@Mapping(target = "updatedAt", ignore = true)
		void partialUpdate(PaymentRequest request, @MappingTarget Payment payment);
}