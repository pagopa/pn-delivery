package it.pagopa.pn.delivery.pnclient.campaign;

import it.pagopa.pn.commons.exceptions.PnHttpResponseException;
import it.pagopa.pn.commons.log.PnLogger;
import it.pagopa.pn.delivery.exception.PnCampaignNotFoundException;
import it.pagopa.pn.delivery.generated.openapi.msclient.campaign.api.CampaignsApi;
import it.pagopa.pn.delivery.models.internal.campaign.CampaignInt;
import it.pagopa.pn.delivery.rest.mapper.CampaignMapper;
import lombok.CustomLog;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.UUID;

@CustomLog
@Component
@RequiredArgsConstructor
public class PnCampaignClientImpl {
    private final CampaignsApi campaignsApi;

    public CampaignInt getCampaign(String campaignId, String senderId, Boolean strongly) {
        log.logInvokingExternalService(PnLogger.EXTERNAL_SERVICES.PN_CAMPAIGN, "getCampaign");
        try {
            return CampaignMapper.toInternalCampaign(
                    campaignsApi.getCampaign(campaignId, UUID.fromString(senderId), strongly)
            );
        } catch (Exception exception) {
            if (exception instanceof PnHttpResponseException pnHttpResponseException
                    && pnHttpResponseException.getStatusCode() == HttpStatus.NOT_FOUND.value()) {
                log.error("Campaign not found with campaignId={} for senderId={}", campaignId, senderId);
                throw new PnCampaignNotFoundException(
                        "Campaign with id '" + campaignId + "' not found for sender '" + senderId + "'");
            }
            throw exception;
        }
    }
}
