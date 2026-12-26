package com.archreview.seed;

import static com.archreview.request.Intake.AccessMethod.API;
import static com.archreview.request.Intake.AccessMethod.DESKTOP_CLIENT;
import static com.archreview.request.Intake.AccessMethod.MOBILE_APP;
import static com.archreview.request.Intake.AccessMethod.PUBLIC_INTERNET;
import static com.archreview.request.Intake.AccessMethod.SSO_PORTAL;
import static com.archreview.request.Intake.AccessMethod.VPN_ONLY;
import static com.archreview.request.Intake.AccessMethod.WEB_BROWSER;

import com.archreview.request.Intake;
import com.archreview.request.Intake.AiDataUse;
import com.archreview.request.Intake.AiDetails;
import com.archreview.request.Intake.AiModelType;
import com.archreview.request.Intake.ApplicationType;
import com.archreview.request.Intake.Connection;
import com.archreview.request.Intake.DataType;
import com.archreview.request.Intake.EncryptionLevel;
import com.archreview.request.Intake.KeyManagement;
import com.archreview.request.Intake.Maintainer;
import com.archreview.request.Intake.ProductType;
import com.archreview.request.Intake.StorageEncryption;
import com.archreview.request.Intake.StorageType;
import com.archreview.request.Intake.TlsVersion;
import com.archreview.request.Intake.TransitEncryption;
import com.archreview.request.Intake.UserType;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Filled-in review intakes for the demo requests, keyed by request title. */
final class DemoIntakes {
    private DemoIntakes() {
    }

    private static TransitEncryption tls13() {
        return new TransitEncryption(TlsVersion.TLS_1_3, false, "Vendor enforces HTTPS with HSTS.");
    }

