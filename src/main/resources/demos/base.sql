--The base of every scenario of the demo, the scripts next to this one: many
--employees to try the list (search, filters, sort and pages), a few accounts to
--log in with, members of the facilities and employees who are also members, with
--their passes, bookings and tickets. No facility has a work team here: each
--scenario decides that. The integration tests load only data.sql.

--The ids are not written by hand either: the schedules of this script start after
--the last one already in the database, so it can be loaded before or after
--data.sql, and each employee points at the schedule created for it (the n-th one
--of this script), never at a fixed id.
drop table if exists demoSeed;
create temp table demoSeed as select coalesce((select max(id) from Schedules), 0) as scheduleBase,
       0 as employee1Id, 0 as employee2Id,
       0 as gymId, 0 as swimmingPoolId, 0 as padelCourtId,
       0 as openTicketId, 0 as assignedTicketId, 0 as pendingTicketId, 0 as closedTicketId;

--The facilities. Their work teams come from the scenarios of the demo, in demos/
insert or ignore into Facilities(code, name, type) values ('gym', 'Gym', 'GYM');
update demoSeed set gymId = (select id from Facilities where code = 'gym');

--Two administrators and forty employees, each one with its own schedule, with
--the nif letter and the work periods of its type. Their personal data go to People first, and each
--employee finds its person by the email. The recursion emits the row that still
--holds the condition, so 'n < 40' is 40 rows, from 1 to 40. The administrators
--take the 41st and 42nd schedules, but their people and employees are inserted
--first, so they come first among the employees and the accounts.
--Each employee works five of Monday to Saturday. The four patterns of the
--script share the week, so a team can keep 08:00 to 20:00 covered from Monday to
--Saturday: full time 08:00-16:00 and part time 16:00-20:00, half of them resting
--on Monday and the other half on Saturday.
with recursive seq(n) as (select 1 union all select n + 1 from seq where n < 42) insert into Schedules(workdayType) select case when n % 4 in (1, 2) then 'FULL_TIME' else 'PART_TIME' end from seq;
with recursive seq(n) as (select 1 union all select n + 1 from seq where n < 42) insert into WorkPeriods(scheduleId, day, startTime, endTime) select (select scheduleBase from demoSeed) + n, day, case when n % 4 in (1, 2) then '08:00' else '16:00' end, case when n % 4 in (1, 2) then '16:00' else '20:00' end from seq, (select 'MONDAY' as day union all select 'TUESDAY' union all select 'WEDNESDAY' union all select 'THURSDAY' union all select 'FRIDAY' union all select 'SATURDAY') where day <> case when n % 4 in (1, 3) then 'SATURDAY' else 'MONDAY' end;
with recursive seq(n) as (select 41 union all select n + 1 from seq where n < 42) insert into People(nif, name, surname, email, addressLine1, addressLine2) select printf('%08d', n) || substr('TRWAGMYFPDXBNJZSQVHLCKE', (n % 23) + 1, 1), case ((n / 10) % 10) when 0 then 'Ana' when 1 then 'Luis' when 2 then 'Maria' when 3 then 'Carlos' when 4 then 'Lucia' when 5 then 'Javier' when 6 then 'Elena' when 7 then 'Pablo' when 8 then 'Sofia' else 'Diego' end, case (n % 10) when 0 then 'Garcia' when 1 then 'Martinez' when 2 then 'Lopez' when 3 then 'Sanchez' when 4 then 'Perez' when 5 then 'Gomez' when 6 then 'Martin' when 7 then 'Jimenez' when 8 then 'Ruiz' else 'Hernandez' end, 'admin' || (n - 40) || '@example.com', 'Street ' || n, '' from seq;
with recursive seq(n) as (select 1 union all select n + 1 from seq where n < 40) insert into People(nif, name, surname, email, addressLine1, addressLine2) select printf('%08d', n) || substr('TRWAGMYFPDXBNJZSQVHLCKE', (n % 23) + 1, 1), case ((n / 10) % 10) when 0 then 'Ana' when 1 then 'Luis' when 2 then 'Maria' when 3 then 'Carlos' when 4 then 'Lucia' when 5 then 'Javier' when 6 then 'Elena' when 7 then 'Pablo' when 8 then 'Sofia' else 'Diego' end, case (n % 10) when 0 then 'Garcia' when 1 then 'Martinez' when 2 then 'Lopez' when 3 then 'Sanchez' when 4 then 'Perez' when 5 then 'Gomez' when 6 then 'Martin' when 7 then 'Jimenez' when 8 then 'Ruiz' else 'Hernandez' end, 'employee' || n || '@example.com', 'Street ' || n, '' from seq;
with recursive seq(n) as (select 41 union all select n + 1 from seq where n < 42) insert into Employees(personId, scheduleId) select p.id, (select scheduleBase from demoSeed) + n from seq join People p on p.email = 'admin' || (n - 40) || '@example.com' order by n;
with recursive seq(n) as (select 1 union all select n + 1 from seq where n < 40) insert into Employees(personId, scheduleId) select p.id, (select scheduleBase from demoSeed) + n from seq join People p on p.email = 'employee' || n || '@example.com';

--Users: the two administrators, besides the one of data.sql, go first and sign
--in as admin1 and admin2. The account belongs to the person, so the script can
--run before or after data.sql.
with recursive seq(n) as (select 1 union all select n + 1 from seq where n < 2) insert into Users(personId, username, role) select p.id, 'admin' || n, 'ADMIN' from seq join People p on p.email = 'admin' || n || '@example.com' order by n;

--Only some employees have an account, the first ten, as operators, who sign in
--with the name of their email. The rest are employees who never log in.
with recursive seq(n) as (select 1 union all select n + 1 from seq where n < 10) insert into Users(personId, username, role) select p.id, 'employee' || n, 'OPERATOR' from seq join People p on p.email = 'employee' || n || '@example.com' order by n;

--A hundred and fifty members who are not employees, more than the employees, with
--the nif letter. Their numbers start at 90000001, so they never meet the nif of
--an employee.
with recursive seq(n) as (select 1 union all select n + 1 from seq where n < 150) insert into People(nif, name, surname, email, addressLine1, addressLine2) select printf('%08d', 90000000 + n) || substr('TRWAGMYFPDXBNJZSQVHLCKE', ((90000000 + n) % 23) + 1, 1), case (n % 10) when 0 then 'Marta' when 1 then 'Hugo' when 2 then 'Irene' when 3 then 'Raul' when 4 then 'Clara' when 5 then 'Ivan' when 6 then 'Noelia' when 7 then 'Sergio' when 8 then 'Alba' else 'Mario' end, case ((n / 10) % 10) when 0 then 'Alonso' when 1 then 'Navarro' when 2 then 'Torres' when 3 then 'Dominguez' when 4 then 'Vazquez' when 5 then 'Ramos' when 6 then 'Gil' when 7 then 'Serrano' when 8 then 'Blanco' else 'Molina' end, 'member' || n || '@example.com', 'Avenue ' || n, '' from seq;
with recursive seq(n) as (select 1 union all select n + 1 from seq where n < 150) insert into Members(personId) select p.id from seq join People p on p.email = 'member' || n || '@example.com' order by n;

--Every operator of the demo, the administrators admin1 and admin2 included, is
--also a member: one person each, with one employment, one membership and the
--personal data written once. The system administrator of data.sql is not one.
insert into Members(personId) select u.personId from Users u where u.role in ('OPERATOR', 'ADMIN') and u.username <> 'admin' and not exists (select 1 from Members m where m.personId = u.personId) order by u.id;

--Five members have an account to log in with, named like their email.
with recursive seq(n) as (select 1 union all select n + 1 from seq where n < 5) insert into Users(personId, username, role) select p.id, 'member' || n, 'MEMBER' from seq join People p on p.email = 'member' || n || '@example.com' order by n;

--Ids of the employees the sample tickets need, read once the script has inserted them.
update demoSeed set employee1Id = (select e.id from Employees e join People p on p.id = e.personId where p.email = 'employee1@example.com');
update demoSeed set employee2Id = (select e.id from Employees e join People p on p.id = e.personId where p.email = 'employee2@example.com');

--The same facilities as data.sql, so either script can run first. Their teams
--come from the scenarios of the demo, in demos/
insert or ignore into Facilities(code, name, type) values ('swimming-pool', 'Swimming pool', 'POOL');
update demoSeed set swimmingPoolId = (select id from Facilities where code = 'swimming-pool');
insert or ignore into Facilities(code, name, type) values ('padel-court', 'Padel court', 'COURT');
update demoSeed set padelCourtId = (select id from Facilities where code = 'padel-court');

--Sample tickets. Not assigned yet (no assigneeId, so it stays null).
insert into Tickets(facilityId, type, description, status, authorId, openedOn, createdAt, updatedAt)
select padelCourtId, 'INSTALLATIONS',
       'La red de la pista de pádel está rota y hay que cambiarla.', 'OPEN',
       employee1Id,
       '2026-10-08', '2026-10-08T08:00:00', '2026-10-08T08:00:00' from demoSeed;
update demoSeed set openTicketId = (select max(id) from Tickets);

