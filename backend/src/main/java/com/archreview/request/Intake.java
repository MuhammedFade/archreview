package com.archreview.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;

/**
 * The architecture review intake a requester fills in: the problem and requirements, the solution,
 * tags reviewers filter by, AI use, the diagram, data flows and encryption.
 *
 * <p>Every field is optional while the request is a draft, so people can save as they go.
 * {@link IntakeReadiness} decides what has to be answered before it can be submitted.
 * Stored as one JSON document on the request so new questions don't need a migration each.
 */
public record Intake(
        // The problem and the solution
        @Size(max = 5000) String requirements,
        @Size(max = 5000) String requirementsFit,
        @Size(max = 5000) String assumptions,
        ApplicationType applicationType,
        @Size(max = 500) String hostingLocation,
        Maintainer maintainedBy,
        @Size(max = 1000) String maintenanceNotes,
        @Size(max = 8000) String technicalSummary,

        // Tags
        @Size(max = 10) Set<UserType> userTypes,
        @Size(max = 10) Set<AccessMethod> accessMethods,
        @Size(max = 10) Set<DataType> dataTypes,
        ProductType productType,

        // AI
        Boolean usesAi,
        @Valid AiDetails ai,

        // Diagram, components and data flow
        @Size(max = 3000) String diagramNotes,
        @Size(max = 5000) String dataFlowSummary,
        @Valid @Size(max = 40) List<Connection> connections,

        // Encryption
        Boolean storesData,
        @Valid StorageEncryption storage,
        @Valid TransitEncryption transit) {

    public enum ApplicationType {
        WEB_APPLICATION, MOBILE_APPLICATION, DESKTOP_APPLICATION, API_OR_SERVICE, SAAS_PLATFORM,
        DATA_OR_ANALYTICS, INTEGRATION_OR_MIDDLEWARE, INFRASTRUCTURE, OTHER
    }

    public enum Maintainer {
        INTERNAL_IT, BUSINESS_TEAM, VENDOR, CONTRACTOR, SHARED
    }

    public enum UserType {
        INTERNAL, EXTERNAL, CONTRACTOR, PARTNER, CUSTOMER, PUBLIC
    }

    public enum AccessMethod {
        WEB_BROWSER, MOBILE_APP, DESKTOP_CLIENT, VPN_ONLY, SSO_PORTAL, API, PUBLIC_INTERNET
    }

    /** Sensitivity levels and the categories of data that imply one. */
    public enum DataType {
        PUBLIC(DataClassification.PUBLIC),
        INTERNAL(DataClassification.INTERNAL),
        CONFIDENTIAL(DataClassification.CONFIDENTIAL),
        RESTRICTED(DataClassification.RESTRICTED),
        PERSONAL_DATA(DataClassification.CONFIDENTIAL),
        FINANCIAL(DataClassification.CONFIDENTIAL),
        HEALTH(DataClassification.RESTRICTED),
        PAYMENT_CARD(DataClassification.RESTRICTED),
        CREDENTIALS_OR_SECRETS(DataClassification.RESTRICTED);

        private final DataClassification implies;

        DataType(DataClassification implies) {
            this.implies = implies;
        }

        public DataClassification implies() {
            return implies;
        }
    }

    public enum ProductType {
        COTS, SAAS_SUBSCRIPTION, INTERNAL_DEVELOPMENT, VENDOR_CUSTOMIZED, OPEN_SOURCE
    }

    public enum AiModelType {
        VENDOR_HOSTED_LLM, SELF_HOSTED_OPEN_MODEL, EMBEDDED_VENDOR_FEATURE, FINE_TUNED_MODEL, TRADITIONAL_ML
    }

    public enum AiDataUse {
        PROCESSING_ONLY, TRAINING_OR_FINE_TUNING, UNKNOWN
    }

    public enum StorageType {
        STRUCTURED_DATABASE, OBJECT_STORAGE, FILE_SHARE, DATA_WAREHOUSE, SEARCH_OR_CACHE, END_USER_DEVICE, OTHER
    }

    public enum EncryptionLevel {
        NONE, DISK_OR_VOLUME, DATABASE_TDE, FILE_LEVEL, FIELD_OR_COLUMN, APPLICATION_LEVEL
    }

    public enum KeyManagement {
        PROVIDER_MANAGED, CUSTOMER_MANAGED_KMS, HSM, VENDOR_MANAGED, UNKNOWN
    }

    public enum TlsVersion {
        TLS_1_3, TLS_1_2, TLS_1_1_OR_OLDER, NONE, UNKNOWN
    }

    public record AiDetails(
            @Size(max = 300) String model,
            @Size(max = 6) Set<AiModelType> modelTypes,
            AiDataUse dataUse,
            Boolean sensitiveDataShared,
            @Size(max = 2000) String sensitiveDataDetails,
            @Size(max = 2000) String notes) {}

    public record Connection(
            @Size(max = 200) String source,
            @Size(max = 200) String destination,
            @Size(max = 60) String protocol,
            @Size(max = 40) String port,
            @Size(max = 300) String data) {}

    public record StorageEncryption(
            @Size(max = 8) Set<StorageType> storageTypes,
            @Size(max = 8) Set<EncryptionLevel> encryptionLevels,
            @Size(max = 200) String algorithm,
            KeyManagement keyManagement,
            @Size(max = 2000) String notes) {}

    public record TransitEncryption(
            TlsVersion minimumTls,
            Boolean mutualTls,
            @Size(max = 2000) String notes) {}

    /** The most sensitive classification the selected data types add up to, or null if none was picked. */
    public DataClassification impliedClassification() {
        if (dataTypes == null || dataTypes.isEmpty()) {
            return null;
        }
        return dataTypes.stream().map(DataType::implies).max(Enum::compareTo).orElse(null);
    }
}
