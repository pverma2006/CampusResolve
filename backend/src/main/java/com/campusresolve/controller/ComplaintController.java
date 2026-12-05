package com.campusresolve.controller;

import com.campusresolve.dto.common.PageResponse;
import com.campusresolve.dto.complaint.*;
import com.campusresolve.dto.user.StaffLookupDto;
import com.campusresolve.entity.enums.ComplaintStatus;
import com.campusresolve.security.SecurityUtils;
import com.campusresolve.service.ComplaintService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.Resource;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "Complaints")
@RestController
@RequestMapping("/api/complaints")
@RequiredArgsConstructor
public class ComplaintController {

    private final ComplaintService complaintService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    public ComplaintDetailDto create(@Valid @RequestBody CreateComplaintRequest req) {
        return complaintService.create(req, SecurityUtils.currentUser());
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('STUDENT')")
    public PageResponse<ComplaintSummaryDto> mine(@RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return complaintService.myComplaints(SecurityUtils.currentUser(), page, size);
    }

    /** Role-scoped queue, sorted CRITICAL -> LOW then by due date. scope = open | closed | all. */
    @GetMapping("/queue")
    @PreAuthorize("hasAnyRole('FACULTY','HOD','ADMIN')")
    public PageResponse<ComplaintSummaryDto> queue(@RequestParam(defaultValue = "open") String scope,
                                                   @RequestParam(required = false) ComplaintStatus status,
                                                   @RequestParam(required = false) Long departmentId,
                                                   @RequestParam(required = false) Boolean confidential,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return complaintService.queue(SecurityUtils.currentUser(), scope, status, departmentId, confidential, page, size);
    }

    @GetMapping("/{id}")
    public ComplaintDetailDto detail(@PathVariable Long id) {
        return complaintService.detail(id, SecurityUtils.currentUser());
    }

    /** REJECTED requires a non-blank rejectionReason (HTTP 400 otherwise). */
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('FACULTY','HOD','ADMIN')")
    public ComplaintDetailDto updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest req) {
        return complaintService.updateStatus(id, req, SecurityUtils.currentUser());
    }

    @GetMapping("/{id}/assignable-staff")
    @PreAuthorize("hasAnyRole('HOD','ADMIN')")
    public List<StaffLookupDto> assignableStaff(@PathVariable Long id) {
        return complaintService.assignableStaff(id, SecurityUtils.currentUser());
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('HOD','ADMIN')")
    public ComplaintDetailDto assign(@PathVariable Long id, @Valid @RequestBody AssignRequest req) {
        return complaintService.assign(id, req, SecurityUtils.currentUser());
    }

    /** Returns 204 when the caller can no longer see the ticket after escalating it. */
    @PostMapping("/{id}/escalate")
    @PreAuthorize("hasAnyRole('FACULTY','HOD')")
    public ResponseEntity<ComplaintDetailDto> escalate(@PathVariable Long id, @Valid @RequestBody EscalateRequest req) {
        ComplaintDetailDto dto = complaintService.escalate(id, req, SecurityUtils.currentUser());
        return dto == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(dto);
    }

    @PostMapping("/{id}/remarks")
    @PreAuthorize("hasAnyRole('FACULTY','HOD','ADMIN')")
    public ComplaintDetailDto remark(@PathVariable Long id, @Valid @RequestBody RemarkRequest req) {
        return complaintService.addRemark(id, req, SecurityUtils.currentUser());
    }

    @PostMapping("/{id}/reopen")
    @PreAuthorize("hasRole('STUDENT')")
    public ComplaintDetailDto reopen(@PathVariable Long id, @Valid @RequestBody ReopenRequest req) {
        return complaintService.reopen(id, req, SecurityUtils.currentUser());
    }

    @PostMapping("/{id}/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    public FeedbackDto feedback(@PathVariable Long id, @Valid @RequestBody FeedbackRequest req) {
        return complaintService.submitFeedback(id, req, SecurityUtils.currentUser());
    }

    @PostMapping(value = "/{id}/evidence", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public EvidenceDto uploadEvidence(@PathVariable Long id, @RequestPart("file") MultipartFile file) {
        return complaintService.uploadEvidence(id, file, SecurityUtils.currentUser());
    }

    @GetMapping("/evidence/{evidenceId}")
    public ResponseEntity<Resource> downloadEvidence(@PathVariable Long evidenceId) {
        ComplaintService.EvidenceFile f = complaintService.downloadEvidence(evidenceId, SecurityUtils.currentUser());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(f.contentType()))
                .contentLength(f.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(f.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(f.resource());
    }
}