--Tickets assigned to employee1 and employee2.
insert into Tickets(facilityId, type, description, status, authorId, assigneeId, openedOn, createdAt, updatedAt)
select swimmingPoolId, 'PLATFORM',
       'La depuradora de la piscina hace un ruido extraño y pierde presión.', 'ASSIGNED',
       employee2Id,
       employee1Id,
       '2026-10-07', '2026-10-07T09:00:00', '2026-10-07T09:00:00' from demoSeed;
update demoSeed set assignedTicketId = (select max(id) from Tickets);

insert into Tickets(facilityId, type, description, status, authorId, assigneeId, openedOn, createdAt, updatedAt)
select gymId, 'ECONOMIC_ISSUES',
       'Hay un error en el cobro de la última cuota mensual del socio 128.', 'PENDING_RESPONSE',
       employee1Id,
       employee2Id,
       '2026-10-06', '2026-10-06T10:00:00', '2026-10-07T11:00:00' from demoSeed;
update demoSeed set pendingTicketId = (select max(id) from Tickets);

insert into Tickets(facilityId, type, description, status, authorId, assigneeId, openedOn, createdAt, updatedAt)
select swimmingPoolId, 'OTHERS',
       'Falta papel en los vestuarios de la piscina desde ayer.', 'CLOSED',
       employee2Id,
       employee1Id,
       '2026-10-05', '2026-10-05T08:30:00', '2026-10-05T16:00:00' from demoSeed;
update demoSeed set closedTicketId = (select max(id) from Tickets);

--A second employee reported the first ticket as a duplicate, and the author answered.
insert into TicketReporters(ticketId, employeeId) select openTicketId, employee2Id from demoSeed;
insert into TicketComments(ticketId, authorId, kind, text, createdAt)
select openTicketId, employee2Id, 'MERGED_REPORT',
       'El mismo problema en la otra pista.', '2026-10-08T09:00:00' from demoSeed;
insert into TicketComments(ticketId, authorId, kind, text, createdAt)
select openTicketId, employee1Id, 'COMMENT',
       'Gracias, lo revisamos hoy.', '2026-10-08T10:00:00' from demoSeed;

--Comments that match the status of the other sample tickets.
insert into TicketComments(ticketId, authorId, kind, text, createdAt)
select pendingTicketId, employee2Id, 'DETAILS_REQUEST',
       '¿Puedes indicar el número de socio y la cuota cobrada?', '2026-10-07T11:00:00' from demoSeed;
insert into TicketComments(ticketId, authorId, kind, text, createdAt)
select closedTicketId, employee1Id, 'RESOLUTION',
       'Se repuso el papel en los vestuarios.', '2026-10-05T16:00:00' from demoSeed;


--History of the sample tickets, so the detail window shows how each one got to its status:
--who did it (null = the system, for the automatic assignment) and when.
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select openTicketId, employee1Id, 'status', null, 'OPEN', '2026-10-08T08:00:00' from demoSeed;

insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select assignedTicketId, employee2Id, 'status', null, 'OPEN', '2026-10-07T09:00:00' from demoSeed;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select assignedTicketId, null, 'assignee', null, cast(employee1Id as text), '2026-10-07T09:00:00' from demoSeed;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select assignedTicketId, null, 'status', 'OPEN', 'ASSIGNED', '2026-10-07T09:00:00' from demoSeed;

insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select pendingTicketId, employee1Id, 'status', null, 'OPEN', '2026-10-06T10:00:00' from demoSeed;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select pendingTicketId, null, 'assignee', null, cast(employee2Id as text), '2026-10-06T10:00:00' from demoSeed;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select pendingTicketId, null, 'status', 'OPEN', 'ASSIGNED', '2026-10-06T10:00:00' from demoSeed;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select pendingTicketId, employee2Id, 'status', 'ASSIGNED', 'PENDING_RESPONSE', '2026-10-07T11:00:00' from demoSeed;

insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select closedTicketId, employee2Id, 'status', null, 'OPEN', '2026-10-05T08:30:00' from demoSeed;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select closedTicketId, null, 'assignee', null, cast(employee1Id as text), '2026-10-05T08:30:00' from demoSeed;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select closedTicketId, null, 'status', 'OPEN', 'ASSIGNED', '2026-10-05T08:30:00' from demoSeed;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select closedTicketId, employee1Id, 'status', 'ASSIGNED', 'CLOSED', '2026-10-05T16:00:00' from demoSeed;

--Sample PTO requests, both approved and pending, for two demo employees, so the
--requests view has data to show.
drop table if exists demoPto;
create temp table demoPto as select
  (select e.id from Employees e join People p on p.id = e.personId where p.email = 'employee3@example.com') as employee3Id,
  (select e.id from Employees e join People p on p.id = e.personId where p.email = 'employee4@example.com') as employee4Id;
insert into LeaveRequests(employeeId, startDate, endDate, status, type)
select employee3Id, '2026-10-12', '2026-10-16', 'APPROVED', 'VACATION' from demoPto where employee3Id is not null;
insert into LeaveRequests(employeeId, startDate, endDate, status, type)
select employee3Id, '2026-11-20', '2026-11-20', 'PENDING', 'PERSONAL' from demoPto where employee3Id is not null;
insert into LeaveRequests(employeeId, startDate, endDate, status, type)
select employee4Id, '2026-09-01', '2026-09-05', 'APPROVED', 'VACATION' from demoPto where employee4Id is not null;
insert into LeaveRequests(employeeId, startDate, endDate, status, type)
select employee4Id, '2026-12-01', '2026-12-03', 'PENDING', 'PERSONAL' from demoPto where employee4Id is not null;
drop table if exists demoPto;

--Multi-use passes, so the members can try the bookings. Each member who signs in
--shows a different case: member1 has swimming and padel passes, member2 an older pass already
--spent and a newer one, member3 a single use that a booking below spends,
--member4 no pass at all, and member5 padel and swimming passes. The employees who are also members, employee5 and employee6,
--have a pass each. The members are found by their email.
insert into Passes(facilityId, memberId, usesBought, usesLeft, purchasedOn) select (select id from Facilities where code = 'swimming-pool'), m.id, 10, 10, '2026-10-01' from Members m join People p on p.id = m.personId where p.email = 'member1@example.com';
insert into Passes(facilityId, memberId, usesBought, usesLeft, purchasedOn) select (select id from Facilities where code = 'padel-court'), m.id, 5, 0, '2026-06-01' from Members m join People p on p.id = m.personId where p.email = 'member2@example.com';
insert into Passes(facilityId, memberId, usesBought, usesLeft, purchasedOn) select (select id from Facilities where code = 'padel-court'), m.id, 15, 15, '2026-10-15' from Members m join People p on p.id = m.personId where p.email = 'member2@example.com';
insert into Passes(facilityId, memberId, usesBought, usesLeft, purchasedOn) select (select id from Facilities where code = 'padel-court'), m.id, 5, 1, '2026-09-01' from Members m join People p on p.id = m.personId where p.email = 'member3@example.com';
insert into Passes(facilityId, memberId, usesBought, usesLeft, purchasedOn) select (select id from Facilities where code = 'padel-court'), m.id, 10, 10, '2026-10-20' from Members m join People p on p.id = m.personId where p.email = 'member5@example.com';
insert into Passes(facilityId, memberId, usesBought, usesLeft, purchasedOn) select (select id from Facilities where code = 'padel-court'), m.id, 5, 5, '2026-10-01' from Members m join People p on p.id = m.personId where p.email in ('employee5@example.com', 'employee6@example.com') order by m.id;
--Most of the other members hold a pass too, so a group can be put together with
--almost anyone: of 5, 10 or 15 uses, bought along September, never on a Sunday.
--One member in every five keeps none, and member4 too, so a refusal is easy to try.
insert into Passes(facilityId, memberId, usesBought, usesLeft, purchasedOn) select (select id from Facilities where code = 'gym'), m.id, case m.id % 3 when 0 then 5 when 1 then 10 else 15 end, case m.id % 3 when 0 then 5 when 1 then 10 else 15 end, date('2026-09-01', '+' || (m.id % 25 + case strftime('%w', date('2026-09-01', '+' || (m.id % 25) || ' days')) when '0' then 1 else 0 end) || ' days') from Members m join People p on p.id = m.personId where not exists (select 1 from Passes s where s.memberId = m.id) and p.email <> 'member4@example.com' and m.id % 5 <> 0 order by m.id;

--Extra facility-specific bundles for the bookings below. Generic crowd members
--can book both gym and pool. Member3 keeps only the last-use padel pass, and
--member4 keeps no passes so purchasing and cross-facility refusal remain visible.
insert into Passes(facilityId, memberId, usesBought, usesLeft, purchasedOn)
select f.id, s.memberId, s.usesBought, s.usesBought, s.purchasedOn from Passes s
join Facilities f on f.code = 'swimming-pool'
where s.facilityId = (select id from Facilities where code = 'gym');
insert into Passes(facilityId, memberId, usesBought, usesLeft, purchasedOn)
select f.id, m.id, 5, 5, '2026-09-15' from Members m join People p on p.id = m.personId
join Facilities f on (p.email = 'member1@example.com' and f.code = 'padel-court')
    or (p.email in ('member2@example.com', 'member5@example.com') and f.code = 'swimming-pool');

