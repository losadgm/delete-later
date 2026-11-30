-- Run through Database.upgradePassFacilities() after the purchase migration.
-- Demo passes receive an arbitrary existing facility, retaining IDs and balances.
create temporary table PassFacilitySequence (seq integer not null);
insert into PassFacilitySequence select coalesce((select seq from sqlite_sequence where name = 'Passes'), 0);

create table PassesFacilityUpgrade (
    id integer primary key autoincrement not null,
    version integer not null default 1,
    memberId integer not null references Members(id),
    usesBought integer not null check (usesBought in (5, 10, 15)),
    usesLeft integer not null check (usesLeft between 0 and usesBought),
    purchasedOn varchar(10) not null,
    purchaseId integer references PassPurchases(id),
    paidCents integer check (paidCents is null or (typeof(paidCents) = 'integer' and paidCents >= 0)),
    facilityId integer not null references Facilities(id)
);

insert into PassesFacilityUpgrade(id, version, memberId, usesBought, usesLeft, purchasedOn, purchaseId, paidCents, facilityId)
    select id, version, memberId, usesBought, usesLeft, purchasedOn, purchaseId, paidCents,
        (select id from Facilities order by random() limit 1)
    from Passes;
drop table Passes;
alter table PassesFacilityUpgrade rename to Passes;
update sqlite_sequence set seq = max(seq, (select seq from PassFacilitySequence)) where name = 'Passes';
drop table PassFacilitySequence;
create index PassesByMemberFacility on Passes(memberId, facilityId, purchasedOn, id);
