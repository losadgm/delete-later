package ips103.app.presentation.swing.pass;

import ips103.app.presentation.utils.i18n.Messages;
import java.util.List;
import java.util.UUID;
import ips103.app.domain.value.PassCart;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.domain.value.PassQuote;
import ips103.app.service.pass.PassService.PurchaseResult;

/** Draft and submission state. All mutations occur on the Swing event thread. */
public final class PassesViewModel {
    final int[] quantities = new int[3];
    long facilityId;
    List<FacilityChoice> facilities = List.of();
    boolean loadingFacilities;
    boolean facilitiesLoaded;
    java.util.function.Supplier<String> facilityError = () -> "";
    PassPaymentMethod method;
    PassQuote quote;
    long revision;
    boolean quoting;
    boolean buying;
    boolean loadingHistory;
    boolean blocked;
    java.util.function.Supplier<String> error = () -> "";
    java.util.function.Supplier<String> historyError = () -> "";
    PurchaseResult success;
    FacilityChoice successFacility;
    Request pending;

    public PassCart cart() {
        return new PassCart(List.of(new PassCart.Line(5, quantities[0]), new PassCart.Line(10, quantities[1]),
                new PassCart.Line(15, quantities[2])));
    }
    public boolean canBuy() {
        return !blocked && !buying && (pending != null || (!loadingFacilities && selectedFacility() != null
                && !quoting && quote != null && method != null && cart().validate().isValid()));
    }
    boolean editable() { return !blocked && !buying && pending == null; }
    FacilityChoice selectedFacility() {
        return facilities.stream().filter(facility -> facility.id() == facilityId).findFirst().orElse(null);
    }
    Request submission() {
        if (pending == null) pending = new Request(facilityId, cart(), method, quote.totalCents(), UUID.randomUUID().toString());
        return pending;
    }
    void resetAfterSuccess(PurchaseResult result) {
        successFacility = selectedFacility();
        success = result;
        java.util.Arrays.fill(quantities, 0);
        method = null;
        quote = null;
        quoting = false;
        pending = null;
        error = () -> "";
        revision++;
    }
    void revoke() {
        blocked = true;
        facilityId = 0;
        facilities = List.of();
        loadingFacilities = false;
        facilityError = () -> "";
        buying = quoting = loadingHistory = false;
        quote = null;
        success = null;
        successFacility = null;
        pending = null;
        java.util.Arrays.fill(quantities, 0);
        method = null;
        error = () -> Messages.text("passes.sessionChanged");
        historyError = () -> "";
        revision++;
    }
    record Request(long facilityId, PassCart cart, PassPaymentMethod method, int totalCents, String token) { }

    record FacilityChoice(long id, String storedName) {
        @Override public String toString() {
            return ips103.app.presentation.utils.i18n.FacilityNames.of(storedName);
        }
    }
}