--Bookings, so the members find some made: a past one, individual and group ones
--to come, and a cancelled one. They keep the rules of the club: slots of whole
--hours on the hour from 08:00 to 20:00, two hours at most on the same day, time
--without a break as one slot and a break making two, and 24 hours between the
--starts of two bookings of a member. A group has
--its facility to itself, and individual bookings share theirs while there is room:
--the swimming pool at 10:00 on the 10th and the padel court at 12:00 on the 12th
--hold two each. Each attendee pays from their oldest matching facility pass with a use left, written
--in its row so a cancellation can give it back. The facilities and the members are
--found by their name and their email, and the slots by the booking just made.
--When each one was made and last changed does not follow the order of their dates:
--some were made long before, some the day before, and some changed later, so the
--list of a member sorts differently by date, by creation and by last change.
insert into Bookings(facilityId, bookerId, kind, startsAt, status, createdAt, updatedAt) select f.id, (select m.id from Members m join People p on p.id = m.personId where p.email = 'member1@example.com'), 'INDIVIDUAL', '2026-10-20T17:00:00', 'ACTIVE', '2026-10-10T10:00:00', '2026-10-10T10:00:00' from Facilities f where f.name = 'Swimming pool';
insert into BookingSlots(bookingId, startsAt, endsAt) select max(id), '2026-10-20T17:00:00', '2026-10-20T18:00:00' from Bookings;
insert into BookingAttendees(bookingId, memberId, passId) select (select max(id) from Bookings), m.id, (select s.id from Passes s where s.memberId = m.id and s.facilityId = (select facilityId from Bookings where id = (select max(id) from Bookings)) and s.usesLeft > 0 order by s.purchasedOn, s.id limit 1) from Members m join People p on p.id = m.personId where p.email in ('member1@example.com') order by case p.email when 'member1@example.com' then 0 else 1 end, m.id;
insert into Bookings(facilityId, bookerId, kind, startsAt, status, createdAt, updatedAt) select f.id, (select m.id from Members m join People p on p.id = m.personId where p.email = 'member1@example.com'), 'INDIVIDUAL', '2026-11-10T10:00:00', 'ACTIVE', '2026-10-31T18:00:00', '2026-10-31T18:00:00' from Facilities f where f.name = 'Swimming pool';
insert into BookingSlots(bookingId, startsAt, endsAt) select max(id), '2026-11-10T10:00:00', '2026-11-10T11:00:00' from Bookings;
insert into BookingAttendees(bookingId, memberId, passId) select (select max(id) from Bookings), m.id, (select s.id from Passes s where s.memberId = m.id and s.facilityId = (select facilityId from Bookings where id = (select max(id) from Bookings)) and s.usesLeft > 0 order by s.purchasedOn, s.id limit 1) from Members m join People p on p.id = m.personId where p.email in ('member1@example.com') order by case p.email when 'member1@example.com' then 0 else 1 end, m.id;
insert into Bookings(facilityId, bookerId, kind, startsAt, status, createdAt, updatedAt) select f.id, (select m.id from Members m join People p on p.id = m.personId where p.email = 'member2@example.com'), 'GROUP', '2026-11-11T18:00:00', 'ACTIVE', '2026-10-25T12:00:00', '2026-10-30T16:00:00' from Facilities f where f.name = 'Padel court';
insert into BookingSlots(bookingId, startsAt, endsAt) select max(id), '2026-11-11T18:00:00', '2026-11-11T20:00:00' from Bookings;
insert into BookingAttendees(bookingId, memberId, passId) select (select max(id) from Bookings), m.id, (select s.id from Passes s where s.memberId = m.id and s.facilityId = (select facilityId from Bookings where id = (select max(id) from Bookings)) and s.usesLeft > 0 order by s.purchasedOn, s.id limit 1) from Members m join People p on p.id = m.personId where p.email in ('member2@example.com', 'member5@example.com', 'employee5@example.com') order by case p.email when 'member2@example.com' then 0 else 1 end, m.id;
insert into Bookings(facilityId, bookerId, kind, startsAt, status, createdAt, updatedAt) select f.id, (select m.id from Members m join People p on p.id = m.personId where p.email = 'member3@example.com'), 'INDIVIDUAL', '2026-11-12T12:00:00', 'ACTIVE', '2026-10-30T11:00:00', '2026-10-30T11:00:00' from Facilities f where f.name = 'Padel court';
insert into BookingSlots(bookingId, startsAt, endsAt) select max(id), '2026-11-12T12:00:00', '2026-11-12T13:00:00' from Bookings;
insert into BookingAttendees(bookingId, memberId, passId) select (select max(id) from Bookings), m.id, (select s.id from Passes s where s.memberId = m.id and s.facilityId = (select facilityId from Bookings where id = (select max(id) from Bookings)) and s.usesLeft > 0 order by s.purchasedOn, s.id limit 1) from Members m join People p on p.id = m.personId where p.email in ('member3@example.com') order by case p.email when 'member3@example.com' then 0 else 1 end, m.id;
insert into Bookings(facilityId, bookerId, kind, startsAt, status, createdAt, updatedAt) select f.id, (select m.id from Members m join People p on p.id = m.personId where p.email = 'member1@example.com'), 'INDIVIDUAL', '2026-11-12T12:00:00', 'ACTIVE', '2026-10-29T08:30:00', '2026-10-29T08:30:00' from Facilities f where f.name = 'Padel court';
insert into BookingSlots(bookingId, startsAt, endsAt) select max(id), '2026-11-12T12:00:00', '2026-11-12T13:00:00' from Bookings;
insert into BookingAttendees(bookingId, memberId, passId) select (select max(id) from Bookings), m.id, (select s.id from Passes s where s.memberId = m.id and s.facilityId = (select facilityId from Bookings where id = (select max(id) from Bookings)) and s.usesLeft > 0 order by s.purchasedOn, s.id limit 1) from Members m join People p on p.id = m.personId where p.email in ('member1@example.com') order by case p.email when 'member1@example.com' then 0 else 1 end, m.id;
insert into Bookings(facilityId, bookerId, kind, startsAt, status, createdAt, updatedAt) select f.id, (select m.id from Members m join People p on p.id = m.personId where p.email = 'member2@example.com'), 'INDIVIDUAL', '2026-11-10T10:00:00', 'ACTIVE', '2026-10-28T19:00:00', '2026-10-28T19:00:00' from Facilities f where f.name = 'Swimming pool';
insert into BookingSlots(bookingId, startsAt, endsAt) select max(id), '2026-11-10T10:00:00', '2026-11-10T11:00:00' from Bookings;
insert into BookingSlots(bookingId, startsAt, endsAt) select max(id), '2026-11-10T16:00:00', '2026-11-10T17:00:00' from Bookings;
insert into BookingAttendees(bookingId, memberId, passId) select (select max(id) from Bookings), m.id, (select s.id from Passes s where s.memberId = m.id and s.facilityId = (select facilityId from Bookings where id = (select max(id) from Bookings)) and s.usesLeft > 0 order by s.purchasedOn, s.id limit 1) from Members m join People p on p.id = m.personId where p.email in ('member2@example.com') order by case p.email when 'member2@example.com' then 0 else 1 end, m.id;
insert into Bookings(facilityId, bookerId, kind, startsAt, status, createdAt, updatedAt) select f.id, (select m.id from Members m join People p on p.id = m.personId where p.email = 'member5@example.com'), 'INDIVIDUAL', '2026-11-13T09:00:00', 'CANCELLED', '2026-10-26T09:30:00', '2026-10-31T10:15:00' from Facilities f where f.name = 'Swimming pool';
insert into BookingSlots(bookingId, startsAt, endsAt) select max(id), '2026-11-13T09:00:00', '2026-11-13T10:00:00' from Bookings;
insert into BookingAttendees(bookingId, memberId, passId) select (select max(id) from Bookings), m.id, (select s.id from Passes s where s.memberId = m.id and s.facilityId = (select facilityId from Bookings where id = (select max(id) from Bookings)) and s.usesLeft > 0 order by s.purchasedOn, s.id limit 1) from Members m join People p on p.id = m.personId where p.email in ('member5@example.com') order by case p.email when 'member5@example.com' then 0 else 1 end, m.id;
insert into Bookings(facilityId, bookerId, kind, startsAt, status, createdAt, updatedAt) select f.id, (select m.id from Members m join People p on p.id = m.personId where p.email = 'employee6@example.com'), 'GROUP', '2026-11-14T11:00:00', 'ACTIVE', '2026-10-05T09:00:00', '2026-10-20T16:30:00' from Facilities f where f.name = 'Padel court';
insert into BookingSlots(bookingId, startsAt, endsAt) select max(id), '2026-11-14T11:00:00', '2026-11-14T13:00:00' from Bookings;
insert into BookingAttendees(bookingId, memberId, passId) select (select max(id) from Bookings), m.id, (select s.id from Passes s where s.memberId = m.id and s.facilityId = (select facilityId from Bookings where id = (select max(id) from Bookings)) and s.usesLeft > 0 order by s.purchasedOn, s.id limit 1) from Members m join People p on p.id = m.personId where p.email in ('employee6@example.com', 'member1@example.com') order by case p.email when 'employee6@example.com' then 0 else 1 end, m.id;

