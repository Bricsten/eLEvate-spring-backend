package com.scorm.elevate.service.backgroundJobService;

/**
 * How long-running work reports where it has got to.
 *
 * <p>Passed into the existing service methods so they can publish the real
 * stages -- storage upload, manifest parse, database write -- rather than the
 * browser guessing from a spinner. The no-op implementation keeps the
 * synchronous call sites unchanged.
 */
@FunctionalInterface
public interface JobProgressReporter {

	/**
	 * @param percent 0-100, monotonically increasing
	 * @param stage   what is happening, phrased for the person waiting
	 */
	void report(int percent, String stage);

	JobProgressReporter NOOP = (percent, stage) -> { };
}
