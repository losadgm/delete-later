package ips103.app.presentation.swing.requests.review;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.timeoff.TimeOffReviewService;

/** Loads all requests and refreshes their statuses after successful or stale decisions. */
public final class TimeOffReviewController {
    private static final Logger LOG = LoggerFactory.getLogger(TimeOffReviewController.class);
    private final TimeOffReviewService service;
    private final TimeOffReviewPanel panel;
    private final java.util.function.BiPredicate<LeaveRequest, List<LeaveRequest>> confirmGrant;

    /** Connects a headless-capable panel to the session-protected service. */
    public TimeOffReviewController(TimeOffReviewService service, TimeOffReviewPanel panel) {
        this(service, panel, panel::confirmGrant);
    }

    /** Allows the confirmation interaction to be exercised without opening a window. */
    TimeOffReviewController(TimeOffReviewService service, TimeOffReviewPanel panel,
            java.util.function.BiPredicate<LeaveRequest, List<LeaveRequest>> confirmGrant) {
        this.service = service;
        this.panel = panel;
        this.confirmGrant = confirmGrant;
        panel.setActions(request -> decide(request, true), request -> decide(request, false));
    }

    /** Opens the administrator feature from the application's navigation. */
    public static TimeOffReviewView open(ViewChain chain, CompositionRoot root) {
        var panel = new TimeOffReviewPanel();
        var controller = new TimeOffReviewController(root.timeOffReviews, panel);
        var view = new TimeOffReviewView(chain, panel, controller::refresh);
        controller.refresh();
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return view;
    }

    /** Reloads on window activation and after decisions; removes data if access was revoked. */
    public void refresh() {
        try {
            panel.setRequests(service.requests());
        } catch (BusinessException error) {
            if (error instanceof AccessDeniedException)
                panel.setRequests(List.of());
            panel.showError(error);
        } catch (UnexpectedException error) {
            LOG.error("Cannot load PTO requests", error);
            panel.showFailure("review.error.load");
        }
    }

    private void decide(LeaveRequest request, boolean grant) {
        try {
            if (grant) {
                var conflicts = service.previewGrant(request.getId(), request.getVersion());
                if (!conflicts.isEmpty() && !confirmGrant.test(request, conflicts)) {
                    refresh();
                    return;
                }
                service.grantRequest(request.getId(), request.getVersion(), conflicts);
            } else
                service.denyRequest(request.getId(), request.getVersion());
            refresh();
        } catch (BusinessException error) {
            refresh();
            panel.showError(error);
        } catch (UnexpectedException error) {
            LOG.error("Cannot save PTO decision for request {}", request.getId(), error);
            panel.showFailure("review.error.save");
        }
    }
}
