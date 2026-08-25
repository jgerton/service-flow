package com.jon.serviceflow.technician;

import static com.jon.serviceflow.technician.domain.TechnicianSkill.ELECTRICAL;
import static com.jon.serviceflow.technician.domain.TechnicianSkill.HVAC;
import static com.jon.serviceflow.technician.domain.TechnicianSkill.PLUMBING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;
import com.jon.serviceflow.technician.api.TechnicianCreateRequest;
import com.jon.serviceflow.technician.api.TechnicianResponse;
import com.jon.serviceflow.technician.api.TechnicianUpdateRequest;
import com.jon.serviceflow.technician.application.TechnicianService;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import com.jon.serviceflow.support.PostgreSQLIntegrationTest;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

class TechnicianPostgreSQLIT extends PostgreSQLIntegrationTest {

    @Autowired
    private TechnicianService service;

    @Autowired
    private TechnicianRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanTechnicians() {
        repository.deleteAll();
        repository.flush();
    }

    @Test
    void flywayCreatesNormalizedUniqueAndIndexedSkills() {
        TechnicianResponse technician = create("Alex", "Rivera", "alex@example.com", Set.of(PLUMBING));

        assertThatThrownBy(() -> jdbcTemplate.update(
                        "insert into technician_skills (technician_id, skill) values (?, ?)",
                        technician.id(),
                        "PLUMBING"))
                .isInstanceOf(DataIntegrityViolationException.class);

        Integer matchingIndexes = jdbcTemplate.queryForObject(
                "select count(*) from pg_indexes where tablename = 'technician_skills' "
                        + "and indexname = 'idx_technician_skills_skill_technician'",
                Integer.class);
        assertThat(matchingIndexes).isEqualTo(1);
    }

    @Test
    void persistsAndLoadsAllMappedFieldsAndSkills() {
        TechnicianResponse created = create(
                "Alex", "Rivera", "alex.rivera@example.com", Set.of(PLUMBING, ELECTRICAL));

        TechnicianResponse loaded = service.get(created.id());

        assertThat(loaded.skills()).containsExactlyInAnyOrder(PLUMBING, ELECTRICAL);
        assertThat(loaded.active()).isTrue();
        assertThat(loaded.createdAt()).isNotNull();
        assertThat(loaded.updatedAt()).isNotNull();
        assertThat(loaded.version()).isZero();
    }

    @Test
    void normalizesEmailAndRejectsDuplicateRegardlessOfCaseOrWhitespace() {
        TechnicianResponse created = create(
                "Alex", "Rivera", " Alex.Rivera@Example.COM ", Set.of(PLUMBING));

        assertThat(created.email()).isEqualTo("alex.rivera@example.com");
        assertThatThrownBy(() -> create(
                        "Other", "Person", "ALEX.RIVERA@example.com", Set.of(ELECTRICAL)))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_EXISTS));
    }

    @Test
    void composesQueryActiveAndSkillFiltersWithDeterministicPaging() {
        create("Alex", "Zulu", "alex.zulu@example.com", Set.of(PLUMBING, HVAC));
        create("Alex", "Able", "alex.able@example.com", Set.of(PLUMBING));
        TechnicianResponse inactive =
                create("Alex", "Baker", "alex.baker@example.com", Set.of(PLUMBING));
        create("Morgan", "Able", "morgan@example.com", Set.of(PLUMBING));
        service.deactivate(inactive.id());

        var firstPage = service.search("alex", true, PLUMBING, 0, 1, null);
        var secondPage = service.search("alex", true, PLUMBING, 1, 1, null);

        assertThat(firstPage.totalElements()).isEqualTo(2);
        assertThat(firstPage.totalPages()).isEqualTo(2);
        assertThat(firstPage.items()).extracting(TechnicianResponse::lastName).containsExactly("Able");
        assertThat(secondPage.items()).extracting(TechnicianResponse::lastName).containsExactly("Zulu");
    }

    @Test
    void activateAndDeactivateArePersistentAndIdempotent() {
        TechnicianResponse created = create("Alex", "Rivera", "alex@example.com", Set.of(PLUMBING));

        TechnicianResponse deactivated = service.deactivate(created.id());
        TechnicianResponse deactivatedAgain = service.deactivate(created.id());
        TechnicianResponse activated = service.activate(created.id());
        TechnicianResponse activatedAgain = service.activate(created.id());

        assertThat(deactivated.active()).isFalse();
        assertThat(deactivatedAgain.version()).isEqualTo(deactivated.version());
        assertThat(activated.active()).isTrue();
        assertThat(activatedAgain.version()).isEqualTo(activated.version());
        assertThat(service.get(created.id()).active()).isTrue();
    }

    @Test
    void rejectsStaleUpdateWithStableConcurrentModificationCode() {
        TechnicianResponse original = create("Alex", "Rivera", "alex@example.com", Set.of(PLUMBING));
        TechnicianUpdateRequest firstUpdate = new TechnicianUpdateRequest(
                "Alex", "Rivera", "alex@example.com", "907-555-0199", Set.of(PLUMBING), original.version());
        TechnicianUpdateRequest staleUpdate = new TechnicianUpdateRequest(
                "Alex", "Changed", "alex@example.com", "907-555-0188", Set.of(HVAC), original.version());

        TechnicianResponse updated = service.update(original.id(), firstUpdate);

        assertThat(updated.version()).isGreaterThan(original.version());
        assertThatThrownBy(() -> service.update(original.id(), staleUpdate))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(ErrorCode.CONCURRENT_MODIFICATION));
        assertThat(service.get(original.id()).lastName()).isEqualTo("Rivera");
    }

    private TechnicianResponse create(String firstName, String lastName, String email, Set<com.jon.serviceflow.technician.domain.TechnicianSkill> skills) {
        return service.create(new TechnicianCreateRequest(
                firstName, lastName, email, "907-555-0100", skills));
    }
}
