package com.archreview.request;

import com.archreview.common.NotFoundException;
import com.archreview.user.AppUser;
import com.archreview.workflow.WorkflowPolicy;
import org.springframework.stereotype.Component;

/** Loads a request the current user is allowed to see. Others get a 404, so ids don't leak. */
@Component
public class RequestAccess {
    private final ReviewRequestRepository requests;

    public RequestAccess(ReviewRequestRepository requests) {
        this.requests = requests;
    }

    public ReviewRequest load(Long id, AppUser viewer) {
        ReviewRequest r = requests.findWithPeopleById(id).orElseThrow(() -> new NotFoundException("Request not found"));
        if (!viewer.isStaff() && !r.isOwnedBy(viewer)) {
            throw new NotFoundException("Request not found");
        }
        return r;
    }

    public static WorkflowPolicy.Actor actor(ReviewRequest r, AppUser user) {
        return new WorkflowPolicy.Actor(user.getRole(), r.isOwnedBy(user), r.isAssignedTo(user));
    }
}