--A crowd of individual bookings in the gym and the swimming pool from the 4th to
--the 7th of November, so the timeline shows facilities shared up to their capacity:
--hours full, hours nearly full and hours with room. Member1 has no booking within
--24 hours of those days, so member1 sees the places taken and not the 24 hours.
--Each shape is a number of members booking the same hours of a facility on a day,
--one hour or two, together or apart (a second hour equal to the first is none).
--Two hours together are one slot of two hours, two hours apart are two slots.
--The members are the ones with a pass and without a booking of their own above,
--split in two halves: one books on the 5th and the 7th, the other on the 4th and
--the 6th, so the starts of a member are always more than 24 hours apart. The club
--is closed on Sundays, so no day of the crowd is one. Inside a
--half, the shapes of a day take the members in turn.
drop table if exists crowdMembers;
create temp table crowdMembers as select m.id as memberId, (row_number() over (order by m.id)) % 2 as half, ((row_number() over (order by m.id)) - 1) / 2 as turn from Members m join People p on p.id = m.personId where p.email like 'member%@example.com' and p.email not in ('member1@example.com', 'member2@example.com', 'member3@example.com', 'member4@example.com', 'member5@example.com') and exists (select 1 from Passes s where s.memberId = m.id and s.usesLeft > 0);
drop table if exists crowdShapes;
create temp table crowdShapes(day text, half integer, position integer, facility text, firstHour integer, secondHour integer, people integer);
insert into crowdShapes(day, half, position, facility, firstHour, secondHour, people) values
  ('2026-11-05', 0, 1, 'Gym', 17, 18, 12),
  ('2026-11-05', 0, 2, 'Gym', 18, 18, 8),
  ('2026-11-05', 0, 3, 'Gym', 19, 19, 6),
  ('2026-11-05', 0, 4, 'Gym', 9, 11, 4),
  ('2026-11-05', 0, 5, 'Swimming pool', 10, 11, 15),
  ('2026-11-05', 0, 6, 'Swimming pool', 10, 10, 10),
  ('2026-11-05', 0, 7, 'Swimming pool', 18, 18, 1),
  ('2026-11-06', 1, 1, 'Gym', 8, 9, 10),
  ('2026-11-06', 1, 2, 'Gym', 18, 19, 16),
  ('2026-11-06', 1, 3, 'Gym', 19, 19, 4),
  ('2026-11-06', 1, 4, 'Swimming pool', 12, 12, 8),
  ('2026-11-06', 1, 5, 'Swimming pool', 17, 18, 12),
  ('2026-11-06', 1, 6, 'Swimming pool', 16, 16, 6),
  ('2026-11-07', 0, 1, 'Swimming pool', 10, 11, 20),
  ('2026-11-07', 0, 2, 'Swimming pool', 11, 11, 5),
  ('2026-11-07', 0, 3, 'Swimming pool', 12, 12, 10),
  ('2026-11-07', 0, 4, 'Gym', 10, 11, 14),
  ('2026-11-07', 0, 5, 'Gym', 12, 12, 7),
  ('2026-11-04', 1, 1, 'Gym', 11, 12, 18),
  ('2026-11-04', 1, 2, 'Gym', 11, 11, 2),
  ('2026-11-04', 1, 3, 'Swimming pool', 17, 17, 22),
  ('2026-11-04', 1, 4, 'Gym', 17, 17, 9),
  ('2026-11-04', 1, 5, 'Swimming pool', 9, 13, 5);
drop table if exists crowd;
create temp table crowd as select c.memberId, f.id as facilityId, s.day || 'T' || printf('%02d', s.firstHour) || ':00:00' as firstStart, s.day || 'T' || printf('%02d', s.secondHour) || ':00:00' as secondStart, case when s.secondHour = s.firstHour + 1 then 2 else 1 end as firstHours, s.secondHour > s.firstHour + 1 as apart from crowdShapes s join Facilities f on f.name = s.facility join crowdMembers c on c.half = s.half and c.turn >= (select coalesce(sum(o.people), 0) from crowdShapes o where o.day = s.day and o.position < s.position) and c.turn < (select coalesce(sum(o.people), 0) from crowdShapes o where o.day = s.day and o.position <= s.position);
insert into Bookings(facilityId, bookerId, kind, startsAt, status, createdAt, updatedAt) select facilityId, memberId, 'INDIVIDUAL', firstStart, 'ACTIVE', '2026-10-' || printf('%02d', 20 + memberId % 10) || 'T' || printf('%02d', 9 + memberId % 11) || ':00:00', '2026-10-' || printf('%02d', 20 + memberId % 10) || 'T' || printf('%02d', 9 + memberId % 11) || ':00:00' from crowd order by firstStart, memberId;
insert into BookingSlots(bookingId, startsAt, endsAt) select b.id, c.firstStart, strftime('%Y-%m-%dT%H:%M:%S', c.firstStart, '+' || c.firstHours || ' hours') from crowd c join Bookings b on b.bookerId = c.memberId and b.startsAt = c.firstStart;
insert into BookingSlots(bookingId, startsAt, endsAt) select b.id, c.secondStart, strftime('%Y-%m-%dT%H:%M:%S', c.secondStart, '+1 hour') from crowd c join Bookings b on b.bookerId = c.memberId and b.startsAt = c.firstStart where c.apart;
insert into BookingAttendees(bookingId, memberId, passId) select b.id, c.memberId, (select s.id from Passes s where s.memberId = c.memberId and s.facilityId = b.facilityId and s.usesLeft > 0 order by s.purchasedOn, s.id limit 1) from crowd c join Bookings b on b.bookerId = c.memberId and b.startsAt = c.firstStart;

--The uses the active bookings spent come off the passes they were paid from. A
--cancelled booking spends nothing.
update Passes set usesLeft = usesLeft - (select count(*) from BookingAttendees a join Bookings b on b.id = a.bookingId where a.passId = Passes.id and b.status = 'ACTIVE');

--The football court, as in data.sql, so either script can run first. The demo
--leaves every facility without a team: the scenarios of the demo, in demos/, give
--them one, or leave the administrator to create them.
insert or ignore into Facilities(code, name, type) values ('football-court', 'Football court', 'FIELD');

--An incident of the football court that nobody handles yet.
insert into Tickets(facilityId, type, description, status, authorId, openedOn, createdAt, updatedAt)
select f.id, 'INSTALLATIONS', 'La red de una de las porterias del campo de futbol esta descolgada.', 'OPEN', e.id,
       '2026-11-07', '2026-11-07T18:30:00', '2026-11-07T18:30:00'
from Facilities f, Employees e join People p on p.id = e.personId
where f.code = 'football-court' and p.email = 'employee5@example.com';

--Holidays around Tuesday 10/11/2026, so the availability view has one employee on
--holiday, one denied and one pending: employee6 is away, employee5 and employee7
--stay available. The work teams are the business of each scenario of the demo.
insert into LeaveRequests(employeeId, startDate, endDate, status, type) select e.id, '2026-11-09', '2026-11-13', 'APPROVED', 'VACATION' from Employees e join People p on p.id = e.personId where p.email = 'employee6@example.com';
insert into LeaveRequests(employeeId, startDate, endDate, status, type) select e.id, '2026-11-10', '2026-11-12', 'DENIED', 'VACATION' from Employees e join People p on p.id = e.personId where p.email = 'employee5@example.com';
insert into LeaveRequests(employeeId, startDate, endDate, status, type) select e.id, '2026-11-10', '2026-11-11', 'PENDING', 'VACATION' from Employees e join People p on p.id = e.personId where p.email = 'employee7@example.com';

--Sample courses and enrollments, so the receipts have something to charge. There
--are six courses: one that ended in October, one that starts in December and four
--that run the whole school year, so past and future months can be tried too. On
--the same day their sessions keep 4 hours apart, whatever the facility, and no
--course takes more members than its capacity.
insert into Courses(name, monthlyFeeCents, startDate, endDate, facilityId, coachId, sessionStart, sessionHours, capacity, quorum) select 'Adult swimming', 3500, '2026-09-01', '2027-06-30', f.id, e.id, '08:00', 1, 20, 5 from Facilities f, Employees e join People p on p.id = e.personId where f.code = 'swimming-pool' and p.email = 'employee11@example.com';
insert into Courses(name, monthlyFeeCents, startDate, endDate, facilityId, coachId, sessionStart, sessionHours, capacity, quorum) select 'Kids swimming', 3000, '2026-09-01', '2027-06-30', f.id, e.id, '17:00', 1, 15, 5 from Facilities f, Employees e join People p on p.id = e.personId where f.code = 'swimming-pool' and p.email = 'employee12@example.com';
insert into Courses(name, monthlyFeeCents, startDate, endDate, facilityId, coachId, sessionStart, sessionHours, capacity, quorum) select 'Padel beginners', 4500, '2026-09-15', '2027-06-15', f.id, e.id, '13:00', 1, 4, 2 from Facilities f, Employees e join People p on p.id = e.personId where f.code = 'padel-court' and p.email = 'employee13@example.com';
insert into Courses(name, monthlyFeeCents, startDate, endDate, facilityId, coachId, sessionStart, sessionHours, capacity, quorum) select 'Yoga', 2800, '2026-09-01', '2027-06-30', f.id, e.id, '09:00', 1, 15, 4 from Facilities f, Employees e join People p on p.id = e.personId where f.code = 'gym' and p.email = 'employee14@example.com';
insert into Courses(name, monthlyFeeCents, startDate, endDate, facilityId, coachId, sessionStart, sessionHours, capacity, quorum) select 'Autumn spinning', 2500, '2026-09-01', '2026-10-31', f.id, e.id, '08:00', 1, 15, 5 from Facilities f, Employees e join People p on p.id = e.personId where f.code = 'gym' and p.email = 'employee15@example.com';
insert into Courses(name, monthlyFeeCents, startDate, endDate, facilityId, coachId, sessionStart, sessionHours, capacity, quorum) select 'Winter fitness', 3900, '2026-12-01', '2027-02-28', f.id, e.id, '10:00', 2, 20, 6 from Facilities f, Employees e join People p on p.id = e.personId where f.code = 'gym' and p.email = 'employee16@example.com';

