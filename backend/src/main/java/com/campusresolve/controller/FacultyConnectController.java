package com.campusresolve.controller;

import com.campusresolve.dto.common.MessageResponse;
import com.campusresolve.dto.connect.CreateThreadRequest;
import com.campusresolve.dto.connect.MessageDto;
import com.campusresolve.dto.connect.SendMessageRequest;
import com.campusresolve.dto.connect.ThreadDto;
import com.campusresolve.security.SecurityUtils;
import com.campusresolve.service.FacultyConnectService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Anonymous student <-> faculty messaging. Faculty never receive student identity. */
@Tag(name = "Faculty Connect")
@RestController
@RequestMapping("/api/connect/threads")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('STUDENT','FACULTY','HOD')")
public class FacultyConnectController {

    private final FacultyConnectService service;

    @GetMapping
    public List<ThreadDto> threads() {
        return service.threads(SecurityUtils.currentUser());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ThreadDto create(@Valid @RequestBody CreateThreadRequest req) {
        return service.create(req, SecurityUtils.currentUser());
    }

    @GetMapping("/{id}/messages")
    public List<MessageDto> messages(@PathVariable Long id) {
        return service.messages(id, SecurityUtils.currentUser());
    }

    @PostMapping("/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageDto send(@PathVariable Long id, @Valid @RequestBody SendMessageRequest req) {
        return service.send(id, req, SecurityUtils.currentUser());
    }

    @PostMapping("/{id}/close")
    public MessageResponse close(@PathVariable Long id) {
        service.close(id, SecurityUtils.currentUser());
        return MessageResponse.of("Conversation closed");
    }
}
