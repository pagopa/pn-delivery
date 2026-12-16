package it.pagopa.pn.delivery.middleware;

import it.pagopa.pn.api.dto.events.NotificationViewDelegateInfo;
import it.pagopa.pn.api.dto.events.NotificationViewActorInfo;
import it.pagopa.pn.delivery.middleware.notificationviewedproducer.NotificationViewedEventStrategy;
import it.pagopa.pn.delivery.models.internal.notification.CommunicationType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class NotificationViewedEventDispatcherTest {

    @Mock
    private NotificationViewedEventStrategy sqsStrategy;

    @Mock
    private NotificationViewedEventStrategy eventBridgeStrategy;

    private NotificationViewedEventDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = new NotificationViewedEventDispatcher(sqsStrategy, eventBridgeStrategy);
    }

    @Test
    void legalCommunicationType_routesToSqsStrategy() {
        String iun = "IUN-TEST-001";
        Instant when = Instant.now();
        int recipientIndex = 0;
        NotificationViewDelegateInfo delegateInfo = NotificationViewDelegateInfo.builder()
                .internalId("delegate-id").build();
        String sourceChannel = "WEB";
        String sourceChannelDetails = "some-detail";

        NotificationViewActorInfo actorInfo = NotificationViewActorInfo.builder()
                .cxId("delegate-id").cxType("PG").uid("operator").build();
        dispatcher.sendNotificationViewed(iun, when, recipientIndex, delegateInfo, sourceChannel, sourceChannelDetails, CommunicationType.LEGAL, actorInfo);

        verify(sqsStrategy).sendNotificationViewed(iun, when, recipientIndex, delegateInfo, sourceChannel, sourceChannelDetails, actorInfo);
        verifyNoInteractions(eventBridgeStrategy);
    }

    @Test
    void informalCommunicationType_routesToEventBridgeStrategy() {
        String iun = "IUN-TEST-002";
        Instant when = Instant.now();
        int recipientIndex = 1;
        NotificationViewDelegateInfo delegateInfo = null;
        String sourceChannel = "APP_IO";
        String sourceChannelDetails = "some-detail";

        NotificationViewActorInfo actorInfo = NotificationViewActorInfo.builder()
                .cxId("recipient").cxType("PF").uid("user").build();
        dispatcher.sendNotificationViewed(iun, when, recipientIndex, delegateInfo, sourceChannel, sourceChannelDetails, CommunicationType.INFORMAL, actorInfo);

        verify(eventBridgeStrategy).sendNotificationViewed(iun, when, recipientIndex, delegateInfo, sourceChannel, sourceChannelDetails, actorInfo);
        verifyNoInteractions(sqsStrategy);
    }
}