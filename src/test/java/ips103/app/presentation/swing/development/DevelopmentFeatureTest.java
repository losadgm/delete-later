package ips103.app.presentation.swing.development;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.User.Role;
import ips103.app.service.auth.permission.RoleGrants;

/**
 * Unit tests of the features of the development hub.
 */
class DevelopmentFeatureTest {
    @Test
    void translatesThePassesEntry() {
        var original = ips103.app.presentation.utils.i18n.Messages.locale();
        try {
            ips103.app.presentation.utils.i18n.Messages.setLocale(java.util.Locale.ENGLISH);
            assertEquals("Passes", DevelopmentFeature.PASSES.text());
            ips103.app.presentation.utils.i18n.Messages.setLocale(java.util.Locale.forLanguageTag("es"));
            assertEquals("Bonos", DevelopmentFeature.PASSES.text());
        } finally { ips103.app.presentation.utils.i18n.Messages.setLocale(original); }
    }

    @Test
    void offersEveryFeatureToAnAdministrator() {
        assertEquals(List.of(DevelopmentFeature.values()),
                DevelopmentFeature.availableTo(RoleGrants.of(Role.ADMIN)::contains));
    }

    @Test
    void offersTheTicketAndPtoFeaturesToAnOperator() {
        // An operator holds what a member does: the bookings window opens only for
        // one who is also a member.
        assertEquals(List.of(DevelopmentFeature.TICKETS, DevelopmentFeature.POOL_MONITORING, DevelopmentFeature.TIME_OFF_REQUESTS,
                DevelopmentFeature.MEMBER_COURSES, DevelopmentFeature.BOOKINGS, DevelopmentFeature.PASSES, DevelopmentFeature.FACILITY_MAP,
                DevelopmentFeature.MY_DATA),
                DevelopmentFeature.availableTo(RoleGrants.of(Role.OPERATOR)::contains));
    }

    @Test
    void offersTheBookingsTheMapAndTheirDataToAMember() {
        assertEquals(List.of(DevelopmentFeature.MEMBER_COURSES, DevelopmentFeature.BOOKINGS, DevelopmentFeature.PASSES, DevelopmentFeature.FACILITY_MAP,
                DevelopmentFeature.MY_DATA),
                DevelopmentFeature.availableTo(RoleGrants.of(Role.MEMBER)::contains));
    }
}
