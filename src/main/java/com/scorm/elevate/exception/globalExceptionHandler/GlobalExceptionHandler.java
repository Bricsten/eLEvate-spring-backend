package com.scorm.elevate.exception.globalExceptionHandler;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.globalExceptionResponseHandler.GlobalExceptionResponseHandler;
import com.scorm.elevate.exception.globalStripeException.GlobalStripeException;
// Spring's exception, not the project's same-named class: the latter is never
// thrown, so a malformed or missing JSON body fell through to the catch-all
// RuntimeException handler and surfaced to clients as a 500 instead of a 400.
import org.springframework.http.converter.HttpMessageNotReadableException;
import com.scorm.elevate.exception.internalServerErrorException.InternalServerErrorException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.exception.unAuthorizedException.UnAuthorizedException;
import com.scorm.elevate.exception.conflictRequestException.ConflictRequestException;
import com.scorm.elevate.exception.forbiddenException.ForbiddenException;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.tomcat.util.http.fileupload.impl.FileCountLimitExceededException;
import org.apache.tomcat.util.http.fileupload.impl.FileSizeLimitExceededException;
import org.apache.tomcat.util.http.fileupload.impl.SizeLimitExceededException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
@RestControllerAdvice
public class GlobalExceptionHandler {

		@org.springframework.beans.factory.annotation.Value("${spring.servlet.multipart.max-file-size:unknown}")
		private String maxFileSize;

		@org.springframework.beans.factory.annotation.Value("${spring.servlet.multipart.max-request-size:unknown}")
		private String maxRequestSize;

		private ResponseEntity < GlobalExceptionResponseHandler > buildResponse(
				String message,
				String details,
				String statusCode,
				HttpStatus status,
				HttpServletRequest request
		) {
			GlobalExceptionResponseHandler response =
					new GlobalExceptionResponseHandler(
							Instant.now(),
							message,
							details,
							status.value(),
							statusCode,
							request.getRequestURI(),
							request.getMethod()
					);
			return ResponseEntity.status(status).body(response);
		}
		
