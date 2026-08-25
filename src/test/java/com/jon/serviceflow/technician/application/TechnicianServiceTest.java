package com.jon.serviceflow.technician.application;

import static com.jon.serviceflow.technician.domain.TechnicianSkill.ELECTRICAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jon.serviceflow.common.api.ApiException;
import com.jon.serviceflow.common.api.ErrorCode;
import com.jon.serviceflow.technician.api.TechnicianCreateRequest;
import com.jon.serviceflow.technician.api.TechnicianMapper;
import com.jon.serviceflow.technician.domain.Technician;
import com.jon.serviceflow.technician.persistence.TechnicianRepository;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TechnicianServiceTest {

    private Map<UUID, Technician> technicians;
    private int flushCount;
    private TechnicianService service;

    @BeforeEach
    void setUp() {
        technicians = new HashMap<>();
        flushCount = 0;
        service = new TechnicianService(fakeRepository(), new TechnicianMapper());
    }

    @Test
    void normalizesContactDataWhenCreating() {
        var response = service.create(new TechnicianCreateRequest(
                "  Alex ", " Rivera  ", " Alex.Rivera@Example.COM ", "+1 (907) 555-0100", Set.of(ELECTRICAL)));

        assertThat(response.firstName()).isEqualTo("Alex");
        assertThat(response.lastName()).isEqualTo("Rivera");
        assertThat(response.email()).isEqualTo("alex.rivera@example.com");
    }

    @Test
    void reportsDuplicateNormalizedEmailWithStableCode() {
        service.create(new TechnicianCreateRequest(
                "First", "Person", "alex@example.com", "907-555-0100", Set.of(ELECTRICAL)));

        assertThatThrownBy(() -> service.create(new TechnicianCreateRequest(
                        "Alex", "Rivera", " ALEX@example.com ", "907-555-0101", Set.of(ELECTRICAL))))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_EXISTS));
    }

    @Test
    void repeatedActivationIsIdempotent() {
        Technician technician = new Technician(
                UUID.randomUUID(), "Alex", "Rivera", "alex@example.com", "907-555-0100", Set.of(ELECTRICAL));
        technicians.put(technician.getId(), technician);

        assertThat(service.activate(technician.getId()).active()).isTrue();

        assertThat(flushCount).isZero();
    }

    private TechnicianRepository fakeRepository() {
        return (TechnicianRepository) Proxy.newProxyInstance(
                TechnicianRepository.class.getClassLoader(),
                new Class<?>[] {TechnicianRepository.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "saveAndFlush" -> {
                        Technician entity = (Technician) arguments[0];
                        technicians.put(entity.getId(), entity);
                        yield entity;
                    }
                    case "findById" -> Optional.ofNullable(technicians.get((UUID) arguments[0]));
                    case "existsByEmail" -> technicians.values().stream()
                            .anyMatch(entity -> entity.getEmail().equals(arguments[0]));
                    case "existsByEmailAndIdNot" -> technicians.values().stream()
                            .anyMatch(entity -> entity.getEmail().equals(arguments[0])
                                    && !entity.getId().equals(arguments[1]));
                    case "flush" -> {
                        flushCount++;
                        yield null;
                    }
                    case "toString" -> "FakeTechnicianRepository";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == arguments[0];
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }
}
