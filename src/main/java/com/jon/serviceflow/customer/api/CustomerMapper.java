package com.jon.serviceflow.customer.api;

import com.jon.serviceflow.common.api.DtoMapper;
import com.jon.serviceflow.customer.domain.Customer;
import org.springframework.stereotype.Component;

@Component
public class CustomerMapper implements DtoMapper<Customer, CustomerResponse> {

    @Override
    public CustomerResponse toDto(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getEmail(),
                customer.getPhone(),
                customer.isActive(),
                customer.getCreatedAt(),
                customer.getUpdatedAt(),
                customer.getVersion());
    }
}
