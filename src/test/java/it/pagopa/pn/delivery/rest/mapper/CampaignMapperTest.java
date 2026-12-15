package it.pagopa.pn.delivery.rest.mapper;

import it.pagopa.pn.delivery.generated.openapi.msclient.campaign.model.Campaign;
import it.pagopa.pn.delivery.models.internal.campaign.CampaignInt;
import it.pagopa.pn.delivery.models.internal.campaign.CampaignStatusInt;
import it.pagopa.pn.delivery.models.internal.campaign.ChannelTypeInt;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

class CampaignMapperTest {

    private static final String CAMPAIGN_ID = "c1";
    private static final String SENDER_ID = "5b994d4a-0fa8-47ac-9c7b-354f1d44a1ce";
    private static final String TITLE = "Campaign Title";
    private static final String DESCRIPTION = "Campaign Description";

    @Test
    void toInternalCampaign_mapsEntityToInternalModel() {
        Instant start = Instant.parse("2026-01-10T10:15:30Z");
        Instant end = Instant.parse("2026-02-10T10:15:30Z");

        Campaign source = createCampaign(start, end);

        CampaignInt campaignInt = CampaignMapper.toInternalCampaign(source);

        Assertions.assertNotNull(campaignInt);
        Assertions.assertEquals(CAMPAIGN_ID, campaignInt.getCampaignId());
        Assertions.assertEquals(OffsetDateTime.parse("2026-01-10T10:15:30Z"), campaignInt.getStartDate());
        Assertions.assertEquals(OffsetDateTime.parse("2026-02-10T10:15:30Z"), campaignInt.getEndDate());
        Assertions.assertEquals(CampaignStatusInt.IN_PROGRESS, campaignInt.getStatus());
        Assertions.assertEquals(1, campaignInt.getWorkflow().size());
        Assertions.assertEquals(ChannelTypeInt.IO, campaignInt.getWorkflow().getFirst().getChannel());
    }

    @Test
    void toInternalCampaign_returnsNullWhenEntityIsNull() {
        Assertions.assertNull(CampaignMapper.toInternalCampaign(null));
    }

    private static Campaign createCampaign(
            Instant start,
            Instant end
    ) {
        return new Campaign()
                .campaignId(CAMPAIGN_ID)
                .senderId(java.util.UUID.fromString(SENDER_ID))
                .title(TITLE)
                .descriptionScope(DESCRIPTION)
                .status(it.pagopa.pn.delivery.generated.openapi.msclient.campaign.model.CampaignStatus.IN_PROGRESS)
                .startDate(start)
                .endDate(end)
                .senderContact("contact@example.com")
                .serviceId("service-1")
                .sensitiveContent(true)
                .stopOnViewed(false)
                .workflow(List.of(
                        new it.pagopa.pn.delivery.generated.openapi.msclient.campaign.model.Workflow()
                                .channel(it.pagopa.pn.delivery.generated.openapi.msclient.campaign.model.ChannelType.IO)
                                .recipientType(Set.of(
                                        it.pagopa.pn.delivery.generated.openapi.msclient.campaign.model.RecipientType.PF
                                ))
                                .timeout("PT24H")
                                .desiredFeedback(Set.of(
                                        it.pagopa.pn.delivery.generated.openapi.msclient.campaign.model.DesiredFeedbackType.READ
                                ))
                                .includeAttachment(true)
                ));
    }
}
