package it.pagopa.pn.delivery.config;

import it.pagopa.pn.delivery.PnDeliveryConfigs;
import it.pagopa.pn.delivery.generated.openapi.msclient.F24.v1.api.F24ControllerApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.campaign.api.CampaignsApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.datavault.v1.ApiClient;
import it.pagopa.pn.delivery.generated.openapi.msclient.datavault.v1.api.MessagesApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.datavault.v1.api.NotificationsApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.datavault.v1.api.RecipientsApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.deliverypush.v1.api.NotificationProcessCostApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.deliverypush.v1.api.TimelineAndStatusApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.externalregistries.v1.api.InfoPaApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.externalregistries.v1.api.InternalOnlyApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.externalregistries.v1.api.PaymentInfoApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.externalregistries.v1.api.RootSenderIdApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.mandate.v1.api.MandatePrivateServiceApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.mandate.v1.api.MandatePrivateServiceV2Api;
import it.pagopa.pn.delivery.generated.openapi.msclient.nationalregistries.v1.api.AgenziaEntrateApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.notificationcostservice.v1.api.NotificationCostRecipientApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.safestorage.v1.api.FileDownloadApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.safestorage.v1.api.FileUploadApi;
import it.pagopa.pn.delivery.generated.openapi.msclient.timelineservice.v1.api.TimelineControllerApi;
import it.pagopa.pn.delivery.springbootcfg.RestTemplateFactoryActivation;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.client.RestTemplate;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class MsClientConfig {

    @Configuration
    static class BaseClients {

        @Bean
        @Primary
        MessagesApi messagesApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            ApiClient newApiClient = new ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getDataVaultBaseUrl());
            return new MessagesApi(newApiClient);
        }

        @Bean
        @Primary
        RecipientsApi recipientsApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            ApiClient newApiClient = new ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getDataVaultBaseUrl());
            return new RecipientsApi(newApiClient);
        }

        @Bean
        @Primary
        NotificationsApi notificationsApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            ApiClient newApiClient = new ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getDataVaultBaseUrl());
            return new NotificationsApi(newApiClient);
        }

        @Bean
        @Primary
        TimelineAndStatusApi timelineAndStatusApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.deliverypush.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.deliverypush.v1.ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getDeliveryPushBaseUrl());
            return new TimelineAndStatusApi(newApiClient);
        }

        @Bean
        @Primary
        NotificationProcessCostApi notificationProcessCostApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.deliverypush.v1.ApiClient processCostApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.deliverypush.v1.ApiClient(restTemplate);
            processCostApiClient.setBasePath(cfg.getDeliveryPushBaseUrl());
            return new NotificationProcessCostApi(processCostApiClient);
        }

        @Bean
        @Primary
        CampaignsApi campaignsApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.campaign.ApiClient campaignApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.campaign.ApiClient(restTemplate);
            campaignApiClient.setBasePath(cfg.getCampaignBaseUrl());
            return new CampaignsApi(campaignApiClient);
        }

        @Bean
        @Primary
        PaymentInfoApi paymentInfoApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.externalregistries.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.externalregistries.v1.ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getExternalRegistriesBaseUrl());
            return new PaymentInfoApi(newApiClient);
        }

        @Bean
        @Primary
        InternalOnlyApi internalOnlyApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.externalregistries.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.externalregistries.v1.ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getExternalRegistriesBaseUrl());
            return new InternalOnlyApi(newApiClient);
        }

        @Bean
        @Primary
        RootSenderIdApi rootSenderIdApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.externalregistries.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.externalregistries.v1.ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getExternalRegistriesBaseUrl());
            return new RootSenderIdApi(newApiClient);
        }

        @Bean
        @Primary
        InfoPaApi infoPaApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.externalregistries.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.externalregistries.v1.ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getExternalRegistriesBaseUrl());
            return new InfoPaApi(newApiClient);
        }

        @Bean
        @Primary
        MandatePrivateServiceApi mandatePrivateServiceApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.mandate.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.mandate.v1.ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getMandateBaseUrl());
            return new MandatePrivateServiceApi(newApiClient);
        }

        @Bean
        @Primary
        MandatePrivateServiceV2Api mandatePrivateServiceV2Api(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.mandate.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.mandate.v1.ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getMandateBaseUrl());
            return new MandatePrivateServiceV2Api(newApiClient);
        }

        @Bean
        @Primary
        F24ControllerApi f24ControllerApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.F24.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.F24.v1.ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getF24BaseUrl());
            return new F24ControllerApi(newApiClient);
        }

        @Bean
        @Primary
        FileDownloadApi fileDownloadApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.safestorage.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.safestorage.v1.ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getSafeStorageBaseUrl());
            return new FileDownloadApi(newApiClient);
        }

        @Bean
        @Primary
        FileUploadApi fileUploadApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.safestorage.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.safestorage.v1.ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getSafeStorageBaseUrl());
            return new FileUploadApi(newApiClient);
        }

        @Bean
        @Primary
        AgenziaEntrateApi agenziaEntrateApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.nationalregistries.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.nationalregistries.v1.ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getNationalRegistriesBaseUrl());
            return new AgenziaEntrateApi(newApiClient);
        }

        @Bean
        @Primary
        TimelineControllerApi timelineControllerApi (@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.timelineservice.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.timelineservice.v1.ApiClient(restTemplate);
            newApiClient.setBasePath(cfg.getTimelineServiceBaseUrl());
            return new it.pagopa.pn.delivery.generated.openapi.msclient.timelineservice.v1.api.TimelineControllerApi(newApiClient);
        }

        @Bean
        @Primary
        NotificationCostRecipientApi notificationCostRecipientApi(@Qualifier("withTracing") RestTemplate restTemplate, PnDeliveryConfigs cfg) {
            it.pagopa.pn.delivery.generated.openapi.msclient.notificationcostservice.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.notificationcostservice.v1.ApiClient( restTemplate );
            newApiClient.setBasePath( cfg.getNotificationCostServiceBaseUrl() );
            return new NotificationCostRecipientApi(newApiClient);
        }

        @Bean
        NotificationCostRecipientApi monitoringNotificationCostRecipientApi(
                @Value("${pn.commons.connection-timeout-millis}") int connectionTimeout,
                @Value("${pn.delivery.notification-cost-service.retry.max-attempts}") int customRetryMaxAttempts,
                @Value("${pn.delivery.notification-cost-service.read-timeout-millis}") int customReadTimeout,
                RestTemplateFactoryActivation restTemplateFactoryActivation,
                PnDeliveryConfigs cfg
        ) {
            RestTemplate restTemplate = restTemplateFactoryActivation.customizableRestTemplate(customRetryMaxAttempts, connectionTimeout, customReadTimeout);
            it.pagopa.pn.delivery.generated.openapi.msclient.notificationcostservice.v1.ApiClient newApiClient = new it.pagopa.pn.delivery.generated.openapi.msclient.notificationcostservice.v1.ApiClient( restTemplate );
            newApiClient.setBasePath( cfg.getNotificationCostServiceBaseUrl() );
            return new NotificationCostRecipientApi(newApiClient);
        }
    }
}
