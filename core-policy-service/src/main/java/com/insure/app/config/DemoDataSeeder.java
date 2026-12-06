package com.insure.app.config;

import com.insure.app.domain.AppUser;
import com.insure.app.domain.KycStatus;
import com.insure.app.domain.Role;
import com.insure.app.repository.AppUserRepository;
import com.insure.app.repository.CustomerRepository;
import com.insure.app.security.CurrentUser;
import com.insure.app.service.ClaimService;
import com.insure.app.service.CustomerService;
import com.insure.app.service.PolicyService;
import com.insure.app.web.dto.ClaimRequest;
import com.insure.app.web.dto.CustomerRequest;
import com.insure.app.web.dto.PolicyRequest;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * On first start: creates one demo user per role, and (unless app.seed-demo-data=false)
 * sample customers, policies and claims in every workflow state. Runs only on an empty
 * database, so it never overwrites real data. Wipe the volume to get a fresh demo.
 * Premiums are given explicitly so seeding does not depend on the pricing service being up.
 */
@Component
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final AppUserRepository users;
    private final CustomerRepository customerRepo;
    private final PasswordEncoder encoder;
    private final CustomerService customers;
    private final PolicyService policies;
    private final ClaimService claims;
    private final Clock clock;
    private final JdbcTemplate jdbc;
    private final boolean seedBusinessData;
    private final String demoPassword;

    public DemoDataSeeder(AppUserRepository users, CustomerRepository customerRepo, PasswordEncoder encoder,
                          CustomerService customers, PolicyService policies, ClaimService claims, Clock clock,
                          JdbcTemplate jdbc,
                          @Value("${app.seed-demo-data:true}") boolean seedBusinessData,
                          @Value("${app.demo-password:demo123}") String demoPassword) {
        this.users = users;
        this.customerRepo = customerRepo;
        this.encoder = encoder;
        this.customers = customers;
        this.policies = policies;
        this.claims = claims;
        this.clock = clock;
        this.jdbc = jdbc;
        this.seedBusinessData = seedBusinessData;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (users.count() == 0) {
            String hash = encoder.encode(demoPassword);
            users.save(new AppUser("admin", hash, "Asha Admin", Role.ADMIN));
            users.save(new AppUser("underwriter", hash, "Uday Underwriter", Role.UNDERWRITER));
            users.save(new AppUser("adjuster", hash, "Aditi Adjuster", Role.CLAIMS_ADJUSTER));
            users.save(new AppUser("agent", hash, "Arjun Agent", Role.AGENT));
            log.info("Created demo users admin, underwriter, adjuster, agent");
        }
        if (seedBusinessData && customerRepo.count() == 0) {
            seedBusinessData();
            log.info("Seeded demo customers, policies and claims");
        }
    }

    private void seedBusinessData() {
        CurrentUser agent = actor("agent");
        CurrentUser adjuster = actor("adjuster");
        CurrentUser admin = actor("admin");
        LocalDate today = LocalDate.now(clock);

        long priya = customer("priya.sharma@example.com", "Priya", "Sharma", "1988-04-12", "Bengaluru", KycStatus.VERIFIED);
        long rahul = customer("rahul.verma@example.com", "Rahul", "Verma", "1979-09-30", "Pune", KycStatus.VERIFIED);
        long meera = customer("meera.iyer@example.com", "Meera", "Iyer", "1992-01-18", "Chennai", KycStatus.VERIFIED);
        customer("vikram.singh@example.com", "Vikram", "Singh", "1985-11-05", "Delhi", KycStatus.PENDING);
        customer("neha.das@example.com", "Neha", "Das", "1995-07-22", "Kolkata", KycStatus.REJECTED);

        long priyaAuto = activePolicy(priya, "AUTO", today.minusMonths(3), 1_500_000, 21_000);
        long priyaHome = activePolicy(priya, "HOME", today.minusMonths(8), 5_000_000, 40_000);
        long rahulLife = activePolicy(rahul, "LIFE", today.minusYears(1).plusMonths(2), 10_000_000, 30_000);
        policies.create(new PolicyRequest(meera, "AUTO", today.plusDays(7), today.plusDays(7).plusYears(1),
                new BigDecimal("800000"), new BigDecimal("28320")));               // PENDING
        long meeraHome = activePolicy(meera, "HOME", today.minusMonths(5), 3_000_000, 24_000);
        policies.cancel(meeraHome);                                                // CANCELLED

        // A claim in each workflow state
        claims.file(new ClaimRequest(priyaAuto, today.minusDays(10), new BigDecimal("45000"),
                "Rear bumper damage in parking lot"), agent);                      // FILED
        long c2 = claims.file(new ClaimRequest(priyaHome, today.minusDays(40), new BigDecimal("120000"),
                "Water leakage damaged kitchen cabinets"), agent).id();
        claims.assign(c2, adjuster.id(), admin);                                   // UNDER_REVIEW
        long c3 = claims.file(new ClaimRequest(priyaAuto, today.minusDays(30), new BigDecimal("18000"),
                "Windshield cracked by stone"), agent).id();
        claims.assign(c3, adjuster.id(), admin);
        claims.approve(c3, "Photos and garage estimate verified", adjuster);       // APPROVED
        long c4 = claims.file(new ClaimRequest(rahulLife, today.minusDays(20), new BigDecimal("250000"),
                "Hospitalisation claim"), agent).id();
        claims.assign(c4, adjuster.id(), admin);
        claims.reject(c4, "Treatment not covered under policy terms", adjuster);   // REJECTED
        long c5 = claims.file(new ClaimRequest(priyaHome, today.minusDays(90), new BigDecimal("30000"),
                "Burglary: stolen electronics"), agent).id();
        claims.assign(c5, adjuster.id(), admin);
        claims.approve(c5, "Police report matched", adjuster);
        claims.close(c5, "Payment released", adjuster);                            // CLOSED

        // Spread the sample workflow over realistic dates (the day after each incident onwards),
        // so the dashboard shows claims per month and a real decision time.
        jdbc.update("""
            update claims set created_at = incident_date + interval '1 day 10 hours'
            """);
        jdbc.update("""
            update claim_events e set event_ts = c.incident_date + interval '1 day' + case e.event_type
                when 'FILED' then interval '10 hours'
                when 'ASSIGNED' then interval '1 day 2 hours'
                when 'APPROVED' then interval '3 days 5 hours'
                when 'REJECTED' then interval '2 days 7 hours'
                else interval '6 days' end
            from claims c where c.id = e.claim_id
            """);
    }

    private long customer(String email, String first, String last, String dob, String city, KycStatus kyc) {
        long id = customers.register(new CustomerRequest(email, first, last, LocalDate.parse(dob),
                city + ", India", null)).id();
        if (kyc != KycStatus.PENDING) {
            customers.decideKyc(id, kyc);
        }
        return id;
    }

    private long activePolicy(long customerId, String product, LocalDate start, long coverage, long premium) {
        long id = policies.create(new PolicyRequest(customerId, product, start, start.plusYears(1).minusDays(1),
                BigDecimal.valueOf(coverage), BigDecimal.valueOf(premium))).id();
        policies.activate(id);
        return id;
    }

    private CurrentUser actor(String username) {
        AppUser u = users.findByUsername(username).orElseThrow();
        return new CurrentUser(u.getId(), u.getUsername(), u.getRole());
    }
}
