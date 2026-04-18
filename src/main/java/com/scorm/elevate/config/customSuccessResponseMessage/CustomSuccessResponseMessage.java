package com.scorm.elevate.config.customSuccessResponseMessage;
public record CustomSuccessResponseMessage<T>(
	String message ,
	int statusCode,
	T data
) {}
