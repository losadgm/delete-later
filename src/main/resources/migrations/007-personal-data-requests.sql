-- Additive upgrade for existing databases, safe to run more than once.
-- Never use schema.sql to upgrade a database that contains data to retain.
-- Each time a right over personal data is exercised or asked for: whose data, which
-- right, who acted, when, and how it was resolved. Once resolved it holds none of the
-- data itself, so it can outlive an erasure.
--   kind         ACCESS, EXPORT, RECTIFY, OBJECT, ERASE or CHANGE_NIF.
--   actedBy      the person who acted: the person themselves, or an administrator
--                on their behalf.
--   requestedAt  'yyyy-MM-ddTHH:mm:ss'.
--   status       PENDING while it waits for the administrator, DONE once carried
--                out, REJECTED when turned down. A right exercised at once is DONE.
--   detail       what a pending request asks for, as the new NIF of CHANGE_NIF,
--                empty otherwise and once resolved.
--   resolvedBy   the person who resolved it, NULL while it is pending.
--   resolvedAt   'yyyy-MM-ddTHH:mm:ss', NULL while it is pending.
create table if not exists PersonalDataRequests (
	id          integer primary key autoincrement not null,
	version     integer not null default 1,
	personId    integer not null references People(id),
	kind        varchar(16) not null,
	actedBy     integer not null references People(id),
	requestedAt varchar(19) not null,
	status      varchar(16) not null default 'DONE',
	detail      varchar(32) not null default '',
	resolvedBy  integer references People(id),
	resolvedAt  varchar(19),
	check (kind in ('ACCESS', 'EXPORT', 'RECTIFY', 'OBJECT', 'ERASE', 'CHANGE_NIF')),
	check (status in ('PENDING', 'DONE', 'REJECTED')),
	check ((status = 'PENDING') = (resolvedAt is null)),
	check ((resolvedAt is null) = (resolvedBy is null))
);

-- The requests of a person are read with their data, the latest first.
create index if not exists PersonalDataRequestsByPerson on PersonalDataRequests(personId, requestedAt);

-- The administrator reads the requests still waiting, the oldest first.
create index if not exists PersonalDataRequestsPending on PersonalDataRequests(status, requestedAt);
