package com.campusresolve.dto.complaint;

import com.campusresolve.entity.enums.ComplaintStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Staff status change. REJECTED without a non-blank rejectionReason fails validation => HTTP 400. */
public record StatusUpdateRequest(
        @NotNull(message = "Status is required") ComplaintStatus status,
        @Size(max = 5000) String remark,
        @Size(max = 5000) String rejectionReason,
        boolean internal) {

    @JsonIgnore
    @AssertTrue(message = "A rejection reason is required when rejecting a complaint")
    public boolean isRejectionReasonValid() {
        return status != ComplaintStatus.REJECTED || (rejectionReason != null && !rejectionReason.isBlank());
    }
}
