package com.jon.serviceflow.technician.domain;

import com.jon.serviceflow.common.persistence.AuditableVersionedEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.OptimisticLock;

@Entity
@Table(name = "technicians")
public class Technician extends AuditableVersionedEntity {

    @Id
    private UUID id;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(nullable = false, length = 30)
    private String phone;

    @Column(nullable = false)
    private boolean active;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "technician_skills", joinColumns = @JoinColumn(name = "technician_id"))
    @Column(name = "skill", nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    @OptimisticLock(excluded = true)
    private Set<TechnicianSkill> skills = EnumSet.noneOf(TechnicianSkill.class);

    @Column(name = "skills_revision", nullable = false)
    private long skillsRevision;

    protected Technician() {}

    public Technician(
            UUID id, String firstName, String lastName, String email, String phone, Set<TechnicianSkill> skills) {
        this.id = id;
        this.active = true;
        updateContact(firstName, lastName, email, phone);
        replaceSkills(skills);
    }

    public void update(String firstName, String lastName, String email, String phone, Set<TechnicianSkill> skills) {
        updateContact(firstName, lastName, email, phone);
        replaceSkills(skills);
    }

    public void activate() { active = true; }
    public void deactivate() { active = false; }

    private void updateContact(String firstName, String lastName, String email, String phone) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
    }

    private void replaceSkills(Set<TechnicianSkill> skills) {
        this.skills.clear();
        this.skills.addAll(skills);
        skillsRevision++;
    }

    public UUID getId() { return id; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public boolean isActive() { return active; }
    public Set<TechnicianSkill> getSkills() { return Collections.unmodifiableSet(skills); }
}
