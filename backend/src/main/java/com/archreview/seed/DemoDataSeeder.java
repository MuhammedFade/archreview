package com.archreview.seed;

import com.archreview.attachment.AttachmentService;
import com.archreview.request.AuthModel;
import com.archreview.request.DataClassification;
import com.archreview.request.HostingModel;
import com.archreview.request.Intake;
import com.archreview.request.IntakeJsonConverter;
import com.archreview.request.RequestDtos.Detail;
import com.archreview.request.RequestDtos.RequestForm;
import com.archreview.request.RequestDtos.TransitionRequest;
import com.archreview.request.RequestService;
import com.archreview.review.ChecklistItem;
import com.archreview.review.ChecklistItemRepository;
import com.archreview.review.FindingResult;
import com.archreview.review.ReviewDtos.FindingForm;
import com.archreview.review.ReviewService;
import com.archreview.user.AppUser;
import com.archreview.user.Role;
import com.archreview.user.UserRepository;
import com.archreview.workflow.WorkflowAction;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Fills an empty database with demo users and requests in every workflow state.
 * Runs only with the "demo" profile, and goes through the real services so every
 * request has a genuine audit trail.
 */
@Component
@Profile("demo")
public class DemoDataSeeder implements CommandLineRunner {
    public static final String DEMO_PASSWORD = "Demo123!";
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final RequestService requests;
    private final ReviewService reviews;
    private final AttachmentService attachments;
    private final ChecklistItemRepository checklist;
    private final JdbcTemplate jdbc;

