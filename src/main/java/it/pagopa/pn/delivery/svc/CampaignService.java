package it.pagopa.pn.delivery.svc;

import it.pagopa.pn.delivery.models.internal.campaign.CampaignInt;
import it.pagopa.pn.delivery.pnclient.campaign.PnCampaignClientImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CampaignService {

    private final PnCampaignClientImpl campaignClient;

    public CampaignInt getCampaign(String campaignId, String senderId, Boolean strongly) {
        return campaignClient.getCampaign(campaignId, senderId,strongly);
    }
}