		@ExceptionHandler (NoHandlerFoundException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleNotFoundException(
				NoHandlerFoundException ex,
				HttpServletRequest request
		) {
			return buildResponse(
					"Resource not found: " + ex.getRequestURL(),
					"The requested endpoint does not exist",
					HttpStatus.NOT_FOUND.getReasonPhrase(),
					HttpStatus.NOT_FOUND,
					request
			);
		}
		
		@ExceptionHandler( MethodArgumentNotValidException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleValidationException(
				MethodArgumentNotValidException ex,
				HttpServletRequest request
		) {
			String errorMessage = ex.getBindingResult()
					                      .getFieldErrors()
					                      .stream()
					                      .map(error -> error.getField() + ": " + error.getDefaultMessage())
					                      .findFirst()
					                      .orElse("Validation failed");
			
			return buildResponse(
					errorMessage,
					"Invalid request payload",
					HttpStatus.BAD_REQUEST.getReasonPhrase(),
					HttpStatus.BAD_REQUEST,
					request
			);
		}
		
		@ExceptionHandler( UnAuthorizedException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleUnauthorizedException(
				UnAuthorizedException ex,
				HttpServletRequest request
		) {
			return buildResponse(
					ex.getMessage(),
					"Authentication failed",
					HttpStatus.UNAUTHORIZED.getReasonPhrase(),
					HttpStatus.UNAUTHORIZED,
					request
			);
		}
		
		@ExceptionHandler( ForbiddenException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleAccessDeniedException(
				ForbiddenException ex,
				HttpServletRequest request
		) {
			return buildResponse(
					ex.getMessage(),
					"Access denied",
					HttpStatus.FORBIDDEN.getReasonPhrase(),
					HttpStatus.FORBIDDEN,
					request
			);
		}
		
		@ExceptionHandler( ConflictRequestException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleConflictException(
				ConflictRequestException ex,
				HttpServletRequest request
		) {
			return buildResponse(
					ex.getMessage(),
					"Conflict occurred",
					HttpStatus.CONFLICT.getReasonPhrase(),
					HttpStatus.CONFLICT,
					request
			);
		}
		
		@ExceptionHandler( InternalServerErrorException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleGlobalException(
				InternalServerErrorException ex,
				HttpServletRequest request
		) {
			return buildResponse(
					ex.getMessage(),
					"An unexpected error occurred",
					HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(),
					HttpStatus.INTERNAL_SERVER_ERROR,
					request
			);
		}
		
		@ExceptionHandler( HttpMediaTypeNotSupportedException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleMediaTypeNotSupported(
				HttpMediaTypeNotSupportedException ex,
				HttpServletRequest request
		) {
			return buildResponse(
					"Content type '" + ex.getContentType() + "' is not supported",
					"This endpoint requires Content-Type: multipart/form-data",
					HttpStatus.UNSUPPORTED_MEDIA_TYPE.getReasonPhrase(),
					HttpStatus.UNSUPPORTED_MEDIA_TYPE,
					request
			);
		}

		@ExceptionHandler(HttpMessageNotReadableException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleMessageNotReadable(
				HttpMessageNotReadableException ex,
				HttpServletRequest request
		) {
			String message = "Malformed or missing request body";
			
			if (ex.getCause() instanceof InvalidFormatException ife
					    && ife.getTargetType() != null
					    && ife.getTargetType().isEnum()) {
				message = "Invalid value '" + ife.getValue() + "' for field '"
						          + ife.getPath().get(0).getFieldName() + "'. "
						          + "Accepted values: " + Arrays.toString(ife.getTargetType().getEnumConstants());
			}
			
			return buildResponse(
					message,
					"Please provide a valid request payload",
					HttpStatus.BAD_REQUEST.getReasonPhrase(),
					HttpStatus.BAD_REQUEST,
					request
			);
		}
		
		@ExceptionHandler( MissingServletRequestParameterException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleMissingParams(
				MissingServletRequestParameterException ex,
				HttpServletRequest request
		) {
			return buildResponse(
					"Required parameter '" + ex.getParameterName() + "' is missing",
					"Please provide all required parameters",
					HttpStatus.BAD_REQUEST.getReasonPhrase(),
					HttpStatus.BAD_REQUEST,
					request
			);
		}
		
		@ExceptionHandler( MultipartException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleMultipartException(
				MultipartException ex,
				HttpServletRequest request
		) {
			String message = "Failed to process multipart request";
			HttpStatus status = HttpStatus.BAD_REQUEST;
			
			// Report the limits actually in force. These were previously hardcoded to
			// values that did not match the configuration, so users were told a file
			// was over "10MB" when the real cap was different.
			Throwable cause = ex.getCause();
			
			if (cause instanceof FileCountLimitExceededException ) {
				message = "Too many form fields. Please reduce the number of fields in your request";
			} else if (cause instanceof FileSizeLimitExceededException ) {
				message = "This file is larger than the maximum upload size of " + maxFileSize + ".";
				status = HttpStatus.PAYLOAD_TOO_LARGE;
			} else if (cause instanceof SizeLimitExceededException
					|| ex instanceof MaxUploadSizeExceededException ) {
				message = "The upload exceeds the maximum request size of " + maxRequestSize + ".";
				status = HttpStatus.PAYLOAD_TOO_LARGE;
			}
			return buildResponse(
					message,
					"Multipart request processing failed",
					status.getReasonPhrase(),
					status,
					request
			);
		}

		@ExceptionHandler(GlobalStripeException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleStripeBadRequest(
				GlobalStripeException ex,
				HttpServletRequest request
		) {
			return buildResponse(
					ex.getMessage(),
					"Bad request",
					HttpStatus.BAD_REQUEST.getReasonPhrase(),
					HttpStatus.BAD_REQUEST,
					request
			);
		}

		@ExceptionHandler(BadRequestException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleBadRequest(
				BadRequestException ex,
				HttpServletRequest request
		) {
			return buildResponse(
					ex.getMessage(),
					"Bad request",
					HttpStatus.BAD_REQUEST.getReasonPhrase(),
					HttpStatus.BAD_REQUEST,
					request
			);
		}

		@ExceptionHandler( NotFoundException.class)
		public ResponseEntity<GlobalExceptionResponseHandler> handleNotFoundException(
				NotFoundException ex,
				HttpServletRequest request
		) {
			return buildResponse(
					ex.getMessage(),
					"Resource not found",
					HttpStatus.NOT_FOUND.getReasonPhrase(),
					HttpStatus.NOT_FOUND,
					request
			);
		}
		@ExceptionHandler(RuntimeException.class)
		public ResponseEntity< Map <String, Object> > handleRuntimeException(
				RuntimeException ex, HttpServletRequest request) {
			String message = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
			int status = message.toLowerCase().contains("quota") ? 503 : 500;
			return ResponseEntity.status(status).body(Map.of(
					"status",    status,
					"error",     status == 503 ? "Service Unavailable" : "Internal Server Error",
					"message",   ex.getMessage(),
					"path",      request.getRequestURI(),
					"timestamp", Instant.now()
			));
		}
}