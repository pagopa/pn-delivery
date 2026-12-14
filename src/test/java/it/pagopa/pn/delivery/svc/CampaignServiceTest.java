package it.pagopa.pn.delivery.svc;

import it.pagopa.pn.commons.utils.qr.models.RecipientTypeInt;
import it.pagopa.pn.delivery.exception.PnCampaignNotFoundException;
import it.pagopa.pn.delivery.models.internal.campaign.*;
import it.pagopa.pn.delivery.pnclient.campaign.PnCampaignClientImpl;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CampaignServiceTest {

    private static final String SENDER_ID = "5b994d4a-0fa8-47ac-9c7b-354f1d44a1ce";
    private static final OffsetDateTime FIXED_START_DATE = OffsetDateTime.parse("2026-02-01T00:00:00Z");

    private PnCampaignClientImpl campaignClient;
    private CampaignService campaignService;

    @BeforeEach
    void setup() {
        campaignClient = mock(PnCampaignClientImpl.class);
        campaignService = new CampaignService(campaignClient);
    }

    @Test
    void getCampaign_success() {
        CampaignInt campaign = validCampaign("c1");
        when(campaignClient.getCampaign("c1", SENDER_ID, false)).thenReturn(campaign);

        CampaignInt result = campaignService.getCampaign("c1", SENDER_ID, false);

        Assertions.assertSame(campaign, result);
        Assertions.assertEquals("c1", result.getCampaignId());
        Assertions.assertEquals("title-c1", result.getTitle());
        Assertions.assertEquals(CampaignStatus.IN_PROGRESS, result.getStatus());
        Assertions.assertEquals(1, result.getWorkflow().size());
        Assertions.assertEquals(ChannelType.IO, result.getWorkflow().get(0).getChannel());
    }

    @Test
    void getCampaign_notFound() {
        when(campaignClient.getCampaign("missing", SENDER_ID, false))
                .thenThrow(new PnCampaignNotFoundException("Campaign not found"));

        // Act & Assert
        Assertions.assertThrows(PnCampaignNotFoundException.class,
                () -> campaignService.getCampaign("missing", SENDER_ID, false));
    }

    private CampaignInt validCampaign(String campaignId) {
        return CampaignInt.builder()
                .campaignId(campaignId)
                .senderId(SENDER_ID)
                .title("title-" + campaignId)
                .descriptionScope("description-" + campaignId)
                .status(CampaignStatus.IN_PROGRESS)
                .startDate(FIXED_START_DATE)
                .endDate(FIXED_START_DATE.plusDays(30))
                .senderContact("contact@example.com")
                .serviceId("service-" + campaignId)
                .sensitiveContent(false)
                .stopOnViewed(false)
                .workflow(List.of(
                        WorkFlowEntity.builder()
                                .channel(ChannelType.IO)
                                .recipientType(Set.of(RecipientTypeInt.PF))
                                .timeout(Duration.ofHours(24))
                                .desiredFeedback(Set.of(DesiredFeedbackType.READ))
                                .includeAttachment(false)
                                .build()
                ))
                .build();
    }
}
