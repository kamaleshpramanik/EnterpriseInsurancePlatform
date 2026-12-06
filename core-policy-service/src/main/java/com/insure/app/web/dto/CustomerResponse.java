package com.insure.app.web.dto;

import com.insure.app.domain.Customer;
import com.insure.app.domain.KycStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record CustomerResponse(Long id, String email, String firstName, String lastName,
                               LocalDate dateOfBirth, String address, String phone,
                               KycStatus kycStatus, LocalDateTime createdAt) {
    public static CustomerResponse from(Customer c) {
        return new CustomerResponse(c.getId(), c.getEmail(), c.getFirstName(), c.getLastName(),
                c.getDateOfBirth(), c.getAddress(), c.getPhone(), c.getKycStatus(), c.getCreatedAt());
    }
}
