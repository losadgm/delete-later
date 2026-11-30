-- Additive upgrade for existing databases, safe to run more than once.
-- Never use schema.sql to upgrade a database that contains data to retain.
create table if not exists PoolMeasurements (
    id integer primary key autoincrement not null,
    poolId integer not null references Facilities(id),
    employeeId integer not null references Employees(id),
    measuredAt text not null,
    ph text not null,
    freeChlorine text not null,
    alkalinity text not null,
    cyanuricAcid text not null,
    calciumHardness text not null
);

create index if not exists PoolMeasurementsByPool on PoolMeasurements(poolId, measuredAt desc, id desc);
