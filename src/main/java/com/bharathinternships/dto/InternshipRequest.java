package com.bharathinternships.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.bharathinternships.entity.InternshipStatus;
import com.bharathinternships.entity.LocationType;

public record InternshipRequest(
        @NotBlank(message = "Company name is required.")
        @Size(max = 120, message = "Company name must be 120 characters or fewer.")
        String companyName,
        @NotBlank(message = "Internship title is required.")
        @Size(max = 160, message = "Internship title must be 160 characters or fewer.")
        String internshipTitle,
        @NotBlank(message = "Domain is required.")
        @Size(max = 80, message = "Domain must be 80 characters or fewer.")
        String domain,
        @NotNull(message = "Location type is required.")
        LocationType locationType,
        @NotBlank(message = "Location is required.")
        @Size(max = 160, message = "Location must be 160 characters or fewer.")
        String location,
        @NotBlank(message = "Stipend is required.")
        @Size(max = 120, message = "Stipend must be 120 characters or fewer.")
        String stipend,
        @NotBlank(message = "Duration is required.")
        @Size(max = 120, message = "Duration must be 120 characters or fewer.")
        String duration,
        @NotBlank(message = "Eligibility is required.")
        @Size(max = 2000, message = "Eligibility must be 2000 characters or fewer.")
        String eligibility,
        @NotBlank(message = "Required skills are required.")
        @Size(max = 2000, message = "Required skills must be 2000 characters or fewer.")
        String requiredSkills,
        @NotBlank(message = "Application URL is required.")
        @Size(max = 2048, message = "Application URL must be 2048 characters or fewer.")
        String applicationUrl,
        @NotNull(message = "Application deadline is required.")
        LocalDate deadline,
        @NotBlank(message = "Description is required.")
        @Size(max = 10000, message = "Description must be 10000 characters or fewer.")
        String description,
        InternshipStatus status) {
}
