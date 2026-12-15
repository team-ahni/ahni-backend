package com.ahni.backend.entity;

import jakarta.persistence.*;
import com.ahni.backend.domain.AcademicTerm;
import java.time.Year;
import java.time.ZoneId;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
public class StudentMajor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID entityId = UUID.randomUUID();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @Enumerated(EnumType.STRING)
    @Column(length = 30, nullable = false)
    private MajorType majorType;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    private Instant deletedAt;

    private Integer admissionYear;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private AcademicTerm admissionTerm;

    public void setAdmissionPeriod(Integer year, AcademicTerm term) {
        if (year == null && term == null) return;
        if (majorType == MajorType.PRIMARY || year == null || term == null
            || year < student.getAdmissionYear() || year > Year.now(ZoneId.of("Asia/Seoul")).getValue()
            || (term != AcademicTerm.FIRST && term != AcademicTerm.SECOND))
            throw new IllegalArgumentException("복수·부전공 합격 연도와 정규 학기를 함께 확인해 주세요.");
        this.admissionYear = year;
        this.admissionTerm = term;
    }

    protected StudentMajor() { }

    public StudentMajor(Student student, Department department, MajorType majorType) {
        this.student = student;
        this.department = department;
        this.majorType = majorType;
    }

    public void clearAdmissionPeriod() {
        this.admissionYear = null;
        this.admissionTerm = null;
    }

    public boolean isAssignedTo(Department department) {
        return this.department.getEntityId().equals(department.getEntityId());
    }

    public void softDelete() {
        if (deletedAt == null) {
            deletedAt = Instant.now();
        }
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
