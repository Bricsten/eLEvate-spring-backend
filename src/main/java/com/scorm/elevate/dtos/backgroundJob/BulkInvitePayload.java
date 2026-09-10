package com.scorm.elevate.dtos.backgroundJob;

import java.util.List;

/**
 * The addresses a queued invite run will work through.
 *
 * <p>Inviting is paced to stay inside the mail provider's rate limit, so a list
 * of any size takes longer than a request should live. The addresses are
 * carried here and the work happens after the response has gone.
 */
public record BulkInvitePayload(List<String> emails) {}
