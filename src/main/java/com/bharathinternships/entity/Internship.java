package com.bharathinternships.entity;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "internships",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_internships_application_url",
                columnNames = "application_url"))
public class Internship {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_name", nullable = false, length = 120)
    private String companyName;

    @Column(name = "internship_title", nullable = false, length = 160)
    private String internshipTitle;

    @Column(nullable = false, length = 80)
    private String domain;

    @Enumerated(EnumType.STRING)
    @Column(name = "location_type", nullable = false, length = 16)
    private LocationType locationType;

    @Column(nullable = false, length = 160)
    private String location;

    @Column(nullable = false, length = 120)
    private String stipend;

    @Column(nullable = false, length = 120)
    private String duration;

    @Column(nullable = false, length = 2000)
    private String eligibility;

    @Column(name = "required_skills", nullable = false, length = 2000)
    private String requiredSkills;

    @Column(name = "application_url", nullable = false, length = 2048)
    private String applicationUrl;

    @Column(nullable = false)
    private LocalDate deadline;

    @Column(nullable = false, length = 10000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private InternshipStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "posted_by", nullable = false)
    private User postedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Internship() {
    }

    public Internship(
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
            User postedBy) {
        this.companyName = companyName;
        this.internshipTitle = internshipTitle;
        this.domain = domain;
        this.locationType = locationType;
        this.location = location;
        this.stipend = stipend;
        this.duration = duration;
        this.eligibility = eligibility;
        this.requiredSkills = requiredSkills;
        this.applicationUrl = applicationUrl;
        this.deadline = deadline;
        this.description = description;
        this.status = status;
        this.postedBy = postedBy;
    }

    public void updateDetails(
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
            InternshipStatus status) {
        this.companyName = companyName;
        this.internshipTitle = internshipTitle;
        this.domain = domain;
        this.locationType = locationType;
        this.location = location;
        this.stipend = stipend;
        this.duration = duration;
        this.eligibility = eligibility;
        this.requiredSkills = requiredSkills;
        this.applicationUrl = applicationUrl;
        this.deadline = deadline;
        this.description = description;
        this.status = status;
    }

    public void markExpired() {
        status = InternshipStatus.EXPIRED;
        updatedAt = Instant.now();
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getCompanyName() {
        return companyName;
    }

    public String getInternshipTitle() {
        return internshipTitle;
    }

    public String getDomain() {
        return domain;
    }

    public LocationType getLocationType() {
        return locationType;
    }

    public String getLocation() {
        return location;
    }

    public String getStipend() {
        return stipend;
    }

    public String getDuration() {
        return duration;
    }

    public String getEligibility() {
        return eligibility;
    }

    public String getRequiredSkills() {
        return requiredSkills;
    }

    public String getApplicationUrl() {
        return applicationUrl;
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public String getDescription() {
        return description;
    }

    public InternshipStatus getStatus() {
        return status;
    }

    public User getPostedBy() {
        return postedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