--The days of the courses: swimming for adults and padel on Monday and Wednesday,
--spinning and swimming for kids on Tuesday and Thursday, yoga on Friday and
--fitness on Saturday.
insert into CourseDays(courseId, day) select id, 'MONDAY' from Courses where name in ('Adult swimming', 'Padel beginners');
insert into CourseDays(courseId, day) select id, 'WEDNESDAY' from Courses where name in ('Adult swimming', 'Padel beginners');
insert into CourseDays(courseId, day) select id, 'TUESDAY' from Courses where name in ('Kids swimming', 'Autumn spinning');
insert into CourseDays(courseId, day) select id, 'THURSDAY' from Courses where name in ('Kids swimming', 'Autumn spinning');
insert into CourseDays(courseId, day) select id, 'FRIDAY' from Courses where name = 'Yoga';
insert into CourseDays(courseId, day) select id, 'SATURDAY' from Courses where name = 'Winter fitness';

--Number of each demo member (member1 to member150), read from the email, so the
--enrollments can be spread among them with simple rules.
drop table if exists demoMembers;
create temp table demoMembers as select m.id as memberId, cast(substr(p.email, 7, length(p.email) - 18) as integer) as n from Members m join People p on p.id = m.personId where p.email like 'member%@example.com';

--Each course takes the members whose number follows its rule, up to its capacity,
--so some members take two courses and others none.
insert into Enrollments(memberId, courseId, enrolledOn) select d.memberId, c.id, '2026-09-01' from demoMembers d join Courses c on c.name = 'Adult swimming' where d.n % 3 = 0 order by d.n limit 20;
insert into Enrollments(memberId, courseId, enrolledOn) select d.memberId, c.id, '2026-09-01' from demoMembers d join Courses c on c.name = 'Kids swimming' where d.n % 5 = 1 order by d.n limit 15;
insert into Enrollments(memberId, courseId, enrolledOn) select d.memberId, c.id, '2026-09-15' from demoMembers d join Courses c on c.name = 'Padel beginners' where d.n % 4 = 2 order by d.n limit 4;
insert into Enrollments(memberId, courseId, enrolledOn) select d.memberId, c.id, '2026-09-01' from demoMembers d join Courses c on c.name = 'Yoga' where d.n % 7 = 3 order by d.n limit 15;
insert into Enrollments(memberId, courseId, enrolledOn) select d.memberId, c.id, '2026-09-01' from demoMembers d join Courses c on c.name = 'Autumn spinning' where d.n % 10 = 4 order by d.n limit 15;
insert into Enrollments(memberId, courseId, enrolledOn) select d.memberId, c.id, '2026-11-15' from demoMembers d join Courses c on c.name = 'Winter fitness' where d.n % 9 = 5 order by d.n limit 20;
drop table if exists demoMembers;

--Trusted pass eligibility examples, resolved by stable email rather than seed IDs.
update Members set category = 'CHILD' where personId in (select id from People where email in ('member2@example.com', 'member5@example.com'));
update Members set category = 'SENIOR' where personId = (select id from People where email = 'member3@example.com');
update Members set familyEligible = 1 where personId in (select id from People where email in ('member4@example.com', 'member5@example.com'));

--Explicit simulated purchase history for two existing demo bundles only.
--Other seeded prices remain unknown. Balances and booking references are preserved.
insert into PassPurchases(memberId,purchasedAt,subtotalCents,volumePercent,memberPercent,familyPercent,totalCents,paymentMethod,requestToken)
select m.id,'2026-10-01T10:00:00',900,0,0,0,900,'CARD','demo-pass-member1' from Members m join People p on p.id=m.personId where p.email='member1@example.com';
insert into PassPurchases(memberId,purchasedAt,subtotalCents,volumePercent,memberPercent,familyPercent,totalCents,paymentMethod,requestToken)
select m.id,'2026-10-15T10:00:00',1300,0,50,0,650,'CASH','demo-pass-member2' from Members m join People p on p.id=m.personId where p.email='member2@example.com';
update Passes set purchaseId=(select id from PassPurchases where memberId=Passes.memberId and requestToken='demo-pass-member1'),paidCents=900
where memberId=(select m.id from Members m join People p on p.id=m.personId where p.email='member1@example.com') and purchasedOn='2026-10-01' and usesBought=10;
update Passes set purchaseId=(select id from PassPurchases where memberId=Passes.memberId and requestToken='demo-pass-member2'),paidCents=650
where memberId=(select m.id from Members m join People p on p.id=m.personId where p.email='member2@example.com') and purchasedOn='2026-10-15' and usesBought=15;

--More sample tickets, so the windows of the tickets have enough to show: more
--than twenty unclosed ones (the latest tickets of the administrator load 10 at a
--time), every status, type and facility, tickets without anybody assigned,
--tickets waiting for the author, merged duplicates, reassignments and changes of
--status made by an administrator. Authors and assignees are mostly employee1 to
--employee10, who have an account, so each case can be tried by logging in.
--They go at the end because they need every facility, the football court too.
--No two unclosed tickets share facility, type and day (see OneOpenTicketPerDay).

--Name (the email without @example.com) and id of each employee, so the rows
--below are written with names instead of ids.
drop table if exists demoPeople;
create temp table demoPeople as select e.id, substr(p.email, 1, instr(p.email, '@') - 1) as name from Employees e join People p on p.id = e.personId where p.email like '%@example.com';

