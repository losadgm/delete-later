package ips103.app.presentation.swing.personaldata;

import ips103.app.domain.value.PersonalDataRequestStatus;
import ips103.app.presentation.utils.i18n.Messages;

/**
 * The chips of a request over personal data, the same wherever it is listed.
 */
final class RequestChips {

    private RequestChips() {
    }

    /**
     * @param status where a request stands.
     * @return its chip: done holds, rejected cannot be, pending waits for the
     *         administrator.
     */
    static Cards.Chip status(PersonalDataRequestStatus status) {
        Cards.Tone tone = switch (status) {
            case DONE -> Cards.Tone.SUCCESS;
            case REJECTED -> Cards.Tone.ERROR;
            case PENDING -> Cards.Tone.WARNING;
        };
        return new Cards.Chip(tone, Messages.text("personaldata.request.status." + status.name()));
    }
}
