--Scenario of the demo with the whole club covered: every facility has a team, so
--every one can be booked and the club map shows the staff of each. It runs after
--data.sql and demos/base.sql, and writes no id by hand.

--Each team holds a full time and a part time employee of each rest day, so one
--of them works from 08:00 to 20:00 every day from Monday to Saturday. Team Indoor
--takes the first four employees, who have an account, so their tickets can be
--tried from the map, and the other two take employees without one.
insert into WorkTeams(name) values ('Team Indoor');
insert into WorkTeams(name) values ('Team Courts');
insert into WorkTeams(name) values ('Team Field');
update Facilities set workTeamId = (select id from WorkTeams where name = 'Team Indoor'), version = version + 1 where code in ('gym', 'swimming-pool');
update Facilities set workTeamId = (select id from WorkTeams where name = 'Team Courts'), version = version + 1 where code = 'padel-court';
update Facilities set workTeamId = (select id from WorkTeams where name = 'Team Field'), version = version + 1 where code = 'football-court';
update Employees set workTeamId = (select id from WorkTeams where name = 'Team Indoor'), version = version + 1 where personId in (select id from People where email in ('employee1@example.com', 'employee2@example.com', 'employee3@example.com', 'employee4@example.com'));
update Employees set workTeamId = (select id from WorkTeams where name = 'Team Courts'), version = version + 1 where personId in (select id from People where email in ('employee21@example.com', 'employee22@example.com', 'employee23@example.com', 'employee24@example.com'));
update Employees set workTeamId = (select id from WorkTeams where name = 'Team Field'), version = version + 1 where personId in (select id from People where email in ('employee25@example.com', 'employee26@example.com', 'employee27@example.com', 'employee28@example.com'));

--An incident of the padel court that a member of its team handles, so the map
--shows the load of the team.
insert into Tickets(facilityId, type, description, status, authorId, assigneeId, openedOn, createdAt, updatedAt)
select f.id, 'PLATFORM', 'Las luces de la pista no se encienden desde el panel.', 'ASSIGNED', a.id, e.id,
       '2026-11-06', '2026-11-06T10:15:00', '2026-11-06T10:15:00'
from Facilities f, Employees a join People ap on ap.id = a.personId, Employees e join People ep on ep.id = e.personId
where f.code = 'padel-court' and ap.email = 'employee5@example.com' and ep.email = 'employee21@example.com';