    public DemoDataSeeder(UserRepository users, PasswordEncoder encoder, RequestService requests,
                          ReviewService reviews, AttachmentService attachments,
                          ChecklistItemRepository checklist, JdbcTemplate jdbc) {
        this.users = users;
        this.encoder = encoder;
        this.requests = requests;
        this.reviews = reviews;
        this.attachments = attachments;
        this.checklist = checklist;
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) {
        if (users.count() > 0) {
            backfillIntakes();
            log.info("Demo data skipped: database already has users");
            return;
        }
        AppUser admin = user("admin@example.com", "Morgan Admin", Role.ADMIN);
        AppUser jordan = user("jordan@example.com", "Jordan Lee", Role.REVIEWER);
        AppUser sam = user("sam@example.com", "Sam Rivera", Role.REVIEWER);
        AppUser alex = user("alex@example.com", "Alex Kim", Role.SUBMITTER);
        AppUser taylor = user("taylor@example.com", "Taylor Brooks", Role.SUBMITTER);

        // Approved: clean SaaS tool, decided 12 days after submission.
        Detail payroll = create(alex, "Payroll self-service portal", "Ledgerly",
                "Employees view pay stubs and update direct deposit details without emailing HR.",
                DataClassification.RESTRICTED, HostingModel.SAAS, AuthModel.SSO_SAML,
                "HR system (nightly employee sync), identity provider (SAML)", 850);
        attach(payroll, alex, "ledgerly-architecture.pdf");
        submit(payroll, alex);
        start(payroll, jordan);
        assessAll(payroll, jordan, Map.of("DATA-02", FindingResult.GAP), Set.of("CLOUD-02"));
        decide(payroll, jordan, WorkflowAction.APPROVE,
                "Approved. Track the subprocessor list as a follow-up with the vendor.");
        backdate(payroll.id(), 30, 28, 16);

        // Rejected: local accounts and no MFA on a confidential system.
        Detail survey = create(taylor, "Customer survey platform", "PulseDesk",
                "Marketing wants to run quarterly customer satisfaction surveys and export results.",
                DataClassification.CONFIDENTIAL, HostingModel.SAAS, AuthModel.LOCAL_ACCOUNTS,
                "CRM export (CSV upload, manual)", 25);
        attach(survey, taylor, "pulsedesk-security-overview.pdf");
        submit(survey, taylor);
        start(survey, sam);
        assessAll(survey, sam, Map.of("AUTH-01", FindingResult.GAP, "AUTH-02", FindingResult.GAP,
                "SEC-01", FindingResult.GAP, "MON-01", FindingResult.GAP), Set.of("API-01", "API-02", "INT-02"));
        decide(survey, sam, WorkflowAction.REJECT,
                "Rejected: no SSO and no MFA for admins on a system holding customer contact data. "
                        + "Happy to look again if the vendor's enterprise tier with SAML is chosen.");
        backdate(survey.id(), 21, 20, 6);

        // Changes requested: reviewer sent it back for more detail.
        Detail backup = create(alex, "Laptop backup service", "CloudVault",
                "Automatic backup of employee laptops so lost or broken devices can be restored the same day.",
                DataClassification.CONFIDENTIAL, HostingModel.VENDOR_HOSTED_CLOUD, AuthModel.SSO_OIDC,
                "Device management agent, identity provider (OIDC)", 900);
        attach(backup, alex, "cloudvault-data-flow.png");
        submit(backup, alex);
        start(backup, jordan);
        assess(backup, jordan, "DATA-01", FindingResult.PASS, "AES-256 at rest, TLS 1.3 in transit.");
        assess(backup, jordan, "DATA-02", FindingResult.GAP, "Region of storage isn't stated.");
        assess(backup, jordan, "RES-01", FindingResult.PASS, null);
        decide(backup, jordan, WorkflowAction.REQUEST_CHANGES,
                "Please add the vendor's data residency options and the retention period for deleted devices.");
        requests.comment(backup.id(), "Asked the vendor for their residency documentation, will update this week.", alex);
        backdate(backup.id(), 9, 8, null);

        // In review, partly assessed, with a critical gap so far.
        Detail forms = create(taylor, "Online forms builder", "FormForge",
                "Facilities wants staff to submit maintenance and badge requests through web forms.",
                DataClassification.INTERNAL, HostingModel.SAAS, AuthModel.SSO_OIDC,
                "Ticketing system webhook", 400);
        submit(forms, taylor);
        start(forms, sam);
        assess(forms, sam, "AUTH-01", FindingResult.PASS, "OIDC with the company identity provider.");
        assess(forms, sam, "AUTH-02", FindingResult.GAP, "MFA is optional for workspace owners.");
        assess(forms, sam, "API-01", FindingResult.PASS, null);
        assess(forms, sam, "INT-01", FindingResult.GAP, "Webhook payload isn't documented.");
        requests.comment(forms.id(), "Can you confirm whether the paid tier lets us enforce MFA for owners?", sam);
        backdate(forms.id(), 4, 3, null);

        // In review, assigned to Jordan, nothing assessed yet.
        Detail analytics = create(alex, "Product analytics", "Northbeam Insights",
                "Track feature usage in our customer-facing app to guide the roadmap.",
                DataClassification.CONFIDENTIAL, HostingModel.SAAS, AuthModel.SSO_SAML,
                "JavaScript snippet in the web app, data warehouse export", 60);
        attach(analytics, alex, "northbeam-data-flow.pdf");
        submit(analytics, alex);
        start(analytics, jordan);
        backdate(analytics.id(), 2, 1, null);

        // Submitted, waiting for a reviewer.
        Detail recruiting = create(taylor, "Recruiting pipeline tool", "TalentLoop",
                "Hiring managers track candidates and interview feedback in one place.",
                DataClassification.RESTRICTED, HostingModel.SAAS, AuthModel.SSO_SAML,
                "HR system (new hire handoff), calendar", 120);
        attach(recruiting, taylor, "talentloop-architecture.pdf");
        submit(recruiting, taylor);
        backdate(recruiting.id(), 1, 1, null);

        Detail wiki = create(alex, "Self-hosted team wiki", "Open source (BookStack)",
                "Engineering wants a searchable wiki for runbooks, hosted in our own cloud account.",
                DataClassification.INTERNAL, HostingModel.SELF_HOSTED_CLOUD, AuthModel.SSO_OIDC,
                "Identity provider (OIDC)", 150);
        submit(wiki, alex);

        // Still a draft.
        create(taylor, "Contract e-signature", "SignWell Lite",
                "Legal wants a lightweight e-signature tool for NDAs.",
                DataClassification.CONFIDENTIAL, HostingModel.SAAS, AuthModel.LOCAL_ACCOUNTS, null, 10);

        log.info("Demo data loaded: 5 users, 8 requests. Sign in with any @example.com user and password {}",
                DEMO_PASSWORD);
        log.debug("Admin user id {}", admin.getId());
    }

    private AppUser user(String email, String name, Role role) {
        return users.save(new AppUser(email, name, encoder.encode(DEMO_PASSWORD), role));
    }

