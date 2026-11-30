package ips103.app.service.timeoff;

import java.util.List;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.service.exceptions.BusinessException;

/** Administrator-only use cases for reviewing employees' PTO requests. */
public interface TimeOffReviewService {
    /** Returns all requests: pending first, then granted/denied; newest submissions first in each group. */
    List<LeaveRequest> requests() throws BusinessException;

    /** Returns pending requests that would be automatically denied by this grant, without changing them. */
    List<LeaveRequest> previewGrant(long requestId, int version) throws BusinessException;

    /**
     * Grants a pending request and denies pending requests that would compromise coverage.
     *
     * @param requestId request being reviewed.
     * @param version version displayed to the administrator.
     * @throws BusinessException if the request no longer exists or has changed.
     */
    void grantRequest(long requestId, int version) throws BusinessException;

    /** Grants only if the requests to deny still match the preview shown to the administrator. */
    void grantRequest(long requestId, int version, List<LeaveRequest> confirmedConflicts) throws BusinessException;

    /**
     * Denies a pending request, preserving it in employee history and releasing its reserved days.
     *
     * @param requestId request being reviewed.
     * @param version version displayed to the administrator.
     * @throws BusinessException if the request no longer exists or has changed.
     */
    void denyRequest(long requestId, int version) throws BusinessException;
}
