package com.jon.serviceflow.technician.persistence;

import com.jon.serviceflow.technician.domain.TechnicianSkill;
import com.jon.serviceflow.technician.domain.Technician;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TechnicianRepository extends JpaRepository<Technician, UUID> {

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, UUID id);

    @Override
    @EntityGraph(attributePaths = "skills")
    Optional<Technician> findById(UUID id);

    @Query(
            value = """
                    select distinct t from Technician t
                    left join t.skills s
                    where (:query is null
                           or lower(t.firstName) like :query escape '!'
                           or lower(t.lastName) like :query escape '!'
                           or lower(t.email) like :query escape '!'
                           or lower(t.phone) like :query escape '!')
                      and (:active is null or t.active = :active)
                      and (:skill is null or s = :skill)
                    """,
            countQuery = """
                    select count(distinct t.id) from Technician t
                    left join t.skills s
                    where (:query is null
                           or lower(t.firstName) like :query escape '!'
                           or lower(t.lastName) like :query escape '!'
                           or lower(t.email) like :query escape '!'
                           or lower(t.phone) like :query escape '!')
                      and (:active is null or t.active = :active)
                      and (:skill is null or s = :skill)
                    """)
    Page<Technician> search(
            @Param("query") String query,
            @Param("active") Boolean active,
            @Param("skill") TechnicianSkill skill,
            Pageable pageable);
}
