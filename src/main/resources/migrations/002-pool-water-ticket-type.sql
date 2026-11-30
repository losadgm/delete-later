-- Upgrade through Database.upgradePoolWaterTickets() only, including at startup.
-- That method verifies a SQLite backup before changing a legacy ticket table.
-- The dedicated migration transaction preserves all IDs, rows and references.

create temporary table PoolWaterTicketSequence (seq integer not null);
insert into PoolWaterTicketSequence select coalesce((select seq from sqlite_sequence where name = 'Tickets'), 0);

create table TicketsPoolWaterUpgrade (
    id integer primary key autoincrement not null,
    version integer not null default 1,
    facilityId integer not null references Facilities(id),
    type varchar(32) not null,
    description varchar(1000) not null,
    status varchar(32) not null,
    authorId integer not null references Employees(id),
    assigneeId integer references Employees(id),
    openedOn varchar(10) not null,
    createdAt varchar(19) not null,
    updatedAt varchar(19) not null,
    check (type in ('INSTALLATIONS', 'PLATFORM', 'ECONOMIC_ISSUES', 'OTHERS', 'POOL_WATER')),
    check (status in ('OPEN', 'ASSIGNED', 'PENDING_RESPONSE', 'CLOSED')),
    check (length(description) <= 500),
    check (status = 'OPEN' or assigneeId is not null)
);

insert into TicketsPoolWaterUpgrade
    (id, version, facilityId, type, description, status, authorId, assigneeId, openedOn, createdAt, updatedAt)
    select id, version, facilityId, type, description, status, authorId, assigneeId, openedOn, createdAt, updatedAt
    from Tickets;
drop table Tickets;
alter table TicketsPoolWaterUpgrade rename to Tickets;

update sqlite_sequence set seq = max(seq, (select seq from PoolWaterTicketSequence)) where name = 'Tickets';
drop table PoolWaterTicketSequence;

create unique index OneOpenTicketPerDay on Tickets(facilityId, type, openedOn) where status <> 'CLOSED';
create index TicketsByAssignee on Tickets(assigneeId, createdAt);
create index TicketsByAuthor on Tickets(authorId);
