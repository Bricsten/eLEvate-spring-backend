package com.scorm.elevate.exception.conflictRequestException;
public class ConflictRequestException extends RuntimeException {
	public ConflictRequestException ( String message ) {
		super ( message );
	}
	
	public ConflictRequestException ( String message , Throwable cause ) {
		super ( message , cause );
	}
	
	public ConflictRequestException ( String message , Throwable cause , boolean enableSuppression , boolean writableStackTrace ) {
		super ( message , cause , enableSuppression , writableStackTrace );
	}
	
	public ConflictRequestException ( Throwable cause ) {
		super ( cause );
	}
}

