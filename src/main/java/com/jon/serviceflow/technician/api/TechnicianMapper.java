package com.jon.serviceflow.technician.api;

import com.jon.serviceflow.common.api.DtoMapper;
import com.jon.serviceflow.technician.domain.Technician;
import org.springframework.stereotype.Component;

@Component
public class TechnicianMapper implements DtoMapper<Technician, TechnicianResponse> {

    @Override
    public TechnicianResponse toDto(Technician technician) {
        return new TechnicianResponse(
                technician.getId(),
                technician.getFirstName(),
                technician.getLastName(),
                technician.getEmail(),
                technician.getPhone(),
                technician.getSkills(),
                technician.isActive(),
                technician.getVersion(),
                technician.getCreatedAt(),
                technician.getUpdatedAt());
    }
}
