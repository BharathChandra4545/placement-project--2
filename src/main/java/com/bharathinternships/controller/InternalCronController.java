package com.bharathinternships.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bharathinternships.service.InternshipService;

@RestController
@RequestMapping("/api/internal")
public class InternalCronController {

    private final InternshipService internshipService;
    private final String cronSecret;

    public InternalCronController(
            InternshipService internshipService,
            @Value("${app.cron.secret:}") String cronSecret) {
        this.internshipService = internshipService;
        this.cronSecret = cronSecret;
    }

    @GetMapping("/expire-deadlines")
    public ResponseEntity<Void> expireDeadlines(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        if (!isAuthorized(authorization)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        internshipService.expirePastInternships();
        return ResponseEntity.noContent().build();
    }

    private boolean isAuthorized(String authorization) {
        if (cronSecret.isBlank() || authorization == null) {
            return false;
        }
        byte[] expected = ("Bearer " + cronSecret).getBytes(StandardCharsets.UTF_8);
        byte[] provided = authorization.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, provided);
    }
}
