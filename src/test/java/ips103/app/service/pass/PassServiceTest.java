package ips103.app.service.pass;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.MemberCategory;
import ips103.app.domain.value.PassCart;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.Command;
import ips103.app.service.CommandExecutor;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

class PassServiceTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 23, 9, 30);
    private static final PassCart TWO_TENS = cart(10, 2);
    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private long ana;
    private long bea;

    @BeforeEach
    void setup() {
        work = new InMemoryUnitOfWork();
        var facility = new ips103.app.domain.entity.Facility();
        facility.setName("Gym");
        work.forFacilities().add(facility);
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        root.clock.set(NOW, ZoneOffset.UTC);
        ana = work.forMembers().save(member("12345678Z", "ana")).getId();
        bea = work.forMembers().save(member("11111111H", "bea")).getId();
        signIn(ana, Role.MEMBER);
    }

    @ParameterizedTest
    @MethodSource("eligibility")
    void usesStoredCategoryAndIndependentFamilyFlag(MemberCategory category, boolean family, int total) throws Exception {
        work.forMembers().setPassEligibility(ana, category, family);
        var quote = root.passes.quote(ana, 1L, TWO_TENS);
        assertEquals(total, quote.totalCents());
        assertTrue(root.passes.myPasses(ana).passes().isEmpty(), "quoting grants no uses");
        var result = root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD, total, "own");
        assertEquals(total, result.totalCents());
        assertEquals(20, result.totalUses());
        assertEquals(2, result.passIds().size());
        var header = work.forPassPurchases().findById(result.purchaseId()).orElseThrow();
        assertEquals(NOW, header.getPurchasedAt());
        assertEquals(1800, header.getSubtotalCents());
        assertEquals(20, header.getVolumePercent());
        assertEquals(category == MemberCategory.STANDARD ? 0 : 50, header.getMemberPercent());
        assertEquals(family ? 5 : 0, header.getFamilyPercent());
        assertEquals(ana, header.getMemberId());
        var history = root.passes.myPasses(ana);
        assertEquals(20, history.usesLeft());
        assertEquals(total, history.passes().stream().mapToInt(Pass::getPaidCents).sum());
        for (Pass pass : history.passes()) {
            assertEquals(10, pass.getUsesBought());
            assertEquals(10, pass.getUsesLeft());
            assertEquals(NOW.toLocalDate(), pass.getPurchasedOn());
            assertEquals(result.purchaseId(), pass.getPurchaseId());
        }
        assertTrue(work.forPasses().findAllOf(bea).isEmpty());
    }

    static Stream<Arguments> eligibility() {
        return Stream.of(Arguments.of(MemberCategory.STANDARD, false, 1440),
                Arguments.of(MemberCategory.STANDARD, true, 1368),
                Arguments.of(MemberCategory.CHILD, false, 720), Arguments.of(MemberCategory.CHILD, true, 684),
                Arguments.of(MemberCategory.SENIOR, false, 720), Arguments.of(MemberCategory.SENIOR, true, 684));
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void everyInheritedRoleCanBuyOnlyForItsOwnMembership(Role role) throws Exception {
        signIn(ana, role);
        assertTrue(root.authorization.has(Permission.PURCHASE_PASSES));
        assertTrue(root.authorization.has(Permission.VIEW_OWN_PASSES));
        assertThrows(AccessDeniedException.class, () -> root.passes.quote(bea, 1L, TWO_TENS));
        assertThrows(AccessDeniedException.class,
                () -> root.passes.purchase(bea, 1L, TWO_TENS, PassPaymentMethod.CARD, 1440, "other"));
        assertThrows(AccessDeniedException.class, () -> root.passes.myPasses(bea));
        assertEquals(1440, root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CASH, 1440, "own").totalCents());
    }

    @Test
    void signedOutAndMembershiplessUsersCannotQuoteBuyOrRead() {
        root.session.logout();
        assertDenied();
        root.session.login(new Principal(new User(99, 1, 0, "admin", Role.ADMIN), Set.of()));
        assertDenied();
        assertTrue(work.forPasses().findAllOf(ana).isEmpty());
    }

    private void assertDenied() {
        assertThrows(AccessDeniedException.class, () -> root.passes.quote(ana, 1L, TWO_TENS));
        assertThrows(AccessDeniedException.class,
                () -> root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD, 1440, "denied"));
        assertThrows(AccessDeniedException.class, () -> root.passes.myPasses(ana));
    }

    @Test
    void sessionChangePreventsSubmissionOfPreviousMembersCart() {
        signIn(bea, Role.MEMBER);
        assertDenied();
    }

    @Test
    void rejectsMissingMembershipEvenIfStalePrincipalOwnsItsId() {
        signIn(999, Role.MEMBER);
        assertRule("pass.member.notFound", () -> root.passes.quote(999, 1L, TWO_TENS));
        assertRule("pass.member.notFound", () -> root.passes.purchase(999, 1L, TWO_TENS, PassPaymentMethod.CARD, 1440, "missing"));
        assertRule("pass.member.notFound", () -> root.passes.myPasses(999));
    }

    @Test
    void inactiveMemberCanReadHistoryButCannotObtainNewQuoteOrPurchase() throws Exception {
        root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CASH, 1440, "before");
        work.forMembers().deactivate(ana);
        assertRule("pass.member.inactive", () -> root.passes.quote(ana, 1L, TWO_TENS));
        assertRule("pass.member.inactive", () -> root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CASH, 1440, "after"));
        assertEquals(20, root.passes.myPasses(ana).usesLeft());
        assertTrue(work.forPassPurchases().findByRequestToken(ana, "after").isEmpty());
    }

    @Test
    void eligibilityChangeRequiresReviewBeforeAnyWrites() throws Exception {
        int displayed = root.passes.quote(ana, 1L, TWO_TENS).totalCents();
        work.forMembers().setPassEligibility(ana, MemberCategory.CHILD, true);
        QuoteChangedException changed = assertThrows(QuoteChangedException.class,
                () -> root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD, displayed, "review"));
        assertEquals(684, changed.currentQuote().totalCents());
        assertTrue(root.passes.myPasses(ana).passes().isEmpty());
        assertTrue(work.forPassPurchases().findByRequestToken(ana, "review").isEmpty());
        assertEquals(684, root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD,
                changed.currentQuote().totalCents(), "review").totalCents());
    }

    @ParameterizedTest
    @MethodSource("invalidCarts")
    void invalidCartsNeverWrite(PassCart cart) {
        assertThrows(BusinessException.class, () -> root.passes.quote(ana, 1L, cart));
        assertThrows(BusinessException.class,
                () -> root.passes.purchase(ana, 1L, cart, PassPaymentMethod.CARD, 0, "invalid"));
        assertTrue(work.forPasses().findAllOf(ana).isEmpty());
        assertTrue(work.forPassPurchases().findByRequestToken(ana, "invalid").isEmpty());
    }

    static Stream<Arguments> invalidCarts() {
        return Stream.of(Arguments.of((Object) null), Arguments.of(new PassCart(List.of())),
                Arguments.of(cart(5, 0)), Arguments.of(cart(5, -1)), Arguments.of(cart(7, 1)),
                Arguments.of(cart(15, 101)), Arguments.of(cart(15, Integer.MAX_VALUE)));
    }

    @Test
    void missingPaymentTokenAndUnreviewedAmountNeverWrite() {
        assertRule("pass.payment.required", () -> root.passes.purchase(ana, 1L, TWO_TENS, null, 1440, "invalid"));
        for (String token : new String[] { null, "", " " })
            assertRule("pass.request.required", () -> root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD, 1440, token));
        assertThrows(QuoteChangedException.class,
                () -> root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD, 1, "cheap"));
        assertTrue(work.forPasses().findAllOf(ana).isEmpty());
    }

    @Test
    void exactRetryReturnsOriginalResultEvenAfterUsesAndEligibilityChange() throws Exception {
        var first = root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD, 1440, "retry");
        Pass pass = work.forPasses().findById(first.passIds().get(0)).orElseThrow();
        pass.spendUse();
        work.forPasses().update(pass);
        work.forMembers().setPassEligibility(ana, MemberCategory.SENIOR, true);
        work.forMembers().deactivate(ana);
        root.clock.set(NOW.plusYears(1), ZoneOffset.UTC);
        assertEquals(first, root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD, 1440, "retry"));
        assertEquals(19, root.passes.myPasses(ana).usesLeft());
        assertEquals(2, work.forPasses().findAllOf(ana).size());
    }

    @Test
    void memoryTransactionRestoresAllPurchaseWritesWhenCompletionFails() {
        var delegate = new InMemoryCommandExecutor(work);
        var failing = new CompositionRoot(new CommandExecutor() {
            @Override public <T> T execute(Command<T> command) throws BusinessException {
                return delegate.execute(unit -> {
                    command.execute(unit);
                    throw new IllegalStateException("simulated failure before commit");
                });
            }
        });
        failing.session.login(Principal.fromMember(new User(1,1,0,"ana",Role.MEMBER),ana));
        assertThrows(IllegalStateException.class,
                () -> failing.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD, 1440, "rollback"));
        assertTrue(work.forPasses().findAllOf(ana).isEmpty());
        assertTrue(work.forPassPurchases().findByRequestToken(ana,"rollback").isEmpty());
    }

    @Test
    void reusedTokenWithDifferentCartMethodOrAmountIsRejected() throws Exception {
        root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD, 1440, "same");
        assertRule("pass.request.conflict", () -> root.passes.purchase(ana, 1L, cart(5, 4), PassPaymentMethod.CARD, 1440, "same"));
        assertRule("pass.request.conflict", () -> root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CASH, 1440, "same"));
        assertRule("pass.request.conflict", () -> root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD, 1, "same"));
        assertEquals(2, work.forPasses().findAllOf(ana).size());
        root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD, 1440, "new");
        assertEquals(40, root.passes.myPasses(ana).usesLeft());
        signIn(bea, Role.MEMBER);
        root.passes.purchase(bea, 1L, TWO_TENS, PassPaymentMethod.CARD, 1440, "same");
        assertEquals(20, root.passes.myPasses(bea).usesLeft());
    }

    @Test
    void historyIncludesExhaustedAndUnpricedLegacyPassesAndIsIsolatedFromMutations() throws Exception {
        Pass legacy = work.forPasses().save(new Pass(0,0,ana,5,0,LocalDate.of(2020,1,1), null, null, 1L));
        work.forPasses().save(new Pass(0,0,bea,15,15,NOW.toLocalDate(), null, null, 1L));
        var bought = root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CASH, 1440, "history");
        var history = root.passes.myPasses(ana);
        assertEquals(List.of(bought.passIds().get(1), bought.passIds().get(0), legacy.getId()),
                history.passes().stream().map(Pass::getId).toList());
        assertNull(history.passes().get(2).getPaidCents());
        history.passes().get(0).setUsesLeft(0);
        assertEquals(20, root.passes.myPasses(ana).usesLeft());
    }

    @Test
    void membersCanListPurchaseFacilitiesWithoutStaffPermissions() throws Exception {
        long pool = addPool();
        assertFalse(root.authorization.has(Permission.LIST_FACILITIES));
        var choices = root.passes.listFacilities();
        assertEquals(Set.of(1L, pool), choices.stream().map(facility -> facility.getId()).collect(java.util.stream.Collectors.toSet()));
        assertTrue(work.forPasses().findAllOf(ana).isEmpty());
        choices.get(0).setName("Changed outside storage");
        assertFalse(root.passes.listFacilities().stream().anyMatch(facility -> facility.getName().equals("Changed outside storage")));
        root.session.logout();
        assertThrows(AccessDeniedException.class, () -> root.passes.listFacilities());
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1, 999})
    void invalidFacilityCannotBeQuotedOrPurchasedAndWritesNothing(long facilityId) {
        String code = facilityId <= 0 ? "pass.facility.required" : "pass.facility.notFound";
        assertRule(code, () -> root.passes.quote(ana, facilityId, TWO_TENS));
        assertRule(code, () -> root.passes.purchase(ana, facilityId, TWO_TENS, PassPaymentMethod.CARD, 1440, "bad-facility"));
        assertTrue(work.forPasses().findAllOf(ana).isEmpty());
        assertTrue(work.forPassPurchases().findByRequestToken(ana, "bad-facility").isEmpty());
    }

    @Test
    void selectedFacilityAppliesToEveryBundleWithoutChangingPricing() throws Exception {
        long pool = addPool();
        var mixed = new PassCart(List.of(new PassCart.Line(5, 1), new PassCart.Line(10, 1), new PassCart.Line(15, 1)));
        var quote = root.passes.quote(ana, pool, mixed);
        assertEquals(root.passes.quote(ana, 1L, mixed), quote);
        var bought = root.passes.purchase(ana, pool, mixed, PassPaymentMethod.CARD, quote.totalCents(), "pool");
        assertEquals(3, bought.passIds().size());
        assertTrue(work.forPasses().findAllOf(ana).stream().allMatch(pass -> pass.getFacilityId() == pool));
        assertEquals(30, work.forPasses().usesLeftOf(ana, pool));
        assertEquals(0, work.forPasses().usesLeftOf(ana, 1L));
    }

    @Test
    void facilityIsPartOfRetryIdentityEvenAfterEligibilityChanges() throws Exception {
        long pool = addPool();
        var original = root.passes.purchase(ana, pool, TWO_TENS, PassPaymentMethod.CARD, 1440, "same-facility");
        work.forMembers().deactivate(ana);
        assertRule("pass.request.conflict", () -> root.passes.purchase(ana, 1L, TWO_TENS, PassPaymentMethod.CARD, 1440, "same-facility"));
        assertEquals(original, root.passes.purchase(ana, pool, TWO_TENS, PassPaymentMethod.CARD, 1440, "same-facility"));
        assertEquals(2, work.forPasses().findAllOf(ana).size());
        assertEquals(20, work.forPasses().usesLeftOf(ana, pool));
        assertEquals(0, work.forPasses().usesLeftOf(ana, 1L));
    }

    @Test
    void historyIncludesFacilityNamesAndSeparateBalancesEvenForInactiveMembers() throws Exception {
        long pool = addPool();
        root.passes.purchase(ana,1L,TWO_TENS,PassPaymentMethod.CARD,1440,"gym-history");
        var bought = root.passes.purchase(ana,pool,cart(5,1),PassPaymentMethod.CARD,500,"pool-history");
        Pass pass = work.forPasses().findById(bought.passIds().get(0)).orElseThrow();
        pass.spendUse(); work.forPasses().update(pass);
        work.forMembers().deactivate(ana);
        var history = root.passes.myPasses(ana);
        assertEquals(24,history.usesLeft());
        assertEquals(20,history.usesLeftAt(1));
        assertEquals(4,history.usesLeftAt(pool));
        assertEquals(0,history.usesLeftAt(999));
        assertEquals("Gym",history.facilityNames().get(1L));
        assertEquals("Pool",history.facilityNames().get(pool));
        assertThrows(UnsupportedOperationException.class,() -> history.facilityNames().put(pool,"Changed"));
    }

    private long addPool() {
        var facility = new ips103.app.domain.entity.Facility();
        facility.setName("Pool");
        return work.forFacilities().add(facility).getId();
    }

    private void signIn(long memberId, Role role) {
        root.session.login(Principal.fromMember(new User(memberId, 1, 0, "member", role), memberId));
    }

    private static Member member(String nif, String name) {
        return new Member(0,0,0,0,nif,name,"Lopez",name+"@example.com","Street 1","",true, MemberCategory.STANDARD, false);
    }

    private static PassCart cart(int uses, int quantity) {
        return new PassCart(List.of(new PassCart.Line(uses, quantity)));
    }

    private static void assertRule(String code, org.junit.jupiter.api.function.Executable action) {
        var error = assertThrows(BusinessException.class, action);
        assertTrue(error.validation().orElseThrow().errors().stream().anyMatch(rule -> rule.code().equals(code)), error.getMessage());
    }
}
