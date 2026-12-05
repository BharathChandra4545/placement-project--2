package com.bharathinternships.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bharathinternships.dto.InternshipRequest;
import com.bharathinternships.dto.InternshipResponse;
import com.bharathinternships.entity.Internship;
import com.bharathinternships.entity.InternshipStatus;
import com.bharathinternships.entity.LocationType;
import com.bharathinternships.entity.User;
import com.bharathinternships.exception.DuplicateApplicationUrlException;
import com.bharathinternships.exception.InvalidApplicationUrlException;
import com.bharathinternships.exception.ResourceForbiddenException;
import com.bharathinternships.exception.ResourceNotFoundException;
import com.bharathinternships.repository.InternshipRepository;
import com.bharathinternships.repository.UserRepository;

@Service
public class InternshipService {

    private final InternshipRepository internshipRepository;
    private final UserRepository userRepository;
    private final Clock deadlineClock;

    public InternshipService(
            InternshipRepository internshipRepository,
            UserRepository userRepository,
            Clock deadlineClock) {
        this.internshipRepository = internshipRepository;
        this.userRepository = userRepository;
        this.deadlineClock = deadlineClock;
    }

    @Transactional
    public InternshipResponse create(InternshipRequest request, String submitterEmail) {
        LocalDate today = LocalDate.now(deadlineClock);
        User submitter = findSubmitter(submitterEmail);
        String applicationUrl = normalizeApplicationUrl(request.applicationUrl());
        ensureApplicationUrlIsUnique(applicationUrl, null);

        Internship internship = new Internship(
                request.companyName().trim(),
                request.internshipTitle().trim(),
                request.domain().trim(),
                request.locationType(),
                request.location().trim(),
                request.stipend().trim(),
                request.duration().trim(),
                request.eligibility().trim(),
                request.requiredSkills().trim(),
                applicationUrl,
                request.deadline(),
                request.description().trim(),
                resolveStatus(request.status(), request.deadline(), null, today),
                submitter);

        return saveAndMap(internship, today);
    }

    @Transactional
    public List<InternshipResponse> findAll() {
        LocalDate today = LocalDate.now(deadlineClock);
        markExpiredInternships(today);
        return internshipRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(internship -> toResponse(internship, today))
                .toList();
    }

    @Transactional
    public InternshipResponse findById(Long id) {
        LocalDate today = LocalDate.now(deadlineClock);
        markExpiredInternships(today);
        return internshipRepository.findById(id)
                .map(internship -> toResponse(internship, today))
                .orElseThrow(ResourceNotFoundException::new);
    }

    @Transactional
    public InternshipResponse update(Long id, InternshipRequest request, String submitterEmail) {
        LocalDate today = LocalDate.now(deadlineClock);
        markExpiredInternships(today);
        Internship internship = internshipRepository.findById(id)
                .orElseThrow(ResourceNotFoundException::new);
        verifyOwnership(internship, submitterEmail);

        String applicationUrl = normalizeApplicationUrl(request.applicationUrl());
        ensureApplicationUrlIsUnique(applicationUrl, id);
        internship.updateDetails(
                request.companyName().trim(),
                request.internshipTitle().trim(),
                request.domain().trim(),
                request.locationType(),
                request.location().trim(),
                request.stipend().trim(),
                request.duration().trim(),
                request.eligibility().trim(),
                request.requiredSkills().trim(),
                applicationUrl,
                request.deadline(),
                request.description().trim(),
                resolveStatus(request.status(), request.deadline(), internship.getStatus(), today));

        return saveAndMap(internship, today);
    }

    @Transactional
    public void delete(Long id, String submitterEmail) {
        Internship internship = internshipRepository.findById(id)
                .orElseThrow(ResourceNotFoundException::new);
        verifyOwnership(internship, submitterEmail);
        internshipRepository.delete(internship);
    }

    @Transactional
    public List<InternshipResponse> findMySubmissions(String submitterEmail) {
        LocalDate today = LocalDate.now(deadlineClock);
        User submitter = findSubmitter(submitterEmail);
        markExpiredInternships(today);
        return internshipRepository.findByPostedByIdOrderByCreatedAtDesc(submitter.getId()).stream()
                .map(internship -> toResponse(internship, today))
                .toList();
    }