--The tickets. firstAssignee is who the system gave the ticket to when it was
--opened, and assignee who has it now: they differ when an administrator
--reassigned it or put it back to open.
drop table if exists demoTickets;
create temp table demoTickets(code text, facility text, type text, status text, author text, firstAssignee text, assignee text, createdAt text, updatedAt text, description text);
insert into demoTickets values
  ('t01', 'gym', 'INSTALLATIONS', 'OPEN', 'employee6', null, null, '2026-11-23T09:15:00', '2026-11-23T09:15:00', 'La cinta de correr número 3 se para sola a los pocos minutos.'),
  ('t02', 'swimming-pool', 'OTHERS', 'OPEN', 'employee7', null, null, '2026-11-23T08:40:00', '2026-11-23T08:40:00', 'El reloj de la piscina va diez minutos atrasado.'),
  ('t03', 'padel-court', 'ECONOMIC_ISSUES', 'OPEN', 'employee8', null, null, '2026-11-22T19:05:00', '2026-11-22T19:05:00', 'Un socio dice que se le cobró dos veces la reserva del sábado.'),
  ('t04', 'football-court', 'PLATFORM', 'OPEN', 'employee9', null, null, '2026-11-22T17:30:00', '2026-11-22T17:30:00', 'El campo de fútbol no aparece en la web para reservar.'),
  ('t05', 'gym', 'PLATFORM', 'ASSIGNED', 'employee5', 'employee1', 'employee1', '2026-11-21T12:00:00', '2026-11-21T12:00:00', 'El torno de entrada del gimnasio no lee los carnés de socio.'),
  ('t06', 'swimming-pool', 'INSTALLATIONS', 'ASSIGNED', 'employee6', 'employee2', 'employee2', '2026-11-21T10:20:00', '2026-11-21T10:20:00', 'Una de las duchas de los vestuarios de la piscina no tiene agua caliente.'),
  ('t07', 'gym', 'ECONOMIC_ISSUES', 'PENDING_RESPONSE', 'employee7', 'employee3', 'employee3', '2026-11-20T16:45:00', '2026-11-21T09:00:00', 'No cuadra la caja del gimnasio del viernes: faltan 20 euros.'),
  ('t08', 'padel-court', 'INSTALLATIONS', 'ASSIGNED', 'employee8', 'employee21', 'employee22', '2026-11-20T11:00:00', '2026-11-20T13:00:00', 'Se ha soltado un cristal del fondo de la pista de pádel.'),
  ('t09', 'football-court', 'OTHERS', 'ASSIGNED', 'employee9', 'employee25', 'employee25', '2026-11-19T18:10:00', '2026-11-19T18:10:00', 'Faltan balones en el cuarto de material del campo de fútbol.'),
  ('t10', 'swimming-pool', 'PLATFORM', 'ASSIGNED', 'employee10', 'employee4', 'employee4', '2026-11-19T09:30:00', '2026-11-19T13:10:00', 'Las reservas de calle de la piscina no se pueden cancelar desde la web.'),
  ('t11', 'gym', 'INSTALLATIONS', 'OPEN', 'employee5', 'employee1', null, '2026-11-18T10:00:00', '2026-11-18T12:30:00', 'El aire acondicionado de la sala de spinning gotea.'),
  ('t12', 'padel-court', 'PLATFORM', 'PENDING_RESPONSE', 'employee6', 'employee22', 'employee22', '2026-11-17T20:00:00', '2026-11-18T09:15:00', 'La web no deja reservar la pista de pádel para cuatro personas.'),
  ('t13', 'football-court', 'INSTALLATIONS', 'ASSIGNED', 'employee10', 'employee26', 'employee26', '2026-11-17T08:00:00', '2026-11-17T08:00:00', 'Hay una zona del césped levantada cerca del córner.'),
  ('t14', 'swimming-pool', 'ECONOMIC_ISSUES', 'ASSIGNED', 'employee8', 'employee1', 'employee1', '2026-11-16T12:30:00', '2026-11-16T12:30:00', 'Un socio pide la devolución de un bono de baño que no ha usado.'),
  ('t15', 'gym', 'PLATFORM', 'ASSIGNED', 'employee9', 'employee2', 'employee2', '2026-11-15T09:00:00', '2026-11-15T09:00:00', 'El listado de reservas del gimnasio sale vacío al imprimirlo.'),
  ('t16', 'padel-court', 'OTHERS', 'OPEN', 'employee7', null, null, '2026-11-14T18:00:00', '2026-11-14T18:00:00', 'Han dejado olvidada una raqueta en la pista de pádel.'),
  ('t17', 'swimming-pool', 'INSTALLATIONS', 'PENDING_RESPONSE', 'employee5', 'employee4', 'employee4', '2026-11-13T07:50:00', '2026-11-13T10:00:00', 'El agua de la piscina está más fría de lo normal.'),
  ('t18', 'gym', 'OTHERS', 'ASSIGNED', 'employee10', 'employee1', 'employee3', '2026-11-12T16:00:00', '2026-11-13T09:00:00', 'La máquina de bebidas del gimnasio se queda con las monedas.'),
  ('t19', 'football-court', 'ECONOMIC_ISSUES', 'OPEN', 'employee6', null, null, '2026-11-11T19:30:00', '2026-11-11T19:30:00', 'No se ha cobrado el alquiler del campo al equipo del martes.'),
  ('t20', 'padel-court', 'INSTALLATIONS', 'ASSIGNED', 'employee5', 'employee21', 'employee21', '2026-11-10T10:00:00', '2026-11-10T10:00:00', 'Fallan dos focos de la pista de pádel por la noche.'),
  ('t21', 'swimming-pool', 'OTHERS', 'ASSIGNED', 'employee9', 'employee1', 'employee1', '2026-11-09T11:45:00', '2026-11-09T11:45:00', 'Hay que reponer los flotadores de la zona infantil.'),
  ('t22', 'gym', 'INSTALLATIONS', 'CLOSED', 'employee8', 'employee2', 'employee2', '2026-11-18T08:30:00', '2026-11-19T12:00:00', 'Se ha fundido la bombilla del vestuario masculino del gimnasio.'),
  ('t23', 'padel-court', 'PLATFORM', 'CLOSED', 'employee7', 'employee22', 'employee22', '2026-11-12T10:00:00', '2026-11-14T17:00:00', 'El datáfono de la recepción de pádel no imprime el justificante.');

insert into Tickets(facilityId, type, description, status, authorId, assigneeId, openedOn, createdAt, updatedAt)
select f.id, d.type, d.description, d.status,
       (select a.id from demoPeople a where a.name = d.author),
       (select s.id from demoPeople s where s.name = d.assignee),
       substr(d.createdAt, 1, 10), d.createdAt, d.updatedAt
from demoTickets d join Facilities f on f.code = d.facility order by d.createdAt;

--Id each ticket got, found by its time and its description.
drop table if exists demoTicketIds;
create temp table demoTicketIds as select d.code, t.id from demoTickets d join Tickets t on t.createdAt = d.createdAt and t.description = d.description;

--What happened when each ticket was opened: its author opened it and, when it
--has a first assignee, the system assigned it (null = the system).
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select i.id, a.id, 'status', null, 'OPEN', d.createdAt from demoTickets d join demoTicketIds i on i.code = d.code join demoPeople a on a.name = d.author;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select i.id, null, 'assignee', null, cast(f.id as text), d.createdAt from demoTickets d join demoTicketIds i on i.code = d.code join demoPeople f on f.name = d.firstAssignee;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select i.id, null, 'status', 'OPEN', 'ASSIGNED', d.createdAt from demoTickets d join demoTicketIds i on i.code = d.code where d.firstAssignee is not null;

--What happened later. For the assignee the old and new values are written as
--names, and they are turned into ids when inserted.
drop table if exists demoTicketEvents;
create temp table demoTicketEvents(code text, who text, field text, oldValue text, newValue text, changedAt text);
insert into demoTicketEvents values
  ('t07', 'employee3', 'status', 'ASSIGNED', 'PENDING_RESPONSE', '2026-11-21T09:00:00'),
  ('t08', 'admin1', 'assignee', 'employee21', 'employee22', '2026-11-20T13:00:00'),
  ('t10', 'employee4', 'status', 'ASSIGNED', 'PENDING_RESPONSE', '2026-11-19T11:00:00'),
  ('t10', 'employee10', 'status', 'PENDING_RESPONSE', 'ASSIGNED', '2026-11-19T13:10:00'),
  ('t11', 'admin1', 'status', 'ASSIGNED', 'OPEN', '2026-11-18T12:30:00'),
  ('t11', 'admin1', 'assignee', 'employee1', null, '2026-11-18T12:30:00'),
  ('t12', 'employee22', 'status', 'ASSIGNED', 'PENDING_RESPONSE', '2026-11-18T09:15:00'),
  ('t17', 'employee4', 'status', 'ASSIGNED', 'PENDING_RESPONSE', '2026-11-13T10:00:00'),
  ('t18', 'admin2', 'assignee', 'employee1', 'employee3', '2026-11-13T09:00:00'),
  ('t22', 'employee2', 'status', 'ASSIGNED', 'CLOSED', '2026-11-19T12:00:00'),
  ('t23', 'employee22', 'status', 'ASSIGNED', 'CLOSED', '2026-11-14T17:00:00');
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select i.id, w.id, v.field,
       case when v.field = 'assignee' then (select cast(o.id as text) from demoPeople o where o.name = v.oldValue) else v.oldValue end,
       case when v.field = 'assignee' then (select cast(n.id as text) from demoPeople n where n.name = v.newValue) else v.newValue end,
       v.changedAt
from demoTicketEvents v join demoTicketIds i on i.code = v.code left join demoPeople w on w.name = v.who order by v.changedAt, v.rowid;

--The comments: duplicates merged into a ticket, questions of the assignee to the
--author, the answer of an author and the resolutions of the closed tickets.
drop table if exists demoTicketComments;
create temp table demoTicketComments(code text, author text, kind text, text text, createdAt text);
insert into demoTicketComments values
  ('t04', 'employee10', 'MERGED_REPORT', 'Tampoco aparece el campo en la web desde el móvil.', '2026-11-22T18:00:00'),
  ('t06', 'employee6', 'COMMENT', 'Sigue igual esta mañana.', '2026-11-22T08:30:00'),
  ('t07', 'employee3', 'DETAILS_REQUEST', '¿Quién cerró la caja ese día y a qué hora?', '2026-11-21T09:00:00'),
  ('t10', 'employee4', 'DETAILS_REQUEST', '¿A qué hora falla la cancelación?', '2026-11-19T11:00:00'),
  ('t10', 'employee10', 'COMMENT', 'Por las mañanas, entre las 8 y las 10.', '2026-11-19T13:10:00'),
  ('t12', 'employee22', 'DETAILS_REQUEST', '¿Te sale algún mensaje de error al reservar?', '2026-11-18T09:15:00'),
  ('t14', 'employee5', 'MERGED_REPORT', 'Otro socio me ha pedido lo mismo en recepción.', '2026-11-16T17:00:00'),
  ('t17', 'employee4', 'DETAILS_REQUEST', '¿Cuántos grados marca el termómetro?', '2026-11-13T10:00:00'),
  ('t22', 'employee2', 'RESOLUTION', 'Cambiada la bombilla del vestuario.', '2026-11-19T12:00:00'),
  ('t23', 'employee22', 'RESOLUTION', 'Cambiado el rollo de papel del datáfono.', '2026-11-14T17:00:00');
insert into TicketComments(ticketId, authorId, kind, text, createdAt)
select i.id, a.id, c.kind, c.text, c.createdAt from demoTicketComments c join demoTicketIds i on i.code = c.code join demoPeople a on a.name = c.author order by c.createdAt;

--Whoever sent a merged duplicate is also a reporter of the ticket.
insert into TicketReporters(ticketId, employeeId)
select i.id, a.id from demoTicketComments c join demoTicketIds i on i.code = c.code join demoPeople a on a.name = c.author where c.kind = 'MERGED_REPORT';

