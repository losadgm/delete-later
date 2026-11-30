--Initial data of the database: what the application needs to work. That is the
--system administrator, an employee with its weekly schedule and its account,
--whose only purpose is to sign in the first time and set the rest up, and the
--facilities. The demo data (demos/) adds many more employees, a few of them
--with an account (two administrators and ten operators), and members. Each
--schedule works five days out of Monday to Saturday, with the hours of its
--workday type and inside the working day.

--Neither script writes an id by hand: every row takes the id that follows the
--last one of its table, so they can be loaded in any order and this one can grow
--without touching the demo. The ids that are needed later are read while the
--script runs, in the 'seed' row.
drop table if exists seed;
create temp table seed as select 0 as scheduleId, 0 as personId, 0 as employeeId;

--Schedule of the employee: full time, 8 h per day, inside the working day.
insert into Schedules(workdayType) values ('FULL_TIME');
update seed set scheduleId = (select max(id) from Schedules);

--Five full time work periods: Monday to Thursday and Saturday, 08:00 to 16:00.
insert into WorkPeriods(scheduleId, day, startTime, endTime) select scheduleId, 'MONDAY', '08:00', '16:00' from seed;
insert into WorkPeriods(scheduleId, day, startTime, endTime) select scheduleId, 'TUESDAY', '08:00', '16:00' from seed;
insert into WorkPeriods(scheduleId, day, startTime, endTime) select scheduleId, 'WEDNESDAY', '08:00', '16:00' from seed;
insert into WorkPeriods(scheduleId, day, startTime, endTime) select scheduleId, 'THURSDAY', '08:00', '16:00' from seed;
insert into WorkPeriods(scheduleId, day, startTime, endTime) select scheduleId, 'SATURDAY', '08:00', '16:00' from seed;

--The gym, the minimal facility the PTO and ticket tests use.
insert or ignore into Facilities(code, name, type) values ('gym', 'Gym', 'GYM');

--Person: the system administrator is not a person of the staff, so its data
--only name the role. The nif is the first valid one, 00000000T, which no real
--document has, and the email is on the domain of the application, not on the
--example.com of the demo and test data.
insert into People(nif, name, surname, email, addressLine1, addressLine2) values ('00000000T', 'System', 'Administrator', 'admin@ips103.local', 'Head office', '');
update seed set personId = (select max(id) from People);

--Account of the system administrator, who signs in as 'admin'.
insert into Users(personId, username, role) select personId, 'admin', 'ADMIN' from seed;

--Employee: the system administrator, employed as that person.
insert into Employees(personId, scheduleId) select personId, scheduleId from seed;
update seed set employeeId = (select max(id) from Employees);

--Facilities start unassigned. The administrator creates the work teams and
--assigns employees and facilities through the team creation feature.
insert or ignore into Facilities(code, name, type) values ('swimming-pool', 'Swimming pool', 'POOL');
insert or ignore into Facilities(code, name, type) values ('padel-court', 'Padel court', 'COURT');
insert or ignore into Facilities(code, name, type) values ('football-court', 'Football court', 'FIELD');
--The capacity of each facility: the most members a booking of it may have. The
--club confirmed the padel and the football courts, the others are an estimate:
--the gym holds twenty people at a time, the swimming pool twenty five.
--They are set apart from the insert, so a facility the demo created first gets
--them too.
update Facilities set capacity = 20 where name = 'Gym';
update Facilities set capacity = 25 where name = 'Swimming pool';
update Facilities set capacity = 4 where name = 'Padel court';
update Facilities set capacity = 32 where name = 'Football court';