    private InternshipResponse saveAndMap(Internship internship, LocalDate today) {
        try {
            return toResponse(internshipRepository.saveAndFlush(internship), today);
        } catch (DataIntegrityViolationException exception) {
            if (isApplicationUrlConstraintViolation(exception)) {
                throw new DuplicateApplicationUrlException();
            }
            throw exception;
        }
    }

    private static boolean isApplicationUrlConstraintViolation(DataIntegrityViolationException exception) {
        Throwable cause = exception;
        while (cause != null) {
            if (cause instanceof ConstraintViolationException violation) {
                return "uk_internships_application_url".equals(violation.getConstraintName());
            }
            cause = cause.getCause();
        }
        return false;
    }

    private User findSubmitter(String email) {
        return userRepository.findByEmailIgnoreCase(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new IllegalStateException("The authenticated user no longer exists."));
    }

    private void verifyOwnership(Internship internship, String submitterEmail) {
        User submitter = findSubmitter(submitterEmail);
        if (!internship.getPostedBy().getId().equals(submitter.getId())) {
            throw new ResourceForbiddenException();
        }
    }

    private void ensureApplicationUrlIsUnique(String applicationUrl, Long excludedInternshipId) {
        boolean duplicate = excludedInternshipId == null
                ? internshipRepository.existsByApplicationUrl(applicationUrl)
                : internshipRepository.existsByApplicationUrlAndIdNot(applicationUrl, excludedInternshipId);
        if (duplicate) {
            throw new DuplicateApplicationUrlException();
        }
    }

    private void markExpiredInternships(LocalDate today) {
        internshipRepository.markExpired(today, InternshipStatus.EXPIRED, Instant.now());
    }

    @Scheduled(cron = "0 0 0 * * *", zone = "${app.deadline-zone:Asia/Kolkata}")
    @Transactional
    public void expirePastInternships() {
        markExpiredInternships(LocalDate.now(deadlineClock));
    }

    private static InternshipStatus resolveStatus(
            InternshipStatus requestedStatus,
            LocalDate deadline,
            InternshipStatus existingStatus,
            LocalDate today) {
        if (deadline.isBefore(today)) {
            return InternshipStatus.EXPIRED;
        }
        if (requestedStatus == InternshipStatus.CLOSED
                || (requestedStatus == null && existingStatus == InternshipStatus.CLOSED)) {
            return InternshipStatus.CLOSED;
        }
        return InternshipStatus.OPEN;
    }

    private static String normalizeApplicationUrl(String value) {
        URI uri;
        try {
            uri = new URI(value.trim());
        } catch (URISyntaxException exception) {
            throw new InvalidApplicationUrlException();
        }

        String scheme = uri.getScheme();
        if (scheme == null
                || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                || uri.getHost() == null
                || uri.getUserInfo() != null) {
            throw new InvalidApplicationUrlException();
        }

        String normalizedScheme = scheme.toLowerCase(Locale.ROOT);
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        int port = uri.getPort();
        if ((normalizedScheme.equals("http") && port == 80)
                || (normalizedScheme.equals("https") && port == 443)) {
            port = -1;
        }

        try {
            return new URI(
                    normalizedScheme,
                    null,
                    host,
                    port,
                    uri.getPath(),
                    uri.getQuery(),
                    null)
                    .normalize()
                    .toASCIIString();
        } catch (URISyntaxException exception) {
            throw new InvalidApplicationUrlException();
        }
    }

    private InternshipResponse toResponse(Internship internship, LocalDate today) {
        return new InternshipResponse(
                internship.getId(),
                internship.getCompanyName(),
                internship.getInternshipTitle(),
                internship.getDomain(),
                internship.getLocationType(),
                internship.getLocation(),
                internship.getStipend(),
                internship.getDuration(),
                internship.getEligibility(),
                internship.getRequiredSkills(),
                internship.getApplicationUrl(),
                internship.getDeadline(),
                internship.getDescription(),
                internship.getStatus(),
                internship.getPostedBy().getId(),
                internship.getPostedBy().getFullName(),
                internship.getCreatedAt(),
                internship.getUpdatedAt(),
                ChronoUnit.DAYS.between(today, internship.getDeadline()));
    }
}
