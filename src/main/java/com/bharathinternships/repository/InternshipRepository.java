package com.bharathinternships.repository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bharathinternships.entity.Internship;
import com.bharathinternships.entity.InternshipStatus;

public interface InternshipRepository extends JpaRepository<Internship, Long> {

    boolean existsByApplicationUrl(String applicationUrl);

    boolean existsByApplicationUrlAndIdNot(String applicationUrl, Long id);

    List<Internship> findAllByOrderByCreatedAtDesc();

    List<Internship> findByPostedByIdOrderByCreatedAtDesc(Long postedById);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Internship internship
            set internship.status = :expired, internship.updatedAt = :updatedAt
            where internship.deadline < :today and internship.status <> :expired
            """)
    int markExpired(
            @Param("today") LocalDate today,
            @Param("expired") InternshipStatus expired,
            @Param("updatedAt") Instant updatedAt);
}
