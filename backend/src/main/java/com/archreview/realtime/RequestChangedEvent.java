package com.archreview.realtime;

import com.archreview.request.RequestStatus;

/**
 * Published inside a service transaction and broadcast only after it commits.
 * Carries ids and labels, not request content: clients refetch over REST, which enforces access.
 */
public record RequestChangedEvent(Long requestId, String type, RequestStatus status, String actorName,
                                  Long actorId, String submitterEmail) {}
