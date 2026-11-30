package ips103.app.presentation.swing.course;

import java.util.List;
import java.util.function.Supplier;

import ips103.app.domain.value.CourseParticipation;
import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.presentation.utils.i18n.Messages;

/** Course snapshots and request state, owned by the Swing event thread. */
public final class MemberCoursesViewModel {
    public enum Action { SIGN_UP, JOIN_WAITING_LIST, QUIT }

    List<MemberCourseSummary> courses = List.of();
    boolean loading;
    boolean updating;
    boolean loaded;
    boolean blocked;
    Supplier<String> notice = () -> "";
    Supplier<String> loadError = () -> "";

    boolean busy() { return loading || updating; }

    boolean canAct(MemberCourseSummary course, Action action) {
        if (blocked || busy() || !loaded) return false;
        return switch (action) {
            case QUIT -> course.participation() == CourseParticipation.ENROLLED;
            case SIGN_UP -> course.memberActive() && course.participation() == CourseParticipation.NONE
                    && course.freePlaces() > 0;
            case JOIN_WAITING_LIST -> course.memberActive() && course.participation() == CourseParticipation.NONE
                    && course.freePlaces() == 0;
        };
    }

    void revoke() {
        blocked = true;
        courses = List.of();
        loaded = loading = updating = false;
        notice = () -> Messages.text("memberCourses.sessionChanged");
        loadError = () -> "";
    }
}
