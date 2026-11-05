package org.openelisglobal.test.event.listener;

import org.openelisglobal.common.log.LogEvent;
import org.openelisglobal.test.event.TestCreatedEvent;
import org.openelisglobal.test.service.middleware.TestMiddlewareSyncService;
import org.openelisglobal.test.valueholder.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class TestMiddlewareSyncEventListener {

    @Autowired
    private TestMiddlewareSyncService testMiddlewareSyncService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Order(3)
    public void handleTestCreatedEvent(TestCreatedEvent event) {
        try {
            Test test = event.getTest();
            boolean isUpdate = event.isUpdate();

            String operation = isUpdate ? "UPDATE" : "CREATE";
            LogEvent.logInfo(this.getClass().getSimpleName(), "handleTestCreatedEvent", "Syncing test to middleware: "
                    + test.getDescription() + " (operation=" + operation + ", guid=" + test.getGuid() + ")");

            testMiddlewareSyncService.syncTestToMiddleware(test, isUpdate);

        } catch (Exception e) {
            LogEvent.logError(this.getClass().getSimpleName(), "handleTestCreatedEvent",
                    "Error processing TestCreatedEvent for middleware sync: " + e.getMessage());
            LogEvent.logError(this.getClass().getSimpleName(), "handleTestCreatedEvent",
                    "Full stack trace: " + e.toString());
        }
    }
}
