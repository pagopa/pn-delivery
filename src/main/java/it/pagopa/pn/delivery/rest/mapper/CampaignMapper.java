package it.pagopa.pn.delivery.rest.mapper;

import it.pagopa.pn.commons.utils.qr.models.RecipientTypeInt;
import it.pagopa.pn.delivery.generated.openapi.msclient.campaign.model.Workflow;
import it.pagopa.pn.delivery.models.internal.campaign.CampaignInt;
import it.pagopa.pn.delivery.models.internal.campaign.ChannelType;
import it.pagopa.pn.delivery.models.internal.campaign.WorkFlowEntity;

import java.time.Duration;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.Objects;
import java.util.stream.Collectors;

public final class CampaignMapper {

    private CampaignMapper() {
    }

    public static CampaignInt toInternalCampaign(it.pagopa.pn.delivery.generated.openapi.msclient.campaign.model.Campaign campaign) {
        if (campaign == null) {
            return null;
        }

        return CampaignInt.builder()
                .campaignId(campaign.getCampaignId())
                .senderId(campaign.getSenderId().toString())
                .title(campaign.getTitle())
                .descriptionScope(campaign.getDescriptionScope())
                .startDate(campaign.getStartDate() != null ? campaign.getStartDate().atOffset(ZoneOffset.UTC) : null)
                .endDate(campaign.getEndDate() != null ? campaign.getEndDate().atOffset(ZoneOffset.UTC) : null)
                .status(campaign.getStatus() == null ? null : it.pagopa.pn.delivery.models.internal.campaign.CampaignStatus.valueOf(campaign.getStatus().name()))
                .senderContact(campaign.getSenderContact())
                .serviceId(campaign.getServiceId())
                .sensitiveContent(campaign.getSensitiveContent())
                .stopOnViewed(campaign.getStopOnViewed())
                .stopOnPaid(campaign.getStopOnPaid())
                .taxonomyCode(campaign.getTaxonomyCode())
                .serviceName(campaign.getServiceName())
                .workflow(campaign.getWorkflow() == null
                        ? Collections.emptyList()
                        : campaign.getWorkflow().stream()
                        .filter(Objects::nonNull)
                        .map(CampaignMapper::toInternalWorkflowEntity)
                        .toList())
                .build();
    }

    private static WorkFlowEntity toInternalWorkflowEntity(Workflow workflow) {
        assert workflow.getTimeout() != null;
        return WorkFlowEntity.builder()
                .channel(ChannelType.valueOf(workflow.getChannel().name()))
                .recipientType(workflow.getRecipientType().stream()
                .filter(Objects::nonNull)
                .map(type -> RecipientTypeInt.valueOf(type.name()))
                .collect(Collectors.toSet()))
                .timeout(Duration.parse(workflow.getTimeout()))
                .desiredFeedback(workflow.getDesiredFeedback().stream()
                .filter(Objects::nonNull)
                .map(df -> it.pagopa.pn.delivery.models.internal.campaign.DesiredFeedbackType.valueOf(df.name()))
                .collect(Collectors.toSet()))
                .includeAttachment(workflow.getIncludeAttachment())
                .build();
    }
}