package ips103.app.presentation.swing.pass;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.BiConsumer;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.User;
import ips103.app.domain.validation.PassPricingPolicy;
import ips103.app.domain.value.*;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.pass.PassService;
import ips103.app.service.pass.QuoteChangedException;

class PassesPresentationTest {
    @Test void historyNamesAndSelectedBalanceStayFacilitySpecificAcrossSelectionAndLanguageChanges() throws Exception {
        edt(() -> {
            var previous = Messages.locale();
            try {
                Messages.setLocale(Locale.ENGLISH);
                var f = new Fixture();
                f.service.choices = List.of(choice(1, "Gym"), choice(22, "Swimming pool"));
                f.service.history = List.of(
                        new Pass(1,1,1,5,2,LocalDate.of(2026,11,1),null,null,1),
                        new Pass(2,1,1,10,7,LocalDate.of(2026,11,2),1L,900,22),
                        new Pass(3,1,1,5,0,LocalDate.of(2020,1,1),null,null,1));
                f.load();
                assertEquals(6, f.panel.historyModel.getColumnCount());
                assertEquals("Facility", f.panel.historyModel.getColumnName(5));
                assertEquals("Gym", f.panel.historyModel.getValueAt(0,5));
                assertEquals("Swimming pool", f.panel.historyModel.getValueAt(1,5));
                assertTrue(f.panel.balance.getText().contains("Total remaining uses (all facilities): 9"));
                assertTrue(f.panel.balance.getText().contains("Remaining uses for Gym: 2"));
                f.panel.facility.setSelectedIndex(2);
                assertTrue(f.panel.balance.getText().contains("Remaining uses for Swimming pool: 7"));
                Messages.setLocale(Locale.forLanguageTag("es")); f.panel.retranslate();
                assertEquals("Instalación", f.panel.historyModel.getColumnName(5));
                assertEquals("Piscina", f.panel.historyModel.getValueAt(1,5));
                assertTrue(f.panel.balance.getText().contains("Usos restantes para Piscina: 7"));
                assertTrue(f.tasks.jobs.isEmpty());
                f.panel.facility.setSelectedIndex(0);
                assertFalse(f.panel.balance.getText().contains("\n"), "unselected balance is explicitly an overall total");
                f.panel.showHistory(new PassService.PassHistory(List.of(),0,java.util.Map.of(1L,"Gym",22L,"Swimming pool")));
                f.panel.facility.setSelectedIndex(2);
                assertTrue(f.panel.balance.getText().contains("Piscina: 0"));
            } finally { Messages.setLocale(previous); }
        });
    }

    @Test void facilitySelectionIsRequiredBeforeQuotingAndFreeTextCannotReplaceIt() throws Exception {
        edt(() -> {
            var f = new Fixture();
            assertFalse(f.panel.facility.isEnabled());
            assertFalse(f.panel.reloadFacilities.isEnabled());
            assertTrue(f.panel.facilityStatus.getText().contains("Loading facilities"));
            f.tasks.all();
            assertNull(f.panel.facility.getSelectedItem());
            assertFalse(f.panel.facility.isEditable());
            f.panel.quantities.get(0).setValue(1);
            f.panel.payment.setSelectedItem(PassPaymentMethod.CARD);
            assertTrue(f.tasks.jobs.isEmpty());
            assertFalse(f.panel.buy.isEnabled());
            f.panel.facility.setSelectedItem("Invented facility");
            assertEquals(0, f.panel.model().facilityId);
            assertTrue(f.tasks.jobs.isEmpty());
            f.panel.facility.setSelectedIndex(1);
            assertFalse(f.panel.buy.isEnabled());
            f.tasks.all();
            assertTrue(f.panel.buy.isEnabled());
            assertTrue(f.panel.summary.getText().contains("Facility: Gym"));
            f.panel.facility.setSelectedIndex(0);
            assertNull(f.panel.model().quote);
            assertFalse(f.panel.buy.isEnabled());
        });
    }

