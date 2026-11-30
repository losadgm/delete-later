create table if not exists PassPurchases (
    id integer primary key autoincrement not null,
    memberId integer not null references Members(id),
    purchasedAt text not null,
    subtotalCents integer not null check (typeof(subtotalCents) = 'integer' and subtotalCents > 0),
    volumePercent integer not null check (volumePercent in (0, 20, 25, 30)),
    memberPercent integer not null check (memberPercent in (0, 50)),
    familyPercent integer not null check (familyPercent in (0, 5)),
    totalCents integer not null check (typeof(totalCents) = 'integer' and totalCents > 0 and totalCents <= subtotalCents),
    paymentMethod text not null check (paymentMethod in ('CARD', 'CASH')),
    requestToken text not null check (length(trim(requestToken)) > 0),
    unique (memberId, requestToken)
);

alter table Members add column category text not null default 'STANDARD' check (category in ('STANDARD', 'CHILD', 'SENIOR'));
alter table Members add column familyEligible integer not null default 0 check (familyEligible in (0, 1));
alter table Passes add column purchaseId integer references PassPurchases(id);
alter table Passes add column paidCents integer check (paidCents is null or (typeof(paidCents) = 'integer' and paidCents >= 0));
