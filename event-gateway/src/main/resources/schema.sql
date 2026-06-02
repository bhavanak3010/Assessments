create table event_records (
    event_id varchar(80) primary key,
    account_id varchar(80) not null,
    event_type varchar(16) not null,
    amount numeric(19, 4) not null,
    currency varchar(3) not null,
    event_timestamp timestamp with time zone not null,
    metadata_json clob,
    status varchar(16) not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone not null
);

create index idx_event_records_account_time
    on event_records(account_id, event_timestamp);
