--Scenario of the demo with a club half set up: only the padel court has a team,
--so the club map and the bookings show facilities without staff, which cannot be
--booked, and the administrator can create the teams they lack. It runs after
--data.sql and demos/base.sql, and writes no id by hand.

--Team Courts covers the padel court with four employees without an account, a
--full time and a part time one of each rest day, so one of them works from 08:00
--to 20:00 every day from Monday to Saturday.
insert into WorkTeams(name) values ('Team Courts');
update Facilities set workTeamId = (select id from WorkTeams where name = 'Team Courts'), version = version + 1 where code = 'padel-court';
update Employees set workTeamId = (select id from WorkTeams where name = 'Team Courts'), version = version + 1 where personId in (select id from People where email in ('employee21@example.com', 'employee22@example.com', 'employee23@example.com', 'employee24@example.com'));

--An incident of the padel court that a member of its team handles, so the map
--shows the load of the team.
insert into Tickets(facilityId, type, description, status, authorId, assigneeId, openedOn, createdAt, updatedAt)
select f.id, 'PLATFORM', 'Las luces de la pista no se encienden desde el panel.', 'ASSIGNED', a.id, e.id,
       '2026-11-06', '2026-11-06T10:15:00', '2026-11-06T10:15:00'
from Facilities f, Employees a join People ap on ap.id = a.personId, Employees e join People ep on ep.id = e.personId
where f.code = 'padel-court' and ap.email = 'employee5@example.com' and ep.email = 'employee21@example.com';
