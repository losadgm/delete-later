-- Upgrade through Database.upgradeReceiptPayer() only, which runs it once, when the
-- columns are missing. The receipts issued before the payer was kept take the payer
-- their member has now.
alter table Receipts add column memberName varchar(140) not null default '';
alter table Receipts add column memberNif varchar(16) not null default '';
update Receipts set memberName = (select pe.name || ' ' || pe.surname from Members m join People pe on pe.id = m.personId where m.id = Receipts.memberId), memberNif = (select pe.nif from Members m join People pe on pe.id = m.personId where m.id = Receipts.memberId);
