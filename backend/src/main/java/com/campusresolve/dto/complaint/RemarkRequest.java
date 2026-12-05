package com.campusresolve.dto.complaint;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RemarkRequest(
        @NotBlank(message = "Remark is required") @Size(max = 5000) String remark,
        boolean internal) {
}
