package com.scorm.elevate.exception.httpMessageNotReadableException;
public class HttpMessageNotReadableException extends RuntimeException {
	public HttpMessageNotReadableException ( String message ) {
		super ( message );
	}
	
	public HttpMessageNotReadableException ( String message, Throwable cause ) {
		super ( message, cause );
	}
	
	public HttpMessageNotReadableException (Throwable cause) {
		super ( cause );
	}
}