--Passes sold over the last weeks, so the dashboard has sales to show. Each sale is
--the purchase of one bundle at the price of the catalogue, at the gym or the
--swimming pool, by a member who already holds a pass. They are added last: the
--crowd and the cases of member1 to member5 keep the passes they had. No sale falls
--on a Sunday.
drop table if exists demoSales;
create temp table demoSales as
select 'demo-sale-' || k as token, memberId, size, case size when 5 then 500 when 10 then 900 else 1300 end as cents,
       case k % 2 when 0 then 'gym' else 'swimming-pool' end as code,
       case strftime('%w', day) when '0' then date(day, '+1 day') else day end as day
from (select memberId, size, k, date('2026-10-01', '+' || ((k - 1) * 46 / 59) || ' days') as day
      from (select m.id as memberId, row_number() over (order by m.id) as k, case m.id % 3 when 0 then 5 when 1 then 10 else 15 end as size
            from Members m join People p on p.id = m.personId
            where p.email like 'member%@example.com' and p.email not in ('member1@example.com', 'member2@example.com', 'member3@example.com', 'member4@example.com', 'member5@example.com')
              and m.id % 2 = 0 and exists (select 1 from Passes s where s.memberId = m.id))
      where k <= 60);
insert into PassPurchases(memberId, purchasedAt, subtotalCents, volumePercent, memberPercent, familyPercent, totalCents, paymentMethod, requestToken)
select memberId, day || 'T10:00:00', cents, 0, 0, 0, cents, 'CARD', token from demoSales order by day, memberId;
insert into Passes(facilityId, memberId, usesBought, usesLeft, purchasedOn, purchaseId, paidCents)
select f.id, s.memberId, s.size, s.size, s.day, (select id from PassPurchases u where u.memberId = s.memberId and u.requestToken = s.token), s.cents
from demoSales s join Facilities f on f.code = s.code
order by s.day, s.memberId;
drop table if exists demoSales;

--Tickets of the last weeks, each with the history and the comments of how it got
--to its status: some closed, some waiting. admin1 takes part in three of them, so
--the dashboard has tickets it opens and tickets it does not.
drop table if exists demoTickets;
create temp table demoTickets as
with spec(n, code, type, description, status, author, assignee, openedAt, pendingAt, closedAt, note) as (values
  (1, 'gym', 'INSTALLATIONS', 'Una cinta de correr del gimnasio se detiene sola a los pocos minutos.', 'CLOSED', 'employee3@example.com', 'employee1@example.com', '2026-10-19T09:15:00', null, '2026-10-21T12:00:00', 'Se cambio la correa de la cinta.'),
  (2, 'swimming-pool', 'OTHERS', 'Faltan taquillas con llave en el vestuario de la piscina.', 'CLOSED', 'employee4@example.com', 'employee2@example.com', '2026-10-22T10:30:00', null, '2026-10-23T17:00:00', 'Se pusieron cerraduras nuevas en seis taquillas.'),
  (3, 'padel-court', 'INSTALLATIONS', 'Un foco de la pista de padel parpadea por la tarde.', 'CLOSED', 'employee5@example.com', 'admin1@example.com', '2026-10-27T18:45:00', null, '2026-11-02T11:00:00', 'Se cambio la lampara del foco.'),
  (4, 'football-court', 'PLATFORM', 'El campo de futbol no aparece en las reservas del sabado.', 'CLOSED', 'employee6@example.com', 'employee1@example.com', '2026-10-29T08:20:00', null, '2026-10-30T13:30:00', 'Era un filtro mal puesto en la plataforma, ya aparece.'),
  (5, 'gym', 'ECONOMIC_ISSUES', 'Un socio pago dos veces el bono de diez usos.', 'CLOSED', 'admin1@example.com', 'employee2@example.com', '2026-11-03T12:00:00', null, '2026-11-05T10:15:00', 'Se devolvio el segundo cobro al socio.'),
  (6, 'gym', 'OTHERS', 'Piden ampliar el horario de la sala de pesas los sabados.', 'PENDING_RESPONSE', 'employee7@example.com', 'admin1@example.com', '2026-11-04T16:10:00', '2026-11-05T10:00:00', null, 'Cuantas personas lo han pedido y para que franja?'),
  (7, 'swimming-pool', 'INSTALLATIONS', 'La escalera de la calle tres de la piscina tiene un peldano suelto.', 'ASSIGNED', 'employee8@example.com', 'employee1@example.com', '2026-11-09T07:50:00', null, null, null),
  (8, 'football-court', 'OTHERS', 'Los balones del campo de futbol estan desinflados.', 'OPEN', 'admin1@example.com', null, '2026-11-11T19:00:00', null, null, null),
  (9, 'padel-court', 'PLATFORM', 'La reserva de la pista de padel muestra horas ya pasadas.', 'ASSIGNED', 'employee9@example.com', 'employee2@example.com', '2026-11-12T11:40:00', null, null, null),
  (10, 'gym', 'INSTALLATIONS', 'El aire acondicionado del gimnasio no enfria.', 'OPEN', 'employee10@example.com', null, '2026-11-13T09:05:00', null, null, null),
  (11, 'swimming-pool', 'ECONOMIC_ISSUES', 'El recibo de octubre de un cursillo de natacion sale duplicado.', 'PENDING_RESPONSE', 'employee3@example.com', 'admin1@example.com', '2026-11-14T13:25:00', '2026-11-15T09:30:00', null, 'Puedes indicar el socio y el curso del recibo?'),
  (12, 'padel-court', 'OTHERS', 'Falta la red de repuesto en el almacen de la pista de padel.', 'CLOSED', 'employee4@example.com', 'employee1@example.com', '2026-11-16T08:00:00', null, '2026-11-16T09:30:00', 'Se trajo una red de repuesto del almacen central.'),
  (13, 'swimming-pool', 'POOL_WATER', 'El agua de la piscina esta turbia por la manana.', 'CLOSED', 'employee3@example.com', 'employee2@example.com', '2026-06-08T08:40:00', null, '2026-06-09T12:00:00', 'Se ajusto la dosis de cloro y se limpio el filtro.'),
  (14, 'gym', 'INSTALLATIONS', 'Una bicicleta estatica del gimnasio hace ruido al pedalear.', 'CLOSED', 'employee7@example.com', 'employee1@example.com', '2026-06-17T17:20:00', null, '2026-06-22T10:00:00', 'Se engraso la transmision de la bicicleta.'),
  (15, 'football-court', 'OTHERS', 'Los vestuarios del campo de futbol no tienen jabon.', 'CLOSED', 'employee8@example.com', 'employee2@example.com', '2026-06-26T19:10:00', null, '2026-06-27T09:00:00', 'Se repusieron los dispensadores de jabon.'),
  (16, 'swimming-pool', 'INSTALLATIONS', 'La ducha exterior de la piscina pierde agua.', 'CLOSED', 'employee4@example.com', 'employee1@example.com', '2026-07-06T11:00:00', null, '2026-07-10T13:00:00', 'Se cambio el grifo de la ducha.'),
  (17, 'padel-court', 'ECONOMIC_ISSUES', 'Un socio pide la factura de un bono de padel de junio.', 'CLOSED', 'admin1@example.com', 'employee2@example.com', '2026-07-21T09:30:00', null, '2026-07-22T11:15:00', 'Se envio la factura al correo del socio.'),
  (18, 'gym', 'INSTALLATIONS', 'El aire acondicionado del gimnasio gotea sobre una maquina.', 'CLOSED', 'employee9@example.com', 'employee1@example.com', '2026-08-04T16:45:00', null, '2026-08-11T10:30:00', 'Se limpio el desague del aparato.'),
  (19, 'swimming-pool', 'POOL_WATER', 'El ph del agua de la piscina sale alto en el control.', 'CLOSED', 'employee10@example.com', 'employee2@example.com', '2026-08-18T08:15:00', null, '2026-08-18T13:00:00', 'Se corrigio el ph y se repitio el control.'),
  (20, 'football-court', 'INSTALLATIONS', 'Una de las porterias del campo de futbol se mueve.', 'CLOSED', 'employee5@example.com', 'employee1@example.com', '2026-09-02T18:00:00', null, '2026-09-08T12:00:00', 'Se volvio a anclar la porteria al suelo.'),
  (21, 'gym', 'PLATFORM', 'Las reservas del gimnasio no muestran las plazas libres.', 'CLOSED', 'employee6@example.com', 'admin1@example.com', '2026-09-09T10:20:00', null, '2026-09-10T16:00:00', 'Se corrigio el calculo de plazas en la plataforma.'),
  (22, 'padel-court', 'INSTALLATIONS', 'Falta arena en una esquina de la pista de padel.', 'CLOSED', 'employee7@example.com', 'employee2@example.com', '2026-09-16T12:30:00', null, '2026-09-18T09:00:00', 'Se repuso y se cepillo la arena de la pista.'),
  (23, 'swimming-pool', 'OTHERS', 'Piden mas corcheras para separar las calles de nado.', 'CLOSED', 'employee8@example.com', 'employee1@example.com', '2026-09-24T09:00:00', null, '2026-10-01T10:00:00', 'Se compraron dos corcheras nuevas.'),
  (24, 'gym', 'ECONOMIC_ISSUES', 'El cobro de un bono del gimnasio aparece con otro importe.', 'CLOSED', 'employee3@example.com', 'admin1@example.com', '2026-10-05T13:10:00', null, '2026-10-07T12:00:00', 'Era el descuento de socio, se explico al socio.'),
  (25, 'football-court', 'PLATFORM', 'El campo de futbol aparece cerrado los viernes en la plataforma.', 'CLOSED', 'employee9@example.com', 'employee2@example.com', '2026-10-13T17:40:00', null, '2026-10-14T09:30:00', 'Se corrigio el horario del campo en la plataforma.'))
