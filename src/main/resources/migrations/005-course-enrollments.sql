-- Run through Database.upgradeCourseEnrollments() to preserve history and IDs.
create temporary table EnrollmentSequence (seq integer not null);
insert into EnrollmentSequence select coalesce((select seq from sqlite_sequence where name = 'Enrollments'), 0);

create table EnrollmentsUpgrade (
    id integer primary key autoincrement not null,
    version integer not null default 1,
    memberId integer not null references Members(id),
    courseId integer not null references Courses(id),
    enrolledOn varchar(10) not null,
    cancelledOn varchar(10),
    check (cancelledOn is null or cancelledOn >= enrolledOn)
);
insert into EnrollmentsUpgrade(id, version, memberId, courseId, enrolledOn)
    select id, version, memberId, courseId, enrolledOn from Enrollments;
drop table Enrollments;
alter table EnrollmentsUpgrade rename to Enrollments;
update sqlite_sequence set seq = max(seq, (select seq from EnrollmentSequence)) where name = 'Enrollments';
drop table EnrollmentSequence;

create index EnrollmentsByCourse on Enrollments(courseId);
create unique index OneActiveCourseEnrollment on Enrollments(memberId, courseId) where cancelledOn is null;

create table CourseWaitingList (
    id integer primary key autoincrement not null,
    memberId integer not null references Members(id),
    courseId integer not null references Courses(id),
    joinedOn varchar(10) not null,
    unique (memberId, courseId)
);
create index CourseWaitingListByCourse on CourseWaitingList(courseId, id);
