package com.scorm.elevate.exception.paymentProcessingException;

public class PaymentProcessingException extends RuntimeException {

		public PaymentProcessingException ( String message ) {
			super ( message );
		}
		public PaymentProcessingException( String message, Throwable cause) {
			super(message, cause);
		}
		public PaymentProcessingException() {
			super("Failed to create Stripe checkout session");
		}
		public PaymentProcessingException(Throwable cause) {
			super(cause);
		}

}