select spec.*, null as ticketId from spec;

insert into Tickets(facilityId, type, description, status, authorId, assigneeId, openedOn, createdAt, updatedAt)
select f.id, t.type, t.description, t.status, a.id, s.id, substr(t.openedAt, 1, 10), t.openedAt, coalesce(t.closedAt, t.pendingAt, t.openedAt)
from demoTickets t join Facilities f on f.code = t.code
join Employees a on a.personId = (select id from People where email = t.author)
left join Employees s on s.personId = (select id from People where email = t.assignee)
order by t.n;
update demoTickets set ticketId = (select id from Tickets where description = demoTickets.description);

insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select k.id, k.authorId, 'status', null, 'OPEN', t.openedAt from demoTickets t join Tickets k on k.id = t.ticketId order by t.n;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select k.id, null, 'assignee', null, cast(k.assigneeId as text), t.openedAt from demoTickets t join Tickets k on k.id = t.ticketId where k.assigneeId is not null order by t.n;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select k.id, null, 'status', 'OPEN', 'ASSIGNED', t.openedAt from demoTickets t join Tickets k on k.id = t.ticketId where k.assigneeId is not null order by t.n;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select k.id, k.assigneeId, 'status', 'ASSIGNED', 'PENDING_RESPONSE', t.pendingAt from demoTickets t join Tickets k on k.id = t.ticketId where t.pendingAt is not null order by t.n;
insert into TicketHistory(ticketId, changedById, field, oldValue, newValue, changedAt)
select k.id, k.assigneeId, 'status', 'ASSIGNED', 'CLOSED', t.closedAt from demoTickets t join Tickets k on k.id = t.ticketId where t.closedAt is not null order by t.n;

insert into TicketComments(ticketId, authorId, kind, text, createdAt)
select k.id, k.assigneeId, 'DETAILS_REQUEST', t.note, t.pendingAt from demoTickets t join Tickets k on k.id = t.ticketId where t.pendingAt is not null order by t.n;
insert into TicketComments(ticketId, authorId, kind, text, createdAt)
select k.id, k.assigneeId, 'RESOLUTION', t.note, t.closedAt from demoTickets t join Tickets k on k.id = t.ticketId where t.closedAt is not null order by t.n;
drop table if exists demoTickets;

--Six months of the club, from June to November, so the dashboard can compare a
--month, a week or a year with the one before: bookings that fill the facilities
--more or less depending on the month, the hour and the facility, and the passes
--that paid for them, bought along the way. The use dips in summer and grows in
--autumn. Each booked hour is one individual booking of one hour by one member.
--The history leaves alone the days of the crowd, from the 3rd to the 8th of
--November, and the facility and day of every case above, so the cases keep their
--rules. Its members are the ones without an account who hold a pass, each one
--a regular of one facility, and they take the hours in turn, so a member books
--again two open days later at the soonest, never within 24 hours.
drop table if exists historyMembers;
create temp table historyMembers as
select memberId, code, case memberId % 3 when 0 then 5 when 1 then 10 else 15 end as size,
       row_number() over (partition by code order by memberId) - 1 as slot,
       count(*) over (partition by code) as members
from (select memberId, case when rank <= 35 then 'gym' when rank <= 65 then 'swimming-pool' when rank <= 90 then 'padel-court' else 'football-court' end as code
      from (select m.id as memberId, row_number() over (order by m.id) as rank
            from Members m join People p on p.id = m.personId
            where p.email like 'member%@example.com' and p.email not in ('member1@example.com', 'member2@example.com', 'member3@example.com', 'member4@example.com', 'member5@example.com')
              and exists (select 1 from Passes s where s.memberId = m.id)));

--The hours booked: an hour of a facility is booked when a number drawn from the
--day, the hour and the facility falls under its rate. The rate is the one of the
--month, more for the gym and less for the football court, more in the evening
--and the morning and less after lunch.
drop table if exists historyHours;
create temp table historyHours as
with recursive days(day) as (select '2026-06-01' union all select date(day, '+1 day') from days where day < '2026-11-28'),
hours(hour) as (select 8 union all select hour + 1 from hours where hour < 19),
places(code, rank, factor) as (values ('gym', 1, 115), ('swimming-pool', 2, 105), ('padel-court', 3, 95), ('football-court', 4, 75)),
months(month, rate) as (values ('06', 45), ('07', 40), ('08', 30), ('09', 58), ('10', 66), ('11', 85))
select f.code, d.day, h.hour
from days d join months m on m.month = substr(d.day, 6, 2), hours h, places f
where strftime('%w', d.day) <> '0'
  and not (d.day between '2026-11-03' and '2026-11-08')
  and not (f.code = 'swimming-pool' and d.day in ('2026-10-20', '2026-11-10', '2026-11-13'))
  and not (f.code = 'padel-court' and d.day in ('2026-11-11', '2026-11-12', '2026-11-14'))
  and (cast(julianday(d.day) as integer) * 7919 + h.hour * 104729 + f.rank * 1299709 + (cast(julianday(d.day) as integer) % 97) * h.hour * 13) % 100
      < min(95, m.rate * f.factor / 100 + case when h.hour between 17 and 19 then 20 when h.hour between 9 and 11 then 10 when h.hour between 13 and 15 then -15 else 0 end);

--Who books each hour: the regulars of the facility in turn. Each use of a member
--is numbered, so it can be paid from the pass it falls in.
drop table if exists historyBookings;
create temp table historyBookings as
select code, day, hour, memberId, size, (useNo - 1) / size + 1 as passNo
from (select h.code, h.day, h.hour, m.memberId, m.size,
             row_number() over (partition by m.memberId order by h.day, h.hour) as useNo
      from (select code, day, hour, row_number() over (partition by code order by day, hour) - 1 as position from historyHours) h
      join historyMembers m on m.code = h.code and m.slot = h.position % m.members);

--The passes of the regulars, at the price of the catalogue, each one in a purchase
--of its own: the first one along May, before the history starts, and each next one
--the open day before its first use. The last pass of a member keeps the uses it
--did not spend.
drop table if exists historyPasses;
create temp table historyPasses as
select memberId, code, size, passNo, 'demo-history-' || passNo || '-' || code as token,
       case size when 5 then 500 when 10 then 900 else 1300 end as cents, count(*) as spent,
       case when passNo = 1 then date('2026-05-04', '+' || (memberId % 24 + case strftime('%w', date('2026-05-04', '+' || (memberId % 24) || ' days')) when '0' then 1 else 0 end) || ' days')
            when strftime('%w', date(min(day), '-1 day')) = '0' then date(min(day), '-2 days') else date(min(day), '-1 day') end as boughtOn
from historyBookings group by memberId, code, size, passNo;
insert into PassPurchases(memberId, purchasedAt, subtotalCents, volumePercent, memberPercent, familyPercent, totalCents, paymentMethod, requestToken)
select memberId, boughtOn || 'T07:30:00', cents, 0, 0, 0, cents, case memberId % 4 when 0 then 'CASH' else 'CARD' end, token
from historyPasses order by boughtOn, memberId;
insert into Passes(facilityId, memberId, usesBought, usesLeft, purchasedOn, purchaseId, paidCents)
select f.id, h.memberId, h.size, h.size - h.spent, h.boughtOn, u.id, h.cents
from historyPasses h join Facilities f on f.code = h.code
join PassPurchases u on u.memberId = h.memberId and u.requestToken = h.token
order by h.boughtOn, h.memberId;

--The bookings, made the day before, with their slot and their attendee, who pays
--from the pass the use falls in.
insert into Bookings(facilityId, bookerId, kind, startsAt, status, createdAt, updatedAt)
select f.id, b.memberId, 'INDIVIDUAL', b.day || 'T' || printf('%02d', b.hour) || ':00:00', 'ACTIVE',
       date(b.day, '-1 day') || 'T' || printf('%02d', 8 + b.memberId % 12) || ':00:00',
       date(b.day, '-1 day') || 'T' || printf('%02d', 8 + b.memberId % 12) || ':00:00'
from historyBookings b join Facilities f on f.code = b.code
order by b.day, b.hour, f.id;
insert into BookingSlots(bookingId, startsAt, endsAt)
select k.id, k.startsAt, strftime('%Y-%m-%dT%H:%M:%S', k.startsAt, '+1 hour')
from historyBookings b join Bookings k on k.bookerId = b.memberId and k.startsAt = b.day || 'T' || printf('%02d', b.hour) || ':00:00';
insert into BookingAttendees(bookingId, memberId, passId)
select k.id, b.memberId, s.id
from historyBookings b join Bookings k on k.bookerId = b.memberId and k.startsAt = b.day || 'T' || printf('%02d', b.hour) || ':00:00'
join PassPurchases u on u.memberId = b.memberId and u.requestToken = 'demo-history-' || b.passNo || '-' || b.code
join Passes s on s.purchaseId = u.id;
drop table if exists historyBookings;
drop table if exists historyPasses;
drop table if exists historyHours;
drop table if exists historyMembers;
