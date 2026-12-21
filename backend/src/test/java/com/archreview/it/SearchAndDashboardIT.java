package com.archreview.it;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.archreview.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SearchAndDashboardIT extends IntegrationTest {
    String alex;
    String taylor;
    String jordan;
    long approved;
    long risky;
    long draft;

    @BeforeEach
    void data() throws Exception {
        alex = tokenFor("alex@example.com", Role.SUBMITTER);
        taylor = tokenFor("taylor@example.com", Role.SUBMITTER);
        jordan = tokenFor("jordan@example.com", Role.REVIEWER);

        approved = createRequest(alex, "Expense tracking", "INTERNAL");
        transition(alex, approved, "SUBMIT", null);
        transition(jordan, approved, "START_REVIEW", null);
        assessAll(jordan, approved);
        transition(jordan, approved, "APPROVE", null).andExpect(status().isOk());

        risky = createRequest(taylor, "Customer survey", "INTERNAL");
        transition(taylor, risky, "SUBMIT", null);
        transition(jordan, risky, "START_REVIEW", null);
        assessAll(jordan, risky, "AUTH-01", "AUTH-02", "DATA-01", "SEC-01", "NET-01");

        draft = createRequest(alex, "Draft wiki", "INTERNAL");
    }

    @Test
    void filterByStatusRiskAndText() throws Exception {
        getAs(jordan, "/api/requests?status=APPROVED").andExpect(jsonPath("$.items[*].id", contains((int) approved)));
        getAs(jordan, "/api/requests?status=DRAFT&status=IN_REVIEW").andExpect(jsonPath("$.totalItems").value(2));
        getAs(jordan, "/api/requests?risk=HIGH&risk=CRITICAL").andExpect(jsonPath("$.items[*].id", contains((int) risky)));
        getAs(jordan, "/api/requests?q=SURVEY").andExpect(jsonPath("$.items[*].id", contains((int) risky)));
        getAs(jordan, "/api/requests?q=acme").andExpect(jsonPath("$.totalItems").value(3));
        // LIKE wildcards in the search box are treated as text.
        getAs(jordan, "/api/requests?q=%25").andExpect(jsonPath("$.totalItems").value(0));
        getAs(jordan, "/api/requests?assignedToMe=true").andExpect(jsonPath("$.totalItems").value(2));
    }

    @Test
    void sortingAndPaging() throws Exception {
        getAs(jordan, "/api/requests?sort=riskScore&dir=desc&size=1")
                .andExpect(jsonPath("$.items[0].id").value(risky))
                .andExpect(jsonPath("$.totalPages").value(3));
        getAs(jordan, "/api/requests?sort=title&dir=asc")
                .andExpect(jsonPath("$.items[*].title", contains("Customer survey", "Draft wiki", "Expense tracking")));
        getAs(jordan, "/api/requests?sort=password&size=1000").andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void submittersCannotWidenTheirSearch() throws Exception {
        getAs(alex, "/api/requests?q=survey").andExpect(jsonPath("$.totalItems").value(0));
        getAs(alex, "/api/requests").andExpect(jsonPath("$.totalItems").value(2));
    }

    @Test
    void dashboardCountsForStaffAndSubmitters() throws Exception {
        getAs(jordan, "/api/dashboard").andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.byStatus.APPROVED").value(1))
                .andExpect(jsonPath("$.byStatus.IN_REVIEW").value(1))
                .andExpect(jsonPath("$.byStatus.DRAFT").value(1))
                .andExpect(jsonPath("$.assignedToMe").value(1))
                .andExpect(jsonPath("$.byRisk.LOW").value(1))
                .andExpect(jsonPath("$.topGapCategories[0].category").value("AUTHENTICATION"))
                .andExpect(jsonPath("$.topGapCategories[0].gaps").value(2))
                .andExpect(jsonPath("$.averageDaysToDecision").value(0.0))
                .andExpect(jsonPath("$.recentActivity.length()").value(10));

        getAs(alex, "/api/dashboard")
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.topGapCategories.length()").value(0))
                .andExpect(jsonPath("$.recentActivity[*].requestTitle",
                        org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.not("Customer survey"))));
    }
}
