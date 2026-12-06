package com.insure.app.service;

import com.insure.app.domain.Customer;
import com.insure.app.domain.KycStatus;
import com.insure.app.repository.CustomerRepository;
import com.insure.app.service.exception.BusinessRuleException;
import com.insure.app.service.exception.NotFoundException;
import com.insure.app.web.dto.CustomerRequest;
import com.insure.app.web.dto.CustomerResponse;
import com.insure.app.web.dto.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Customer onboarding: registration and the KYC (identity check) decision. */
@Service
@Transactional
public class CustomerService {

    private final CustomerRepository customers;

    public CustomerService(CustomerRepository customers) {
        this.customers = customers;
    }

    public CustomerResponse register(CustomerRequest request) {
        if (customers.existsByEmailIgnoreCase(request.email())) {
            throw new BusinessRuleException("A customer with email " + request.email() + " already exists");
        }
        Customer c = new Customer();
        c.setEmail(request.email().trim().toLowerCase());
        c.setFirstName(request.firstName().trim());
        c.setLastName(request.lastName().trim());
        c.setDateOfBirth(request.dateOfBirth());
        c.setAddress(request.address());
        c.setPhone(request.phone());
        c.setKycStatus(KycStatus.PENDING);
        return CustomerResponse.from(customers.save(c));
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(Long id) {
        return CustomerResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> search(String q, KycStatus kyc, Pageable pageable) {
        String term = (q == null || q.isBlank()) ? null : q.trim();
        return PageResponse.of(customers.search(term, kyc, pageable), CustomerResponse::from);
    }

    /** Records the KYC outcome. A verified customer stays verified. */
    public CustomerResponse decideKyc(Long id, KycStatus decision) {
        if (decision == KycStatus.PENDING) {
            throw new BusinessRuleException("KYC decision must be VERIFIED or REJECTED");
        }
        Customer c = find(id);
        if (c.getKycStatus() == KycStatus.VERIFIED) {
            throw new BusinessRuleException("Customer " + id + " is already VERIFIED");
        }
        c.setKycStatus(decision);
        return CustomerResponse.from(c);
    }

    Customer find(Long id) {
        return customers.findById(id).orElseThrow(() -> new NotFoundException("Customer", id));
    }
}