    @Test void switchingFacilitiesDiscardsOldQuotesAndSubmitsTheNewSelection() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.service.choices = List.of(choice(1, "Gym"), choice(22, "Swimming pool"));
            f.load();
            f.panel.payment.setSelectedItem(PassPaymentMethod.CARD);
            f.panel.quantities.get(0).setValue(1); // gym quote is still running
            f.panel.facility.setSelectedIndex(2);
            f.panel.quantities.get(0).setValue(2);
            assertFalse(f.panel.buy.isEnabled());
            assertNull(f.panel.model().quote);
            f.tasks.complete(2); // latest pool quote
            assertEquals(800, f.panel.model().quote.totalCents());
            f.tasks.complete(0); // old gym quote must not replace it
            f.tasks.complete(0); // old pool quantity must not replace it either
            assertEquals(22, f.panel.model().facilityId);
            assertEquals(800, f.panel.model().quote.totalCents());
            assertTrue(f.panel.summary.getText().contains("Swimming pool"));
            f.panel.buy.doClick(0);
            assertFalse(f.panel.facility.isEnabled());
            assertFalse(f.panel.reloadFacilities.isEnabled());
            f.tasks.all();
            assertEquals(List.of(22L), f.service.purchaseFacilities);
            assertTrue(f.panel.status.getText().contains("Facility: Swimming pool"));
            f.panel.facility.setSelectedIndex(1);
            assertTrue(f.panel.status.getText().contains("Facility: Swimming pool"), "confirmation retains the purchased facility");
        });
    }

    @Test void failedAndEmptyFacilityLoadsCanBeRetriedWithoutLosingHistoryOrCart() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.service.failFacilities = true;
            f.panel.quantities.get(0).setValue(1);
            f.tasks.all();
            assertTrue(f.panel.facilityStatus.getText().contains("Unable to load facilities"));
            assertFalse(f.panel.facility.isEnabled());
            assertTrue(f.panel.reloadFacilities.isEnabled());
            assertFalse(f.panel.buy.isEnabled());
            assertTrue(f.panel.historyStatus.getText().contains("no passes"));
            f.service.failFacilities = false;
            f.service.noFacilities = true;
            f.panel.reloadFacilities.doClick(0); f.tasks.all();
            assertTrue(f.panel.facilityStatus.getText().contains("No facilities"));
            assertFalse(f.panel.facility.isEnabled());
            f.service.noFacilities = false;
            f.panel.reloadFacilities.doClick(0); f.tasks.all();
            assertTrue(f.panel.facility.isEnabled());
            assertEquals(1, f.panel.quantities.get(0).getValue());
            assertTrue(f.service.quoteFacilities.isEmpty());
            f.panel.facility.setSelectedIndex(1); f.tasks.all();
            assertNotNull(f.panel.model().quote);
        });
    }

    @Test void reloadingFacilitiesPreservesValidSelectionAndRequiresANewQuote() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.ready();
            f.panel.reloadFacilities.doClick(0);
            assertFalse(f.panel.buy.isEnabled());
            f.tasks.complete(0); // choices finish, then a new quote starts
            assertEquals(1, f.panel.model().facilityId);
            assertTrue(f.panel.model().quoting);
            assertFalse(f.panel.buy.isEnabled());
            f.tasks.all();
            assertTrue(f.panel.buy.isEnabled());
        });
    }

    @Test void facilityReloadInvalidatesQuotesAndClearsRemovedSelections() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.ready();
            f.service.choices = List.of(choice(22, "Swimming pool"));
            f.panel.reloadFacilities.doClick(0);
            assertFalse(f.panel.buy.isEnabled());
            assertNull(f.panel.model().quote);
            f.tasks.all();
            assertEquals(0, f.panel.model().facilityId);
            assertNull(f.panel.facility.getSelectedItem());
            f.panel.facility.setSelectedIndex(1); f.tasks.all();
            assertEquals(22, f.panel.model().facilityId);
            assertTrue(f.panel.buy.isEnabled());
        });
    }

    @Test void dropdownKeyboardSearchIgnoresAccentsAndLanguageChangesPreserveIdentity() throws Exception {
        edt(() -> {
            var previous = Messages.locale();
            try {
                Messages.setLocale(Locale.ENGLISH);
                var f = new Fixture();
                f.service.choices = List.of(choice(11, "Swimming pool"), choice(22, "Ágora"));
                f.tasks.all();
                assertTrue(f.panel.facility.selectWithKeyChar('a'));
                assertEquals(22, f.panel.model().facilityId);
                f.panel.facility.setSelectedIndex(1);
                f.panel.quantities.get(0).setValue(1); f.tasks.all();
                Messages.setLocale(Locale.forLanguageTag("es")); f.panel.retranslate();
                assertEquals(11, f.panel.model().facilityId);
                assertTrue(f.panel.facility.getSelectedItem().toString().contains("Piscina"));
                assertTrue(f.panel.summary.getText().contains("Instalación: Piscina"));
                assertTrue(f.tasks.jobs.isEmpty());
            } finally { Messages.setLocale(previous); }
        });
    }

    @Test void facilityLoadCannotRestoreChoicesAfterSessionChangesOrWindowCloses() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.session.logout();
            f.tasks.all();
            assertTrue(f.panel.model().facilities.isEmpty());
            assertFalse(f.panel.facility.isEnabled());
            var closed = new Fixture();
            closed.controller.close(); closed.tasks.all();
            assertTrue(closed.panel.model().facilities.isEmpty());
        });
    }

    private static ips103.app.domain.entity.Facility choice(long id, String name) {
        var facility = new ips103.app.domain.entity.Facility();
        facility.setId(id);
        facility.setName(name);
        return facility;
    }

    @Test void submitsQuotedFacilityAndKeepsItForUncertainRetries() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.service.facilityId = 22;
            f.ready();
            assertEquals(22, f.panel.model().facilityId);
            f.service.loseFirstResponse = true;
            f.panel.buy.doClick(0);
            f.tasks.all();
            assertNotNull(f.panel.model().pending);
            assertEquals(22, f.panel.model().pending.facilityId());
            assertFalse(f.panel.facility.isEnabled());
            assertFalse(f.panel.reloadFacilities.isEnabled());
            f.controller.facility(99);
            f.controller.loadFacilities();
            assertEquals(22, f.panel.model().facilityId);
            assertTrue(f.tasks.jobs.isEmpty());
            f.service.facilityId = 99; // Changed choices cannot alter a submitted retry.
            f.panel.buy.doClick(0);
            f.tasks.all();
            assertEquals(List.of(22L, 22L), f.service.purchaseFacilities);
            assertEquals(f.service.tokens.get(0), f.service.tokens.get(1));
            assertEquals(1, f.service.purchases);
            assertEquals(22, f.service.history.get(0).getFacilityId());
        });
    }

    @Test void quantitiesMapToMixedCartAndBuyRequiresCurrentQuoteAndPayment() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.load();
            assertFalse(f.panel.buy.isEnabled());
            assertTrue(f.panel.historyStatus.getText().contains("no passes"));
            f.panel.quantities.get(0).setValue(1);
            f.panel.quantities.get(1).setValue(2);
            assertEquals(new PassCart(List.of(new PassCart.Line(5,1),new PassCart.Line(10,2),new PassCart.Line(15,0))),f.panel.model().cart());
            f.panel.payment.setSelectedItem(PassPaymentMethod.CARD);
            assertFalse(f.panel.buy.isEnabled(), "no quote has completed yet");
            f.tasks.all();
            assertTrue(f.panel.buy.isEnabled());
            assertTrue(f.panel.summary.getText().contains("Bundles: 3"));
            assertTrue(f.panel.summary.getText().contains("Uses: 25"));
            assertTrue(f.panel.summary.getText().contains(PassTexts.money(1725)));
            f.panel.payment.setSelectedItem(null);
            assertFalse(f.panel.buy.isEnabled());
            f.panel.quantities.get(0).setValue(100);
            assertFalse(f.panel.buy.isEnabled());
            assertTrue(f.panel.status.getText().contains("100"));
        });
    }

    @Test void olderQuoteCannotReplaceNewerQuoteOrReenableEmptyCart() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.load();
            f.panel.quantities.get(0).setValue(1);
            f.panel.quantities.get(0).setValue(2);
            f.tasks.complete(1); // newer quote first
            assertEquals(800,f.panel.model().quote.totalCents());
            f.tasks.complete(0);
            assertEquals(800,f.panel.model().quote.totalCents());
            f.panel.quantities.get(0).setValue(3);
            f.panel.quantities.get(0).setValue(0);
            f.tasks.all();
            assertNull(f.panel.model().quote);
            assertFalse(f.panel.buy.isEnabled());
        });
    }

    @Test void successResetsCartShowsPaidTotalAndReloadsHistoryWithoutDuplicateClicks() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.ready();
            f.panel.buy.doClick(0);
            assertFalse(f.panel.buy.isEnabled());
            assertFalse(f.panel.quantities.get(0).isEnabled());
            f.controller.buy();
            assertEquals(1,f.tasks.jobs.size());
            f.tasks.all();
            assertEquals(1,f.service.purchases);
            assertEquals(0,f.panel.quantities.get(0).getValue());
            assertNull(f.panel.payment.getSelectedItem());
            assertFalse(f.panel.buy.isEnabled());
            assertTrue(f.panel.status.getText().contains("Purchase succeeded"));
            assertTrue(f.panel.status.getText().contains(PassTexts.money(500)));
            assertEquals(1,f.panel.historyModel.getRowCount());
            assertNull(f.panel.model().pending);
        });
    }

    @Test void reloadFailureKeepsSuccessAndOnlyOffersRefresh() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.ready();
            f.service.failHistory = true;
            f.panel.buy.doClick(0); f.tasks.all();
            assertTrue(f.panel.status.getText().contains("Purchase succeeded"));
            assertTrue(f.panel.historyStatus.getText().contains("purchase succeeded"));
            assertFalse(f.panel.buy.isEnabled());
            assertTrue(f.panel.refresh.isEnabled());
            f.service.failHistory = false;
            f.panel.refresh.doClick(0); f.tasks.all();
            assertEquals(1,f.service.purchases);
            assertEquals(1,f.panel.historyModel.getRowCount());
            assertTrue(f.panel.status.getText().contains("Purchase succeeded"));
            assertTrue(f.panel.historyStatus.getText().isEmpty());
        });
    }

    @Test void uncertainCompletionLocksPayloadAndRetriesSameTokenWithoutAnotherGrant() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.ready();
            f.service.loseFirstResponse = true;
            f.panel.buy.doClick(0); f.tasks.all();
            String token = f.panel.model().pending.token();
            assertEquals("Retry purchase",f.panel.buy.getText());
            assertTrue(f.panel.buy.isEnabled());
            assertFalse(f.panel.payment.isEnabled());
            f.controller.quantity(0, 3);
            assertEquals(1,f.panel.model().quantities[0]);
            f.panel.buy.doClick(0); f.tasks.all();
            assertEquals(List.of(token,token),f.service.tokens);
            assertEquals(1,f.service.purchases);
            assertTrue(f.panel.status.getText().contains("Purchase succeeded"));
            f.ready(); f.panel.buy.doClick(0); f.tasks.all();
            assertNotEquals(token,f.service.tokens.get(2));
        });
    }

    @Test void changedPriceIsDisplayedAndNeedsAnotherExplicitBuy() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.ready();
            f.service.eligibility = new PassEligibility(MemberCategory.CHILD,true);
            f.panel.buy.doClick(0); f.tasks.all();
            assertEquals(0,f.service.purchases);
            assertEquals(238,f.panel.model().quote.totalCents());
            assertTrue(f.panel.status.getText().contains("Review"));
            assertTrue(f.panel.buy.isEnabled());
            f.panel.buy.doClick(0); f.tasks.all();
            assertEquals(1,f.service.purchases);
            assertEquals(238,f.panel.model().success.totalCents());
        });
    }

    @Test void businessErrorPreservesDraftAndDoesNotCreateUncertainRetry() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.ready(); f.service.rejectPurchase = true;
            f.panel.buy.doClick(0); f.tasks.all();
            assertTrue(f.panel.status.getText().contains("Membership is inactive"));
            assertEquals(1,f.panel.model().quantities[0]);
            assertNull(f.panel.model().pending);
            assertTrue(f.panel.payment.isEnabled());
            assertEquals(0,f.service.purchases);
        });
    }

    @Test void sessionChangeRejectsQueuedPurchaseAndHidesPreviousMembersData() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.ready(); f.panel.buy.doClick(0);
            f.session.login(Principal.fromMember(new User(2,1,0,"other",User.Role.MEMBER),2));
            f.tasks.all();
            assertEquals(0,f.service.purchases);
            assertTrue(f.panel.model().blocked);
            assertNull(f.panel.model().quote);
            assertEquals(0,f.panel.historyModel.getRowCount());
            assertFalse(f.panel.buy.isEnabled());
            assertTrue(f.panel.status.getText().contains("signed-in user changed"));
        });
    }

    @Test void signedOutWindowDoesNotStartRequestsAndClosedWindowIgnoresCompletions() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.controller.close(); f.tasks.all();
            assertEquals(0,f.panel.historyModel.getRowCount());
            var session = new Session(); var panel = new PassesPanel(); var tasks = new QueueTasks();
            new PassesController(new FakeService(),session,panel,tasks);
            assertTrue(panel.model().blocked);
            assertTrue(tasks.jobs.isEmpty());
        });
    }

    @Test void oldHistoryResultCannotOverwritePostPurchaseHistory() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.ready();
            f.panel.refresh.doClick(0); // history response starts before purchase
            f.panel.buy.doClick(0);
            f.tasks.complete(1); // purchase finishes and starts fresh history
            f.tasks.complete(1); // fresh history finishes
            assertEquals(1,f.panel.historyModel.getRowCount());
            f.tasks.completeWithHistory(0,new PassService.PassHistory(List.of(),0,java.util.Map.of()));
            assertEquals(1,f.panel.historyModel.getRowCount());
        });
    }

    @Test void historyHasReadOnlyAvailableExhaustedUnknownAndZeroPriceRowsWithLocaleFormatting() throws Exception {
        edt(() -> {
            Locale original = Messages.locale();
            try {
                Messages.setLocale(Locale.ENGLISH);
                var table = new PassHistoryTableModel();
                var old = new Pass(1,1,1,5,0,LocalDate.of(2020,1,1), null, null, 1L);
                var free = new Pass(2,1,1,10,4,LocalDate.of(2026,11,22),1L,0, 1L);
                table.show(List.of(old,free),java.util.Map.of(1L,"Gym"));
                assertEquals("Not recorded",table.getValueAt(0,3));
                assertEquals("Used up",table.getValueAt(0,4));
                assertEquals(PassTexts.money(0),table.getValueAt(1,3));
                assertEquals("Available",table.getValueAt(1,4));
                assertFalse(table.isCellEditable(1,2));
                String english = table.getValueAt(1,0).toString();
                Messages.setLocale(Locale.forLanguageTag("es-ES")); table.retranslate();
                assertNotEquals(english,table.getValueAt(1,0));
                assertEquals(PassTexts.money(0),table.getValueAt(1,3));
            } finally { Messages.setLocale(original); }
        });
    }

    @Test void invalidTypedQuantityCannotSubmitThePreviouslyQuotedCart() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.ready();
            var editor = (javax.swing.JSpinner.DefaultEditor) f.panel.quantities.get(0).getEditor();
            editor.getTextField().setText("not a number");
            f.panel.buy.doClick(0);
            assertEquals(0,f.service.purchases);
            assertTrue(f.tasks.jobs.isEmpty());
            assertTrue(f.panel.status.getText().contains("whole quantity"));
        });
    }

    @Test void quoteFailureCanBeRetriedWithRefresh() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.load(); f.service.failQuote = true;
            f.panel.quantities.get(0).setValue(1); f.tasks.all();
            assertFalse(f.panel.buy.isEnabled());
            assertTrue(f.panel.status.getText().contains("Unable to load"));
            f.service.failQuote = false;
            f.panel.payment.setSelectedItem(PassPaymentMethod.CARD);
            f.panel.refresh.doClick(0); f.tasks.all();
            assertTrue(f.panel.buy.isEnabled());
        });
    }

    @Test void defaultSchedulerCallsServiceOffEventThreadAndUpdatesWidgetsOnEventThread() throws Exception {
        var enabled = new java.util.concurrent.CountDownLatch(1);
        var fixture = new Object[2];
        edt(() -> {
            var service = new FakeService();
            var panel = new PassesPanel();
            var session = new Session();
            session.login(Principal.fromMember(new User(1,1,0,"member",User.Role.MEMBER),1));
            panel.buy.addPropertyChangeListener("enabled", event -> {
                if (Boolean.TRUE.equals(event.getNewValue())) {
                    assertTrue(SwingUtilities.isEventDispatchThread());
                    enabled.countDown();
                }
            });
            final boolean[] selected = {false};
            panel.facility.addPropertyChangeListener("enabled", event -> {
                if (Boolean.TRUE.equals(event.getNewValue()) && !selected[0]) {
                    selected[0] = true;
                    SwingUtilities.invokeLater(() -> panel.facility.setSelectedIndex(1));
                }
            });
            new PassesController(service,session,panel);
            panel.quantities.get(0).setValue(1);
            panel.payment.setSelectedItem(PassPaymentMethod.CARD);
            fixture[0] = service; fixture[1] = panel;
        });
        assertTrue(enabled.await(5,java.util.concurrent.TimeUnit.SECONDS));
        edt(() -> {
            assertFalse(((FakeService)fixture[0]).quoteOnEdt);
            assertTrue(((PassesPanel)fixture[1]).buy.isEnabled());
        });
    }

    @Test void laysOutPurchaseControlsWithUsableWidths() throws Exception {
        edt(() -> {
            var f = new Fixture(); f.ready();
            f.panel.setSize(960,850); layout(f.panel);
            assertTrue(f.panel.buy.getWidth() > 100);
            assertTrue(f.panel.summary.getWidth() > 200);
            assertTrue(f.panel.facility.getWidth() > 200);
        });
    }

    @Test void languageChangeRetranslatesExistingSuccessAndReloadFailureWithoutNewRequests() throws Exception {
        edt(() -> {
            var original = Messages.locale();
            try {
                Messages.setLocale(Locale.ENGLISH);
                var f = new Fixture(); f.ready(); f.service.failHistory = true;
                f.panel.buy.doClick(0); f.tasks.all();
                assertTrue(f.panel.status.getText().contains("Purchase succeeded"));
                Messages.setLocale(Locale.forLanguageTag("es")); f.panel.retranslate();
                assertEquals("Comprar bonos",f.panel.buy.getText());
                assertTrue(f.panel.status.getText().contains("Compra realizada"));
                assertTrue(f.panel.historyStatus.getText().contains("La compra se realizó"));
                assertEquals("Fecha de compra",f.panel.historyModel.getColumnName(0));
                assertEquals(1,f.service.purchases);
                assertTrue(f.tasks.jobs.isEmpty());
            } finally { Messages.setLocale(original); }
        });
    }

    @Test void narrowingSpanishScreenKeepsAllCardsAndHistoryRefreshInsideViewport() throws Exception {
        edt(() -> {
            var original=Messages.locale();
            try {
                var f=new Fixture(); f.ready();
                f.panel.setSize(960,850); layout(f.panel);
                Messages.setLocale(Locale.forLanguageTag("es")); f.panel.retranslate();
                f.panel.setSize(780,720); layout(f.panel);
                for (var spinner:f.panel.quantities) {
                    var point=SwingUtilities.convertPoint(spinner,0,0,f.panel);
                    assertTrue(point.x+spinner.getWidth()<=f.panel.getWidth()-15,"A quantity card extends outside the viewport");
                }
                var point=SwingUtilities.convertPoint(f.panel.refresh,0,0,f.panel);
                assertTrue(point.x+f.panel.refresh.getWidth()<=f.panel.getWidth()-15,"History controls extend outside the viewport");
                var facilityPoint=SwingUtilities.convertPoint(f.panel.reloadFacilities,0,0,f.panel);
                assertTrue(facilityPoint.x+f.panel.reloadFacilities.getWidth()<=f.panel.getWidth()-15,"Facility controls extend outside the viewport");
                assertTrue(f.panel.facility.getWidth()>200, "Facility dropdown width: " + f.panel.facility.getWidth());
            } finally { Messages.setLocale(original); }
        });
    }

    private static void layout(java.awt.Container container) {
        container.doLayout();
        for (var child : container.getComponents()) if (child instanceof java.awt.Container nested) layout(nested);
    }
    private static void edt(Checked action) throws Exception {
        final Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> { try { action.run(); } catch (Throwable error) { failure[0] = error; } });
        if (failure[0] instanceof Error error) throw error;
        if (failure[0] instanceof Exception error) throw error;
    }
    private interface Checked { void run() throws Exception; }
    private static final class Fixture {
        final FakeService service = new FakeService();
        final Session session = new Session();
        final PassesPanel panel = new PassesPanel();
        final QueueTasks tasks = new QueueTasks();
        final PassesController controller;
        Fixture() {
            session.login(Principal.fromMember(new User(1,1,0,"member",User.Role.MEMBER),1));
            controller = new PassesController(service,session,panel,tasks);
        }
        void load() { tasks.all(); if (panel.facility.getSelectedIndex() <= 0 && panel.facility.getItemCount() > 1) panel.facility.setSelectedIndex(1); tasks.all(); }
        void ready() { load(); panel.quantities.get(0).setValue(1); panel.payment.setSelectedItem(PassPaymentMethod.CARD); tasks.all(); }
    }
    private static final class QueueTasks implements PassesController.Tasks {
        final List<Job<?>> jobs = new ArrayList<>();
        @Override public <T> void run(Callable<T> operation, BiConsumer<T,Exception> completion) { jobs.add(new Job<>(operation,completion)); }
        void complete(int index) { jobs.remove(index).complete(); }
        void all() { while (!jobs.isEmpty()) complete(0); }
        @SuppressWarnings("unchecked")
        void completeWithHistory(int index, PassService.PassHistory history) {
            ((Job<PassService.PassHistory>)jobs.remove(index)).completion.accept(history,null);
        }
    }
    private record Job<T>(Callable<T> operation, BiConsumer<T,Exception> completion) {
        void complete() {
            T value;
            try { value = operation.call(); } catch (Exception error) { completion.accept(null,error); return; }
            completion.accept(value,null);
        }
    }
    private static final class FakeService implements PassService {
        PassEligibility eligibility = new PassEligibility(MemberCategory.STANDARD,false);
        final List<String> tokens = new ArrayList<>();
        final List<Long> purchaseFacilities = new ArrayList<>();
        long facilityId = 1;
        PurchaseResult committed;
        List<Pass> history = List.of();
        int purchases;
        boolean failHistory, loseFirstResponse, rejectPurchase, failQuote, quoteOnEdt, failFacilities, noFacilities;
        List<ips103.app.domain.entity.Facility> choices;
        final List<Long> quoteFacilities = new ArrayList<>();
        @Override public List<ips103.app.domain.entity.Facility> listFacilities() {
            if (failFacilities) throw new IllegalStateException("facilities unavailable");
            if (noFacilities) return List.of();
            if (choices != null) return choices;
            var facility = new ips103.app.domain.entity.Facility();
            facility.setId(facilityId);
            facility.setName("Gym");
            return List.of(facility);
        }
        @Override public PassQuote quote(long member, long facilityId, PassCart cart) {
            quoteFacilities.add(facilityId);
            quoteOnEdt = SwingUtilities.isEventDispatchThread();
            if (failQuote) throw new IllegalStateException("quote unavailable");
            return new PassPricingPolicy().quote(cart,eligibility);
        }
        @Override public PurchaseResult purchase(long member, long facilityId, PassCart cart, PassPaymentMethod method, int expected, String token) throws BusinessException {
            tokens.add(token);
            purchaseFacilities.add(facilityId);
            if (rejectPurchase) throw new BusinessException("Membership is inactive");
            if (committed != null && tokens.size() > 1 && token.equals(tokens.get(tokens.size()-2))) return committed;
            var quote = quote(member,facilityId,cart);
            if (expected != quote.totalCents()) throw new QuoteChangedException(quote);
            purchases++;
            history = List.of(new Pass(purchases,1,member,5,5,LocalDate.of(2026,11,22),(long)purchases,expected, facilityId));
            committed = new PurchaseResult(purchases,expected,List.of((long)purchases),quote.totalUses());
            if (loseFirstResponse) { loseFirstResponse = false; throw new IllegalStateException("response lost after commit"); }
            return committed;
        }
        @Override public PassHistory myPasses(long member) {
            if (failHistory) throw new IllegalStateException("history unavailable");
            var names = new java.util.HashMap<Long,String>();
            names.put(facilityId,"Gym");
            if (choices != null) choices.forEach(facility -> names.put(facility.getId(),facility.getName()));
            return new PassHistory(history,history.stream().mapToInt(Pass::getUsesLeft).sum(),names);
        }
    }
}