    static final Map<String, Intake> BY_TITLE = Map.of(
            "Payroll self-service portal", new Intake(
                    "Employees must see pay stubs for the last 7 years, change direct deposit details with a second "
                            + "factor, and HR must get an audit log of every banking change.",
                    "Ledgerly keeps 10 years of stubs, requires MFA before banking changes and exports a change log "
                            + "to our SIEM. It was the only shortlisted vendor with SAML and SCIM on the standard plan.",
                    "HR keeps the employee record as the source of truth; Ledgerly only receives a nightly sync.",
                    ApplicationType.SAAS_PLATFORM, "Vendor's AWS tenancy, us-east-1 with a us-west-2 replica",
                    Maintainer.VENDOR, "HR systems team owns configuration and the SCIM connector.",
                    "Multi-tenant SaaS. Employees reach it through the SSO portal. A nightly SFTP job pushes the "
                            + "employee file from the HR system; SCIM provisions and removes accounts.",
                    Set.of(UserType.INTERNAL), Set.of(WEB_BROWSER, MOBILE_APP, SSO_PORTAL),
                    Set.of(DataType.RESTRICTED, DataType.PERSONAL_DATA, DataType.FINANCIAL),
                    ProductType.SAAS_SUBSCRIPTION, false, null,
                    "Diagram shows the SSO flow, the nightly SFTP sync and the SIEM log export.",
                    "Employee records go one way from the HR system to Ledgerly each night. Audit logs flow back "
                            + "to the SIEM every 5 minutes.",
                    List.of(new Connection("HR system", "Ledgerly SFTP", "SFTP", "22", "Employee file, nightly"),
                            new Connection("Identity provider", "Ledgerly", "SAML 2.0 / HTTPS", "443", "Sign-in assertions"),
                            new Connection("Ledgerly", "SIEM", "HTTPS", "443", "Audit log events")),
                    true, new StorageEncryption(Set.of(StorageType.STRUCTURED_DATABASE, StorageType.OBJECT_STORAGE),
                    Set.of(EncryptionLevel.DATABASE_TDE, EncryptionLevel.FIELD_OR_COLUMN), "AES-256",
                    KeyManagement.VENDOR_MANAGED, "Bank account numbers are encrypted per field."),
                    tls13()),

            "Customer survey platform", new Intake(
                    "Send quarterly CSAT surveys to about 20,000 customers and export results to the CRM.",
                    "PulseDesk covers survey design, scheduling and CSV export at the lowest price of the three quotes.",
                    "Marketing uploads the customer list by hand each quarter.",
                    ApplicationType.SAAS_PLATFORM, "Vendor-hosted, EU and US regions available",
                    Maintainer.BUSINESS_TEAM, "Marketing operations runs it day to day.",
                    "SaaS survey tool with local username and password accounts on the team plan.",
                    Set.of(UserType.INTERNAL, UserType.CUSTOMER), Set.of(WEB_BROWSER, PUBLIC_INTERNET),
                    Set.of(DataType.CONFIDENTIAL, DataType.PERSONAL_DATA), ProductType.SAAS_SUBSCRIPTION, true,
                    new AiDetails("Vendor's built-in sentiment summary (provider not disclosed)",
                            Set.of(AiModelType.EMBEDDED_VENDOR_FEATURE), AiDataUse.UNKNOWN, true,
                            "Free-text survey answers, which can include customer names and emails.", null),
                    null, "Customer list goes in by CSV upload; results come out by CSV export.",
                    List.of(new Connection("CRM", "PulseDesk", "Manual CSV upload / HTTPS", "443", "Customer names and emails")),
                    true, new StorageEncryption(Set.of(StorageType.STRUCTURED_DATABASE),
                    Set.of(EncryptionLevel.DISK_OR_VOLUME), "Not stated", KeyManagement.VENDOR_MANAGED, null),
                    new TransitEncryption(TlsVersion.TLS_1_2, false, null)),

            "Laptop backup service", new Intake(
                    "Restore a lost or broken laptop the same day, back up at least every 4 hours, keep 90 days of versions.",
                    "CloudVault backs up hourly in the background and restores to a new device through the device "
                            + "management agent.",
                    "Every laptop is enrolled in device management before it is issued.",
                    ApplicationType.SAAS_PLATFORM, "Vendor cloud, region to be confirmed",
                    Maintainer.INTERNAL_IT, "Endpoint team manages policies; vendor runs the service.",
                    "Agent on each laptop encrypts files locally and uploads them to the vendor's object storage.",
                    Set.of(UserType.INTERNAL, UserType.CONTRACTOR), Set.of(DESKTOP_CLIENT, WEB_BROWSER),
                    Set.of(DataType.CONFIDENTIAL, DataType.INTERNAL), ProductType.SAAS_SUBSCRIPTION, false, null,
                    null, "Laptop agents upload encrypted file blocks; admins manage policies in the web console.",
                    List.of(new Connection("Laptop agent", "CloudVault storage", "HTTPS", "443", "Encrypted file blocks"),
                            new Connection("Identity provider", "CloudVault console", "OIDC / HTTPS", "443", "Admin sign-in")),
                    true, new StorageEncryption(Set.of(StorageType.OBJECT_STORAGE, StorageType.END_USER_DEVICE),
                    Set.of(EncryptionLevel.APPLICATION_LEVEL), "AES-256-GCM", KeyManagement.CUSTOMER_MANAGED_KMS, null),
                    tls13()),

            "Online forms builder", new Intake(
                    "Staff submit maintenance and badge requests on the web, and each submission opens a ticket.",
                    "FormForge has a no-code builder and a webhook that our ticketing system already accepts.",
                    null, ApplicationType.SAAS_PLATFORM, "Vendor-hosted, US",
                    Maintainer.BUSINESS_TEAM, "Facilities owns the forms.",
                    "SaaS form builder; submissions are sent to the ticketing system by webhook.",
                    Set.of(UserType.INTERNAL), Set.of(WEB_BROWSER, SSO_PORTAL),
                    Set.of(DataType.INTERNAL), ProductType.SAAS_SUBSCRIPTION, false, null, null, null,
                    List.of(new Connection("FormForge", "Ticketing system", "HTTPS webhook", "443", "Form submissions")),
                    true, new StorageEncryption(Set.of(StorageType.STRUCTURED_DATABASE),
                    Set.of(EncryptionLevel.DISK_OR_VOLUME), "AES-256", KeyManagement.PROVIDER_MANAGED, null),
                    tls13()),

            "Product analytics", new Intake(
                    "See which features customers use, build funnels, and keep raw events for 13 months.",
                    "Northbeam captures events from a script, has funnel reports and exports to our warehouse.",
                    "Customers have accepted analytics cookies through the consent banner.",
                    ApplicationType.DATA_OR_ANALYTICS, "Vendor's GCP project, us-central1",
                    Maintainer.VENDOR, "Product team owns tracking plans.",
                    "A JavaScript snippet in the customer app sends events; a daily job exports to the data warehouse.",
                    Set.of(UserType.INTERNAL, UserType.CUSTOMER), Set.of(WEB_BROWSER, API),
                    Set.of(DataType.CONFIDENTIAL, DataType.PERSONAL_DATA), ProductType.SAAS_SUBSCRIPTION, true,
                    new AiDetails("Northbeam Insights assistant (vendor-hosted LLM)", Set.of(AiModelType.VENDOR_HOSTED_LLM),
                            AiDataUse.PROCESSING_ONLY, false, null,
                            "Assistant answers questions about aggregated reports; the DPA excludes training."),
                    null, null,
                    List.of(new Connection("Customer browser", "Northbeam collector", "HTTPS", "443", "Usage events"),
                            new Connection("Northbeam", "Data warehouse", "HTTPS", "443", "Daily event export")),
                    true, new StorageEncryption(Set.of(StorageType.DATA_WAREHOUSE),
                    Set.of(EncryptionLevel.DISK_OR_VOLUME), "AES-256", KeyManagement.PROVIDER_MANAGED, null),
                    tls13()),

            "Recruiting pipeline tool", new Intake(
                    "Track candidates, interview feedback and offers, and hand new hires to the HR system.",
                    "TalentLoop has structured scorecards and a native HR system connector.",
                    null, ApplicationType.SAAS_PLATFORM, "Vendor-hosted, US",
                    Maintainer.BUSINESS_TEAM, "Talent acquisition admins.",
                    "SaaS applicant tracking with SAML sign-in and a calendar integration for interviews.",
                    Set.of(UserType.INTERNAL, UserType.EXTERNAL), Set.of(WEB_BROWSER, PUBLIC_INTERNET),
                    Set.of(DataType.RESTRICTED, DataType.PERSONAL_DATA), ProductType.SAAS_SUBSCRIPTION, true,
                    new AiDetails("Resume parsing by a vendor-hosted model", Set.of(AiModelType.EMBEDDED_VENDOR_FEATURE),
                            AiDataUse.PROCESSING_ONLY, true, "Candidate resumes and contact details.", null),
                    null, null,
                    List.of(new Connection("TalentLoop", "HR system", "HTTPS API", "443", "New hire record"),
                            new Connection("TalentLoop", "Calendar", "OAuth / HTTPS", "443", "Interview events")),
                    true, new StorageEncryption(Set.of(StorageType.STRUCTURED_DATABASE, StorageType.OBJECT_STORAGE),
                    Set.of(EncryptionLevel.DATABASE_TDE), "AES-256", KeyManagement.VENDOR_MANAGED, null),
                    tls13()),

            "Self-hosted team wiki", new Intake(
                    "Searchable runbooks, page history, SSO, and hosting in our own cloud account.",
                    "BookStack is open source, supports OIDC and runs as one container with a MySQL database.",
                    "The platform team provides the container host and backups.",
                    ApplicationType.WEB_APPLICATION, "Our AWS account, us-east-2, private subnet behind the internal load balancer",
                    Maintainer.INTERNAL_IT, "Platform team patches it monthly.",
                    "BookStack container on ECS with an RDS MySQL database, reachable only over the corporate VPN.",
                    Set.of(UserType.INTERNAL), Set.of(WEB_BROWSER, VPN_ONLY),
                    Set.of(DataType.INTERNAL), ProductType.OPEN_SOURCE, false, null, null, null,
                    List.of(new Connection("Internal load balancer", "BookStack container", "HTTPS", "443", "Wiki pages"),
                            new Connection("BookStack container", "RDS MySQL", "MySQL over TLS", "3306", "Page content")),
                    true, new StorageEncryption(Set.of(StorageType.STRUCTURED_DATABASE),
                    Set.of(EncryptionLevel.DISK_OR_VOLUME), "AES-256", KeyManagement.CUSTOMER_MANAGED_KMS, null),
                    tls13()),

            "Contract e-signature", new Intake(
                    "Send NDAs for signature and keep a signed copy with an audit certificate.",
                    null, null, ApplicationType.SAAS_PLATFORM, null, Maintainer.BUSINESS_TEAM, null, null,
                    Set.of(UserType.INTERNAL, UserType.EXTERNAL), Set.of(WEB_BROWSER),
                    Set.of(DataType.CONFIDENTIAL), ProductType.SAAS_SUBSCRIPTION, null, null, null, null, null,
                    null, null, null));
}
