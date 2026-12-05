package com.bharathinternships.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.bharathinternships.entity.InternshipStatus;
import com.bharathinternships.entity.LocationType;

public record InternshipResponse(
        Long id,
        String companyName,
        String internshipTitle,
        String domain,
        LocationType locationType,
        String location,
        String stipend,
        String duration,
        String eligibility,
        String requiredSkills,
        String applicationUrl,
        LocalDate deadline,
        String description,
        InternshipStatus status,
        Long postedById,
        String postedBy,
        Instant createdAt,
        Instant updatedAt,
        long daysRemaining) {
}
