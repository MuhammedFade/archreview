create table app_user (
    id            bigserial primary key,
    email         varchar(255) not null unique,
    display_name  varchar(120) not null,
    password_hash varchar(100) not null,
    role          varchar(20)  not null check (role in ('SUBMITTER', 'REVIEWER', 'ADMIN')),
    created_at    timestamptz  not null default now()
);

create table review_request (
    id                  bigserial primary key,
    title               varchar(200) not null,
    vendor              varchar(200) not null,
    purpose             text         not null,
    data_classification varchar(20)  not null,
    hosting_model       varchar(30)  not null,
    auth_model          varchar(30)  not null,
    integrations        text,
    expected_users      integer check (expected_users >= 0),
    status              varchar(30)  not null,
    submitter_id        bigint       not null references app_user (id),
    reviewer_id         bigint references app_user (id),
    risk_score          integer check (risk_score between 0 and 100),
    risk_level          varchar(20),
    decision_note       text,
    created_at          timestamptz  not null default now(),
    updated_at          timestamptz  not null default now(),
    submitted_at        timestamptz,
    decided_at          timestamptz,
    version             bigint       not null default 0,
    constraint reviewer_is_not_submitter check (reviewer_id is null or reviewer_id <> submitter_id)
);

create index idx_request_status on review_request (status);
create index idx_request_submitter on review_request (submitter_id);
create index idx_request_reviewer on review_request (reviewer_id);
create index idx_request_risk on review_request (risk_level);
create index idx_request_updated on review_request (updated_at desc);

create table checklist_item (
    id         bigserial primary key,
    code       varchar(20)  not null unique,
    category   varchar(30)  not null,
    question   varchar(500) not null,
    guidance   text,
    weight     integer      not null check (weight between 1 and 5),
    critical   boolean      not null default false,
    active     boolean      not null default true,
    sort_order integer      not null default 0
);

create table finding (
    id             bigserial primary key,
    request_id     bigint      not null references review_request (id) on delete cascade,
    item_id        bigint      not null references checklist_item (id),
    result         varchar(20) not null check (result in ('PASS', 'GAP', 'NOT_APPLICABLE')),
    comment        text,
    assessed_by_id bigint      not null references app_user (id),
    assessed_at    timestamptz not null,
    constraint one_finding_per_item unique (request_id, item_id)
);

create table attachment (
    id             bigserial primary key,
    request_id     bigint       not null references review_request (id) on delete cascade,
    filename       varchar(255) not null,
    content_type   varchar(100) not null,
    size_bytes     bigint       not null,
    data           bytea        not null,
    uploaded_by_id bigint       not null references app_user (id),
    uploaded_at    timestamptz  not null default now()
);
create index idx_attachment_request on attachment (request_id);

create table request_comment (
    id         bigserial primary key,
    request_id bigint      not null references review_request (id) on delete cascade,
    author_id  bigint      not null references app_user (id),
    body       text        not null,
    created_at timestamptz not null default now()
);
create index idx_comment_request on request_comment (request_id, created_at);

create table audit_event (
    id         bigserial primary key,
    request_id bigint      not null references review_request (id) on delete cascade,
    actor_id   bigint      not null references app_user (id),
    action     varchar(40) not null,
    detail     text,
    created_at timestamptz not null default now()
);
create index idx_audit_request on audit_event (request_id, created_at);
create index idx_audit_created on audit_event (created_at desc);
