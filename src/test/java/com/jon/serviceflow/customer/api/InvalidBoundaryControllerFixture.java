package com.jon.serviceflow.customer.api;

import com.jon.architecturefixtures.TechnicianEntityFixture;
import com.jon.serviceflow.technician.persistence.TechnicianRepositoryFixture;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public abstract class InvalidBoundaryControllerFixture {

    private final TechnicianRepositoryFixture repository;

    public InvalidBoundaryControllerFixture(TechnicianRepositoryFixture repository) {
        this.repository = repository;
    }

    @GetMapping("/architecture-test-fixture")
    public ResponseEntity<List<TechnicianEntityFixture>> entities() {
        return ResponseEntity.ok(repository.findAll());
    }
}
