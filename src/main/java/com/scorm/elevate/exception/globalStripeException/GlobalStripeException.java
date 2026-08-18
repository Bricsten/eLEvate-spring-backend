package com.scorm.elevate.exception.globalStripeException;

public class GlobalStripeException extends RuntimeException {
    public GlobalStripeException(String message) {
        super(message);
    }
    public GlobalStripeException( String message, Throwable cause) {
      super(message, cause);
    }
    public  GlobalStripeException(Throwable cause) {
      super(cause);
    }
}
