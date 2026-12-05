package com.bharathinternships.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bharathinternships.dto.InternshipRequest;
import com.bharathinternships.dto.InternshipResponse;
import com.bharathinternships.service.InternshipService;

@RestController
@RequestMapping("/api/internships")
public class InternshipController {

    private final InternshipService internshipService;

    public InternshipController(InternshipService internshipService) {
        this.internshipService = internshipService;
    }

    @PostMapping
    public ResponseEntity<InternshipResponse> create(
            @Valid @RequestBody InternshipRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        InternshipResponse response = internshipService.create(request, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public List<InternshipResponse> findAll() {
        return internshipService.findAll();
    }

    @GetMapping("/{id}")
    public InternshipResponse findById(@PathVariable Long id) {
        return internshipService.findById(id);
    }

    @PutMapping("/{id}")
    public InternshipResponse update(
            @PathVariable Long id,
            @Valid @RequestBody InternshipRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return internshipService.update(id, request, userDetails.getUsername());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        internshipService.delete(id, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/my-submissions")
    public List<InternshipResponse> findMySubmissions(@AuthenticationPrincipal UserDetails userDetails) {
        return internshipService.findMySubmissions(userDetails.getUsername());
    }
}
