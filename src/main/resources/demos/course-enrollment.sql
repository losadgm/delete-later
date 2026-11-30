--Load after base.sql and staffed.sql on a fresh demo database. Fixed review date:
--2026-11-28. Resolve every relationship by stable names/accounts, never seed IDs.
--The August start dates put these four rows before the existing school-year
--courses. All durations are the existing 1- or 2-hour values.

insert into Courses(name, monthlyFeeCents, startDate, endDate, facilityId, coachId, sessionStart, sessionHours, capacity, quorum)
select 'Aqua Zumba', 3200, '2026-08-01', '2027-06-30', f.id, e.id, '10:00', 1, 3, 2
from Facilities f, Employees e join People p on p.id=e.personId
where f.code='swimming-pool' and p.email='employee17@example.com';
insert into Courses(name, monthlyFeeCents, startDate, endDate, facilityId, coachId, sessionStart, sessionHours, capacity, quorum)
select 'Badminton', 2850, '2026-08-01', '2027-06-30', f.id, e.id, '14:00', 2, 6, 2
from Facilities f, Employees e join People p on p.id=e.personId
where f.code='gym' and p.email='employee18@example.com';
insert into Courses(name, monthlyFeeCents, startDate, endDate, facilityId, coachId, sessionStart, sessionHours, capacity, quorum)
select 'Circuit training', 2600, '2026-08-01', '2027-06-30', f.id, e.id, '10:00', 1, 2, 1
from Facilities f, Employees e join People p on p.id=e.personId
where f.code='gym' and p.email='employee22@example.com';
insert into Courses(name, monthlyFeeCents, startDate, endDate, facilityId, coachId, sessionStart, sessionHours, capacity, quorum)
select 'Mobility', 2400, '2026-08-01', '2027-06-30', f.id, e.id, '10:00', 1, 5, 2
from Facilities f, Employees e join People p on p.id=e.personId
where f.code='gym' and p.email='employee21@example.com';

insert into CourseDays(courseId,day) select id,'TUESDAY' from Courses where name='Aqua Zumba';
insert into CourseDays(courseId,day) select id,'THURSDAY' from Courses where name='Badminton';
insert into CourseDays(courseId,day) select id,'WEDNESDAY' from Courses where name='Circuit training';
insert into CourseDays(courseId,day) select id,'MONDAY' from Courses where name='Mobility';

insert into Enrollments(memberId,courseId,enrolledOn)
select m.id,c.id,'2026-11-01' from Members m join Users u on u.personId=m.personId cross join Courses c
where c.name='Aqua Zumba' and u.username in ('member2','member3','member4');
insert into Enrollments(memberId,courseId,enrolledOn)
select m.id,c.id,'2026-11-01' from Members m join Users u on u.personId=m.personId cross join Courses c
where c.name='Badminton' and u.username='member2';
insert into Enrollments(memberId,courseId,enrolledOn)
select m.id,c.id,'2026-11-01' from Members m join Users u on u.personId=m.personId cross join Courses c
where c.name='Circuit training' and u.username in ('member2','member3');
insert into Enrollments(memberId,courseId,enrolledOn)
select m.id,c.id,'2026-11-01' from Members m join Users u on u.personId=m.personId cross join Courses c
where c.name='Mobility' and u.username='member1';

--Explicit insert order determines FIFO, even though all join dates are equal.
--All three waiting members have real demo accounts, including the staff member.
insert into CourseWaitingList(memberId,courseId,joinedOn)
select m.id,c.id,'2026-11-01' from Members m join Users u on u.personId=m.personId cross join Courses c
where c.name='Aqua Zumba' and u.username='member5';
insert into CourseWaitingList(memberId,courseId,joinedOn)
select m.id,c.id,'2026-11-01' from Members m join Users u on u.personId=m.personId cross join Courses c
where c.name='Aqua Zumba' and u.username='member1';
insert into CourseWaitingList(memberId,courseId,joinedOn)
select m.id,c.id,'2026-11-01' from Members m join Users u on u.personId=m.personId cross join Courses c
where c.name='Aqua Zumba' and u.username='employee1';
