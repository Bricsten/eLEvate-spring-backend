package com.scorm.elevate.exception.badRequestException;
public class BadRequestException extends RuntimeException {
	public BadRequestException ( String message ) {
		super ( message );
	}
	
	public BadRequestException ( String message , Throwable cause ) {
		super ( message , cause );
	}
	
	public BadRequestException ( String message , Throwable cause , boolean enableSuppression , boolean writableStackTrace ) {
		super ( message , cause , enableSuppression , writableStackTrace );
	}
	
	public BadRequestException ( Throwable cause ) {
		super ( cause );
	}
}
