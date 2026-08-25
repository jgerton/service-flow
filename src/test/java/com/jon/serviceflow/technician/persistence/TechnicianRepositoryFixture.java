package com.jon.serviceflow.technician.persistence;

import com.jon.architecturefixtures.TechnicianEntityFixture;
import java.util.List;

public interface TechnicianRepositoryFixture {

    List<TechnicianEntityFixture> findAll();
}