    private Detail create(AppUser by, String title, String vendor, String purpose, DataClassification data,
                          HostingModel hosting, AuthModel auth, String integrations, Integer users) {
        return requests.create(new RequestForm(title, vendor, purpose, data, hosting, auth, integrations, users,
                DemoIntakes.BY_TITLE.get(title), null), by);
    }

    /**
     * Demo databases seeded before the review intake existed get the filled-in intake on their
     * demo requests, so the live demo shows the full form. Only touches demo users' requests that
     * have no intake yet, and leaves everything else (status, version, timestamps) as it is.
     */
    private void backfillIntakes() {
        IntakeJsonConverter converter = new IntakeJsonConverter();
        int updated = 0;
        for (Map.Entry<String, Intake> entry : DemoIntakes.BY_TITLE.entrySet()) {
            updated += jdbc.update("""
                    update review_request set intake = ?::jsonb
                    where title = ? and intake is null
                      and submitter_id in (select id from app_user where email like '%@example.com')""",
                    converter.convertToDatabaseColumn(entry.getValue()), entry.getKey());
        }
        if (updated > 0) {
            log.info("Added the review intake to {} demo requests", updated);
        }
    }

    private void attach(Detail r, AppUser by, String filename) {
        attachments.upload(r.id(), filename, placeholder(filename), by);
    }

    /** A tiny file of the right type for the demo: a one-page PDF, or a 1x1 PNG. */
    static byte[] placeholder(String filename) {
        if (filename.endsWith(".png")) {
            return java.util.Base64.getDecoder().decode(
                    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFBQIAX8jx0gAAAABJRU5ErkJggg==");
        }
        String text = "Placeholder diagram for the ArchReview demo: " + filename;
        String pdf = "%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n"
                + "2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n"
                + "3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 612 792]/Contents 4 0 R"
                + "/Resources<</Font<</F1<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>>>>>>>endobj\n"
                + "4 0 obj<</Length " + (text.length() + 40) + ">>stream\nBT /F1 14 Tf 72 720 Td (" + text
                + ") Tj ET\nendstream endobj\ntrailer<</Root 1 0 R>>\n%%EOF\n";
        return pdf.getBytes(StandardCharsets.US_ASCII);
    }

    private void submit(Detail r, AppUser by) {
        requests.transition(r.id(), new TransitionRequest(WorkflowAction.SUBMIT, null), by);
    }

    private void start(Detail r, AppUser by) {
        requests.transition(r.id(), new TransitionRequest(WorkflowAction.START_REVIEW, null), by);
    }

    private void decide(Detail r, AppUser by, WorkflowAction action, String note) {
        requests.transition(r.id(), new TransitionRequest(action, note), by);
    }

    private void assess(Detail r, AppUser by, String code, FindingResult result, String comment) {
        ChecklistItem item = checklist.findAll().stream().filter(i -> i.getCode().equals(code)).findFirst().orElseThrow();
        reviews.record(r.id(), item.getId(), new FindingForm(result, comment), by);
    }

    private void assessAll(Detail r, AppUser by, Map<String, FindingResult> overrides, Set<String> notApplicable) {
        List<ChecklistItem> active = checklist.findByActiveTrueOrderBySortOrderAscIdAsc();
        for (ChecklistItem item : active) {
            FindingResult result = notApplicable.contains(item.getCode()) ? FindingResult.NOT_APPLICABLE
                    : overrides.getOrDefault(item.getCode(), FindingResult.PASS);
            String comment = result == FindingResult.GAP ? "Needs follow-up with the vendor." : null;
            reviews.record(r.id(), item.getId(), new FindingForm(result, comment), by);
        }
    }

    /** Moves the timeline into the past so the dashboard shows realistic turnaround times. */
    private void backdate(Long id, int createdDaysAgo, int submittedDaysAgo, Integer decidedDaysAgo) {
        jdbc.update("""
                update review_request set created_at = now() - make_interval(days => ?),
                    submitted_at = now() - make_interval(days => ?),
                    decided_at = case when ? then now() - make_interval(days => ?) else decided_at end
                where id = ?""",
                createdDaysAgo, submittedDaysAgo, decidedDaysAgo != null, decidedDaysAgo == null ? 0 : decidedDaysAgo, id);
        jdbc.update("""
                update audit_event set created_at = created_at - make_interval(days => ?)
                where request_id = ? and action in ('CREATED', 'ATTACHMENT_ADDED')""", createdDaysAgo, id);
    }
}
