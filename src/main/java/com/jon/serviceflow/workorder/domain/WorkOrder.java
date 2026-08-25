package com.jon.serviceflow.workorder.domain;

import com.jon.serviceflow.common.persistence.AuditableVersionedEntity;
import com.jon.serviceflow.customer.domain.Customer;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.workorder.WorkOrderStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.OptimisticLock;

@Entity
@Table(name = "work_orders")
public class WorkOrder extends AuditableVersionedEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "technician_id")
    private Technician technician;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @Column(name = "service_address", nullable = false, length = 255)
    private String serviceAddress;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "work_order_required_skills",
            joinColumns = @JoinColumn(name = "work_order_id"))
    @Column(name = "skill", nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    @OptimisticLock(excluded = true)
    private Set<TechnicianSkill> requiredSkills = EnumSet.noneOf(TechnicianSkill.class);

    @Column(name = "required_skills_revision", nullable = false)
    private long requiredSkillsRevision;

    @Column(name = "scheduled_start")
    private OffsetDateTime scheduledStart;

    @Column(name = "scheduled_end")
    private OffsetDateTime scheduledEnd;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private WorkOrderStatus status;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    protected WorkOrder() {}

    public WorkOrder(
            UUID id,
            Customer customer,
            String title,
            String description,
            String serviceAddress,
            Set<TechnicianSkill> requiredSkills) {
        this(
                id,
                customer,
                null,
                title,
                description,
                serviceAddress,
                requiredSkills,
                null,
                null,
                WorkOrderStatus.NEW,
                null);
    }

    WorkOrder(
            UUID id,
            Customer customer,
            Technician technician,
            String title,
            String description,
            String serviceAddress,
            Set<TechnicianSkill> requiredSkills,
            OffsetDateTime scheduledStart,
            OffsetDateTime scheduledEnd,
            WorkOrderStatus status,
            OffsetDateTime completedAt) {
        this.id = Objects.requireNonNull(id);
        this.customer = Objects.requireNonNull(customer);
        this.technician = technician;
        this.title = Objects.requireNonNull(title);
        this.description = description;
        this.serviceAddress = Objects.requireNonNull(serviceAddress);
        replaceRequiredSkills(requiredSkills);
        this.scheduledStart = scheduledStart;
        this.scheduledEnd = scheduledEnd;
        this.status = Objects.requireNonNull(status);
        this.completedAt = completedAt;
        validateLifecycleState();
    }

    public void updateDetails(
            Customer customer,
            String title,
            String description,
            String serviceAddress,
            Set<TechnicianSkill> requiredSkills) {
        Objects.requireNonNull(customer);
        Objects.requireNonNull(title);
        Objects.requireNonNull(serviceAddress);
        validateRequiredSkills(requiredSkills);
        this.customer = customer;
        this.title = title;
        this.description = description;
        this.serviceAddress = serviceAddress;
        replaceRequiredSkills(requiredSkills);
    }

    public void assign(
            Technician technician,
            OffsetDateTime start,
            OffsetDateTime end,
            WorkOrderTransitionPolicy transitions) {
        Objects.requireNonNull(technician, "technician is required");
        validateScheduleRange(start, end, true);
        WorkOrderStatus target = start == null ? WorkOrderStatus.NEW : WorkOrderStatus.SCHEDULED;
        requireCommandTransition(target, transitions);
        this.technician = technician;
        this.scheduledStart = start;
        this.scheduledEnd = end;
        this.status = target;
        validateLifecycleState();
    }

    public void schedule(
            OffsetDateTime start,
            OffsetDateTime end,
            WorkOrderTransitionPolicy transitions) {
        validateScheduleRange(start, end, false);
        requireCommandTransition(WorkOrderStatus.SCHEDULED, transitions);
        if (technician == null) {
            throw new IllegalStateException("an assigned technician is required before scheduling");
        }
        this.scheduledStart = start;
        this.scheduledEnd = end;
        this.status = WorkOrderStatus.SCHEDULED;
        validateLifecycleState();
    }

    public void unassign(WorkOrderTransitionPolicy transitions) {
        requireCommandTransition(WorkOrderStatus.NEW, transitions);
        technician = null;
        scheduledStart = null;
        scheduledEnd = null;
        status = WorkOrderStatus.NEW;
        validateLifecycleState();
    }

    public void cancel(WorkOrderTransitionPolicy transitions) {
        transitionTo(WorkOrderStatus.CANCELLED, transitions);
    }

    public void start(WorkOrderTransitionPolicy transitions) {
        transitionTo(WorkOrderStatus.IN_PROGRESS, transitions);
    }

    public void complete(WorkOrderTransitionPolicy transitions, OffsetDateTime completionTime) {
        Objects.requireNonNull(completionTime);
        transitionTo(WorkOrderStatus.COMPLETED, transitions);
        completedAt = completionTime;
    }

    private void transitionTo(WorkOrderStatus target, WorkOrderTransitionPolicy transitions) {
        Objects.requireNonNull(transitions).requireAllowed(status, target);
        status = target;
    }

    private void requireCommandTransition(WorkOrderStatus target, WorkOrderTransitionPolicy transitions) {
        Objects.requireNonNull(transitions);
        if (status != target) {
            transitions.requireAllowed(status, target);
        }
    }

    private static void validateScheduleRange(
            OffsetDateTime start, OffsetDateTime end, boolean bothMayBeAbsent) {
        if ((start == null) != (end == null)) {
            throw new IllegalArgumentException("schedule timestamps must both be provided or both be absent");
        }
        if (!bothMayBeAbsent && start == null) {
            throw new IllegalArgumentException("schedule timestamps are required");
        }
        if (start != null && !end.isAfter(start)) {
            throw new IllegalArgumentException("scheduled end must be after scheduled start");
        }
    }

    private void replaceRequiredSkills(Set<TechnicianSkill> skills) {
        validateRequiredSkills(skills);
        requiredSkills.clear();
        requiredSkills.addAll(skills);
        requiredSkillsRevision++;
    }

    private static void validateRequiredSkills(Set<TechnicianSkill> skills) {
        Objects.requireNonNull(skills, "required skills are required");
        if (skills.isEmpty()) {
            throw new IllegalArgumentException("at least one required skill is required");
        }
        if (skills.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("required skills cannot contain null");
        }
    }

    private void validateLifecycleState() {
        boolean hasStart = scheduledStart != null;
        boolean hasEnd = scheduledEnd != null;
        if (hasStart != hasEnd) {
            throw new IllegalArgumentException("schedule timestamps must both be provided or both be absent");
        }
        if (hasStart && !scheduledEnd.isAfter(scheduledStart)) {
            throw new IllegalArgumentException("scheduled end must be after scheduled start");
        }
        if (hasStart && technician == null) {
            throw new IllegalArgumentException("a scheduled work order requires a technician");
        }
        if (status == WorkOrderStatus.NEW && hasStart) {
            throw new IllegalArgumentException("a new work order cannot retain a schedule");
        }
        if ((status == WorkOrderStatus.SCHEDULED
                        || status == WorkOrderStatus.IN_PROGRESS
                        || status == WorkOrderStatus.COMPLETED)
                && (!hasStart || technician == null)) {
            throw new IllegalArgumentException("an active lifecycle status requires an assignment and schedule");
        }
        if ((status == WorkOrderStatus.COMPLETED) != (completedAt != null)) {
            throw new IllegalArgumentException("completedAt must be present if and only if status is completed");
        }
    }

    public UUID getId() {
        return id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Technician getTechnician() {
        return technician;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getServiceAddress() {
        return serviceAddress;
    }

    public Set<TechnicianSkill> getRequiredSkills() {
        return Collections.unmodifiableSet(requiredSkills);
    }

    public OffsetDateTime getScheduledStart() {
        return scheduledStart;
    }

    public OffsetDateTime getScheduledEnd() {
        return scheduledEnd;
    }

    public WorkOrderStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCompletedAt() {
        return completedAt;
    }
}
