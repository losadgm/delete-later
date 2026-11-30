-- Upgrade through Database.upgradePeopleFindable() only, which runs it once, when the
-- column is missing. Everyone stays findable until they object.
alter table People add column findable integer not null default 1 check (findable in (0, 1));
