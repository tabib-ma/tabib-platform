-- notification-service : trace des notifications envoyees.
create table notifications (
    id uuid primary key,
    recipient_user_id uuid not null,
    type varchar(80) not null,
    subject varchar(200) not null,
    body text,
    status varchar(16) not null,
    created_at timestamptz not null default now()
);

create index idx_notifications_recipient on notifications (recipient_user_id);
create index idx_notifications_created on notifications (created_at);
