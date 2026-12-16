package it.pagopa.pn.delivery.svc;

import it.pagopa.pn.api.dto.events.NotificationViewActorInfo;
import it.pagopa.pn.api.dto.events.NotificationViewDelegateInfo;
import it.pagopa.pn.commons.configs.MVPParameterConsumer;
import it.pagopa.pn.commons.exceptions.PnHttpResponseException;
import it.pagopa.pn.commons.exceptions.PnInternalException;
import it.pagopa.pn.delivery.PnDeliveryConfigs;
import it.pagopa.pn.delivery.exception.PnBadRequestException;
import it.pagopa.pn.delivery.exception.PnNotFoundException;
import it.pagopa.pn.delivery.generated.openapi.msclient.F24.v1.model.F24Response;
import it.pagopa.pn.delivery.generated.openapi.msclient.deliverypush.v1.model.NotificationProcessCostResponse;
import it.pagopa.pn.delivery.generated.openapi.msclient.mandate.v1.model.InternalMandateDto;
import it.pagopa.pn.delivery.generated.openapi.msclient.safestorage.v1.model.FileCreationResponse;
import it.pagopa.pn.delivery.generated.openapi.msclient.safestorage.v1.model.FileDownloadInfo;
import it.pagopa.pn.delivery.generated.openapi.msclient.safestorage.v1.model.FileDownloadResponse;
import it.pagopa.pn.delivery.generated.openapi.server.v1.dto.*;
import it.pagopa.pn.delivery.middleware.NotificationDao;
import it.pagopa.pn.delivery.middleware.NotificationViewedEventDispatcher;
import it.pagopa.pn.delivery.models.InternalAuthHeader;
import it.pagopa.pn.delivery.models.InternalNotification;
import it.pagopa.pn.delivery.models.internal.notification.*;
import it.pagopa.pn.delivery.models.internal.notification.F24Payment;
import it.pagopa.pn.delivery.models.internal.notification.PagoPaPayment;
import it.pagopa.pn.delivery.pnclient.deliverypush.PnDeliveryPushClientImpl;
import it.pagopa.pn.delivery.pnclient.mandate.PnMandateClientImpl;
import it.pagopa.pn.delivery.pnclient.pnf24.PnF24ClientImpl;
import it.pagopa.pn.delivery.pnclient.safestorage.PnSafeStorageClientImpl;
import it.pagopa.pn.delivery.svc.authorization.AuthorizationOutcome;
import it.pagopa.pn.delivery.svc.authorization.CheckAuthComponent;
import it.pagopa.pn.delivery.svc.authorization.ReadAccessAuth;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.*;

import static it.pagopa.pn.delivery.exception.PnDeliveryExceptionCodes.ERROR_CODE_DELIVERY_DOCUMENTNOTFOUND;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NotificationAttachmentServiceTest {

    public static final String X_PAGOPA_PN_CX_ID = "PF-123-abcd-123";
    public static final String X_PAGOPA_PN_UID = "123-abcd-123";
    public static final String PAGOPA = "PAGOPA";

    public static final String IUN = "iun";

    private NotificationAttachmentService attachmentService;
    private NotificationDao notificationDao;
    private PnSafeStorageClientImpl pnSafeStorageClient;
    private PnMandateClientImpl pnMandateClient;
    private PnF24ClientImpl pnF24Client;
    private PnDeliveryPushClientImpl pnDeliveryPushClient;
    private CheckAuthComponent checkAuthComponent;
    private NotificationViewedEventDispatcher notificationViewedEventDispatcher;
    private MVPParameterConsumer mvpParameterConsumer;
    private PnDeliveryConfigs cfg;

    @BeforeEach
    public void setup() {
        notificationDao = Mockito.mock(NotificationDao.class);
        pnSafeStorageClient = Mockito.mock(PnSafeStorageClientImpl.class);
        pnF24Client = Mockito.mock(PnF24ClientImpl.class);
        pnDeliveryPushClient = Mockito.mock(PnDeliveryPushClientImpl.class);
        pnMandateClient = Mockito.mock(PnMandateClientImpl.class);
        checkAuthComponent = Mockito.mock(CheckAuthComponent.class);
        notificationViewedEventDispatcher = Mockito.mock(NotificationViewedEventDispatcher.class);
        mvpParameterConsumer = Mockito.mock(MVPParameterConsumer.class);
        cfg = Mockito.mock(PnDeliveryConfigs.class);
        attachmentService = new NotificationAttachmentService(pnSafeStorageClient, pnF24Client, pnDeliveryPushClient, notificationDao,
                checkAuthComponent, notificationViewedEventDispatcher, mvpParameterConsumer, cfg);
    }

    @Test
    void preloadDocuments() {
        // Given
        List<PreLoadRequest> list = new ArrayList<>();
        PreLoadRequest request = new PreLoadRequest();
        request.setContentType("application/pdf");
        request.setPreloadIdx("1");
        request.setSha256("the_sha256_base64_encoded");
        list.add(request);

        PreLoadRequest f24MetaRequest = PreLoadRequest.builder()
                .contentType("application/json")
                .preloadIdx("2")
                .sha256("metadata-f24-sha256")
                .build();
        list.add(f24MetaRequest);

        FileCreationResponse response = new FileCreationResponse();
        response.setUploadMethod(FileCreationResponse.UploadMethodEnum.POST);
        response.setSecret("secret");
        response.setKey("filekey");
        response.setUploadUrl("https://url123");

        when(pnSafeStorageClient.createFile(any(), anyString())).thenReturn(response);

        // When
        List<PreLoadResponse> result = attachmentService.preloadDocuments(list);

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
    }

    @Test
    void informalPreloadDocuments() {
        // Given
        List<InformalPreLoadRequest> list = new ArrayList<>();
        InformalPreLoadRequest request = new InformalPreLoadRequest();
        request.setContentType("application/pdf");
        request.setPreloadIdx("1");
        request.setSha256("the_sha256_base64_encoded");
        list.add(request);

        InformalPreLoadRequest f24MetaRequest = InformalPreLoadRequest.builder()
                .contentType("application/json")
                .preloadIdx("2")
                .sha256("metadata-f24-sha256")
                .build();
        list.add(f24MetaRequest);

        FileCreationResponse response = new FileCreationResponse();
        response.setUploadMethod(FileCreationResponse.UploadMethodEnum.POST);
        response.setSecret("secret");
        response.setKey("filekey");
        response.setUploadUrl("https://url123");

        when(pnSafeStorageClient.createFile(any(), anyString())).thenReturn(response);

        // When
        List<InformalPreLoadResponse> result = attachmentService.informalPreloadDocuments(list);

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
    }

    @Test
    void downloadAttachmentWithRedirectByIunAndRecIdxAttachName() {
        // Given
        String cxType = "PA";
        String cxId = "paId";
        int recipientidx = 0;
        String attachmentName = PAGOPA;

        Optional<InternalNotification> optNotification =
                Optional.of(buildNotification(IUN, X_PAGOPA_PN_CX_ID));

        NotificationRecipient recipient =
                NotificationRecipient.builder().taxId(X_PAGOPA_PN_CX_ID).build();

        AuthorizationOutcome authorizationOutcome = AuthorizationOutcome.ok(recipient, 0);


        when(notificationDao.getNotificationByIun(anyString(), anyBoolean())).thenReturn(optNotification);
        when(pnSafeStorageClient.getFile(anyString(), anyBoolean(), anyBoolean()))
                .thenReturn(buildFileDownloadResponse());
        when(checkAuthComponent.canAccess(any(ReadAccessAuth.class),
                any(InternalNotification.class))).thenReturn(authorizationOutcome);

        // When
        NotificationAttachmentDownloadMetadataResponse result =
                attachmentService.downloadAttachmentWithRedirect(IUN, new InternalAuthHeader(cxType, cxId, X_PAGOPA_PN_UID, null), null, recipientidx,
                        attachmentName, null, false);

        // Then
        assertNotNull(result);
        assertEquals(IUN + "__" + attachmentName + ".pdf", result.getFilename());
        assertNotNull(result.getUrl());

        verify(notificationViewedEventDispatcher, times(0))
                .sendNotificationViewed(anyString(), any(Instant.class), anyInt(), any(NotificationViewDelegateInfo.class), anyString(), anyString(), any(CommunicationType.class), any(NotificationViewActorInfo.class));
    }

    @Test
    void downloadAttachmentWithRedirectByIunAndRecIdxAttachName2() {
        // Given
        String cxType = "PA";
        String cxId = "paId";
        int recipientidx = 0;

        Optional<InternalNotification> optNotification =
                Optional.of(buildNotification(IUN, X_PAGOPA_PN_CX_ID));

        NotificationRecipient recipient =
                NotificationRecipient.builder().taxId(X_PAGOPA_PN_CX_ID).build();

        AuthorizationOutcome authorizationOutcome = AuthorizationOutcome.ok(recipient, 0);


        when(notificationDao.getNotificationByIun(anyString(), anyBoolean())).thenReturn(optNotification);
        when(pnSafeStorageClient.getFile(anyString(), anyBoolean(), anyBoolean()))
                .thenReturn(buildFileDownloadResponse());
        when(checkAuthComponent.canAccess(any(ReadAccessAuth.class),
                any(InternalNotification.class))).thenReturn(authorizationOutcome);

        InternalAuthHeader internalAuthHeader = new InternalAuthHeader(cxType, cxId, X_PAGOPA_PN_UID, null);
        assertThrows(PnNotFoundException.class, () ->
                attachmentService.downloadAttachmentWithRedirectWithFileKey(IUN, internalAuthHeader, null, recipientidx,
                        PAGOPA, 1, false));

    }

    @Test
    void downloadAttachmentWithRedirectByIunAndRecIdxAttachNameRecIdxNotFound() {
        // Given
        String cxType = "PA";
        String cxId = "paId";
        int recipientidx = 10;
        String attachmentName = PAGOPA;
        InternalAuthHeader internalAuthHeader = new InternalAuthHeader(cxType, cxId, X_PAGOPA_PN_UID, null);

        Optional<InternalNotification> optNotification =
                Optional.of(buildNotification(IUN, X_PAGOPA_PN_CX_ID + "-bad", attachmentName));

        AuthorizationOutcome authorizationOutcome = AuthorizationOutcome.fail();

        when(notificationDao.getNotificationByIun(anyString(), anyBoolean())).thenReturn(optNotification);
        when(pnSafeStorageClient.getFile(anyString(), anyBoolean(), anyBoolean()))
                .thenReturn(buildFileDownloadResponse());
        when(checkAuthComponent.canAccess(any(ReadAccessAuth.class),
                any(InternalNotification.class))).thenReturn(authorizationOutcome);

        // When
        assertThrows(PnNotFoundException.class,
                () -> attachmentService.downloadAttachmentWithRedirect(IUN, internalAuthHeader, null,
                        recipientidx, attachmentName, null, false));

        verify(notificationViewedEventDispatcher, times(0))
                .sendNotificationViewed(anyString(), any(Instant.class), anyInt(), any(NotificationViewDelegateInfo.class), anyString(), anyString(), any(CommunicationType.class), any(NotificationViewActorInfo.class));

    }

    @Test
    void downloadAttachmentWithRedirectByIunAndRecIdxAttachNameNotificationNotFound() {
        // Given
        String cxType = "PA";
        String cxId = "paId";
        int recipientidx = 0;

        InternalAuthHeader internalAuthHeader = new InternalAuthHeader(cxType, cxId, X_PAGOPA_PN_UID, null);

        Optional<InternalNotification> optNotification = Optional.empty();

        when(notificationDao.getNotificationByIun(anyString(), anyBoolean())).thenReturn(optNotification);
        when(pnSafeStorageClient.getFile(anyString(), anyBoolean(), anyBoolean()))
                .thenReturn(buildFileDownloadResponse());

        // When
        assertThrows(PnNotFoundException.class,
                () -> attachmentService.downloadAttachmentWithRedirect(IUN, internalAuthHeader, null,
                        recipientidx, PAGOPA, null, false));

        verify(notificationViewedEventDispatcher, times(0))
                .sendNotificationViewed(anyString(), any(Instant.class), anyInt(), any(NotificationViewDelegateInfo.class), anyString(), anyString(), any(CommunicationType.class), any(NotificationViewActorInfo.class));

    }

    @Test
    void downloadAttachmentWithRedirectByIunAndRecIdxAttachNameFileNotFound() {
        // Given
        String cxType = "PA";
        String cxId = "paId";
        int recipientidx = 0;
        InternalAuthHeader internalAuthHeader = new InternalAuthHeader(cxType, cxId, X_PAGOPA_PN_UID, null);

        Optional<InternalNotification> optNotification =
                Optional.of(buildNotification(IUN, X_PAGOPA_PN_CX_ID));

        NotificationRecipient recipient =
                NotificationRecipient.builder().taxId(X_PAGOPA_PN_CX_ID).build();

        AuthorizationOutcome authorizationOutcome = AuthorizationOutcome.ok(recipient, 0);


        when(notificationDao.getNotificationByIun(anyString(), anyBoolean())).thenReturn(optNotification);
        when(checkAuthComponent.canAccess(any(ReadAccessAuth.class),
                any(InternalNotification.class))).thenReturn(authorizationOutcome);
        when(pnSafeStorageClient.getFile(anyString(), anyBoolean(), anyBoolean()))
                .thenThrow(new PnHttpResponseException("test", HttpStatus.NOT_FOUND.value()));

        // Then
        assertThrows(PnBadRequestException.class,
                () -> attachmentService.downloadAttachmentWithRedirect(IUN, internalAuthHeader, null,
                        recipientidx, PAGOPA, null, false));

        verify(notificationViewedEventDispatcher, times(0))
                .sendNotificationViewed(anyString(), any(Instant.class), anyInt(), any(NotificationViewDelegateInfo.class), anyString(), anyString(), any(CommunicationType.class), any(NotificationViewActorInfo.class));

    }

    @Test
    void downloadDocumentWithRedirectByIunAndDocIndex() {
        // Given
        String cxType = "PF";
        int docidx = 0;

        Optional<InternalNotification> optNotification =
                Optional.of(buildNotification(IUN, X_PAGOPA_PN_CX_ID));

        NotificationRecipient recipient =
                NotificationRecipient.builder().taxId(X_PAGOPA_PN_CX_ID).build();

        AuthorizationOutcome authorizationOutcome = AuthorizationOutcome.ok(recipient, 0);


        when(notificationDao.getNotificationByIun(anyString(), anyBoolean())).thenReturn(optNotification);
        when(pnSafeStorageClient.getFile(anyString(), anyBoolean(), anyBoolean()))
                .thenReturn(buildFileDownloadResponse());
        when(checkAuthComponent.canAccess(any(ReadAccessAuth.class),
                any(InternalNotification.class))).thenReturn(authorizationOutcome);

        // When
        NotificationAttachmentDownloadMetadataResponse result =
                attachmentService.downloadDocumentWithRedirect(IUN, new InternalAuthHeader(cxType, X_PAGOPA_PN_CX_ID, X_PAGOPA_PN_UID, null), null, docidx, true);

        // Then
        assertNotNull(result);
        assertEquals(IUN + "__" + optNotification.get().getDocuments().getFirst().getTitle() + ".pdf",
                result.getFilename());
        assertNotNull(result.getUrl());

        verify(notificationViewedEventDispatcher, times(1))
                .sendNotificationViewed(eq("iun"), any(Instant.class), eq(0), isNull(), isNull(), isNull(), any(CommunicationType.class),
                        eq(NotificationViewActorInfo.builder().cxId(X_PAGOPA_PN_CX_ID).cxType(cxType).uid(X_PAGOPA_PN_UID).build()));
    }

    @Test
    void downloadDocumentWithRedirectByIunAndDocIndexInternal() {
        // Given
        String cxType = "PF";
        int docidx = 0;


        Optional<InternalNotification> optNotification =
                Optional.of(buildNotification(IUN, X_PAGOPA_PN_CX_ID));

        NotificationRecipient recipient =
                NotificationRecipient.builder().taxId(X_PAGOPA_PN_CX_ID).build();

        AuthorizationOutcome authorizationOutcome = AuthorizationOutcome.ok(recipient, 0);


        when(notificationDao.getNotificationByIun(anyString(), anyBoolean())).thenReturn(optNotification);
        when(pnSafeStorageClient.getFile(anyString(), anyBoolean(), anyBoolean()))
                .thenReturn(buildFileDownloadResponse());
        when(checkAuthComponent.canAccess(any(ReadAccessAuth.class),
                any(InternalNotification.class))).thenReturn(authorizationOutcome);

        // When
        NotificationAttachmentDownloadMetadataResponse result =
                attachmentService.downloadDocumentWithRedirect(IUN, new InternalAuthHeader(cxType, X_PAGOPA_PN_CX_ID, X_PAGOPA_PN_UID, null), null, docidx, false);

        // Then
        assertNotNull(result);
        assertEquals(IUN + "__" + optNotification.get().getDocuments().getFirst().getTitle() + ".pdf",
                result.getFilename());
        assertNotNull(result.getUrl());

        verify(notificationViewedEventDispatcher, times(0))
                .sendNotificationViewed(anyString(), any(Instant.class), anyInt(), any(NotificationViewDelegateInfo.class), anyString(), anyString(), any(CommunicationType.class), any(NotificationViewActorInfo.class));
    }

    @Test
    void downloadDocumentWithRedirect_WithNumberOfPagesAsTag() {
        // Given
        String cxType = "PF";
        int docidx = 0;


        Optional<InternalNotification> optNotification =
                Optional.of(buildNotification(IUN, X_PAGOPA_PN_CX_ID));

        NotificationRecipient recipient =
                NotificationRecipient.builder().taxId(X_PAGOPA_PN_CX_ID).build();

        AuthorizationOutcome authorizationOutcome = AuthorizationOutcome.ok(recipient, 0);


        String tagKey = "document_number_of_pages";
        when(cfg.getDocumentNumberOfPagesTagKey()).thenReturn(tagKey);
        when(pnSafeStorageClient.getFile(anyString(), anyBoolean(), anyBoolean()))
                .thenReturn(buildFileDownloadResponse(Map.of(tagKey, List.of("5"))));
        when(notificationDao.getNotificationByIun(anyString(), anyBoolean())).thenReturn(optNotification);
        when(checkAuthComponent.canAccess(any(ReadAccessAuth.class),
                any(InternalNotification.class))).thenReturn(authorizationOutcome);

        // When
        NotificationAttachmentDownloadMetadataResponse result =
                attachmentService.downloadDocumentWithRedirect(IUN, new InternalAuthHeader(cxType, X_PAGOPA_PN_CX_ID, X_PAGOPA_PN_UID, null), null, docidx, false);

        // Then
        assertNotNull(result);
        assertEquals(IUN + "__" + optNotification.get().getDocuments().getFirst().getTitle() + ".pdf",
                result.getFilename());
        assertNotNull(result.getUrl());
        assertEquals(5, result.getNumberOfPages());

        verify(notificationViewedEventDispatcher, times(0))
                .sendNotificationViewed(anyString(), any(Instant.class), anyInt(), any(NotificationViewDelegateInfo.class), anyString(), anyString(), any(CommunicationType.class), any(NotificationViewActorInfo.class));
    }

    @Test
    void downloadDocumentWithRedirect_WithInvalidNumberOfPagesValue() {
        // Given
        String cxType = "PF";
        int docidx = 0;


        Optional<InternalNotification> optNotification =
                Optional.of(buildNotification(IUN, X_PAGOPA_PN_CX_ID));

        NotificationRecipient recipient =
                NotificationRecipient.builder().taxId(X_PAGOPA_PN_CX_ID).build();

        AuthorizationOutcome authorizationOutcome = AuthorizationOutcome.ok(recipient, 0);


        String tagKey = "document_number_of_pages";
        when(cfg.getDocumentNumberOfPagesTagKey()).thenReturn(tagKey);
        when(pnSafeStorageClient.getFile(anyString(), anyBoolean(), anyBoolean()))
                .thenReturn(buildFileDownloadResponse(Map.of(tagKey, List.of("invalidFormat"))));
        when(notificationDao.getNotificationByIun(anyString(), anyBoolean())).thenReturn(optNotification);
        when(checkAuthComponent.canAccess(any(ReadAccessAuth.class),
                any(InternalNotification.class))).thenReturn(authorizationOutcome);

        // When
        NotificationAttachmentDownloadMetadataResponse result =
                attachmentService.downloadDocumentWithRedirect(IUN, new InternalAuthHeader(cxType, X_PAGOPA_PN_CX_ID, X_PAGOPA_PN_UID, null), null, docidx, false);

        // Then
        assertNotNull(result);
        assertEquals(IUN + "__" + optNotification.get().getDocuments().getFirst().getTitle() + ".pdf",
                result.getFilename());
        assertNotNull(result.getUrl());
        assertNull(result.getNumberOfPages());

        verify(notificationViewedEventDispatcher, times(0))
                .sendNotificationViewed(anyString(), any(Instant.class), anyInt(), any(NotificationViewDelegateInfo.class), anyString(), anyString(), any(CommunicationType.class), any(NotificationViewActorInfo.class));
    }

    @Test
    void downloadAttachmentWithRedirectByIunRecUidAttachNameMandateId() {
        // Given
        String cxType = "PF";
        String xPagopaPnCxId = X_PAGOPA_PN_CX_ID;
        String attachmentName = PAGOPA;

        Optional<InternalNotification> optNotification =
                Optional.of(buildNotification(IUN, xPagopaPnCxId));

        NotificationRecipient recipient = NotificationRecipient.builder().taxId(xPagopaPnCxId).build();

        AuthorizationOutcome authorizationOutcome = AuthorizationOutcome.ok(recipient, 0);


        when(notificationDao.getNotificationByIun(anyString(), anyBoolean())).thenReturn(optNotification);
        when(pnSafeStorageClient.getFile(anyString(), anyBoolean(), anyBoolean()))
                .thenReturn(buildFileDownloadResponse());
        when(checkAuthComponent.canAccess(any(ReadAccessAuth.class),
                any(InternalNotification.class))).thenReturn(authorizationOutcome);

        // When
        NotificationAttachmentDownloadMetadataResponse result =
                attachmentService.downloadAttachmentWithRedirect(IUN, new InternalAuthHeader(cxType, xPagopaPnCxId, X_PAGOPA_PN_UID, null), null,
                        null, attachmentName, null, true);

        // Then
        assertNotNull(result);
        assertEquals(IUN + "__" + attachmentName + ".pdf", result.getFilename());
        assertNotNull(result.getUrl());

        verify(notificationViewedEventDispatcher, times(1))
                .sendNotificationViewed(eq("iun"), any(Instant.class), eq(0), isNull(), isNull(), isNull(), any(CommunicationType.class),
                        eq(NotificationViewActorInfo.builder().cxId(xPagopaPnCxId).cxType(cxType).uid(X_PAGOPA_PN_UID).build()));
    }

    @Test
    void downloadAttachmentWithRedirectByIunRecUidAttachNameMandateIdWithMandate() {
        // Given
        String cxType = "PF";
        String xPagopaPnCxId = X_PAGOPA_PN_CX_ID;
        String internalIdDelegator = "PF-bcd-123-bcd-123";
        String mandateId = "123-abcd-123456";
        String attachmentName = PAGOPA;

        Optional<InternalNotification> optNotification =
                Optional.of(buildNotification(IUN, internalIdDelegator));

        NotificationRecipient recipient =
                NotificationRecipient.builder().taxId(internalIdDelegator).build();

        AuthorizationOutcome authorizationOutcome = AuthorizationOutcome.ok(recipient, 0);


        InternalMandateDto internalMandateDto = new InternalMandateDto();
        internalMandateDto.setMandateId(mandateId);
        internalMandateDto.setDelegate(xPagopaPnCxId);
        internalMandateDto.setDelegator(internalIdDelegator);

        when(notificationDao.getNotificationByIun(anyString(), anyBoolean())).thenReturn(optNotification);
        when(pnSafeStorageClient.getFile(anyString(), anyBoolean(), anyBoolean()))
                .thenReturn(buildFileDownloadResponse());
        when(pnMandateClient.listMandatesByDelegate(anyString(), anyString(), any(), any()))
                .thenReturn(List.of(internalMandateDto));
        when(checkAuthComponent.canAccess(any(ReadAccessAuth.class),
                any(InternalNotification.class))).thenReturn(authorizationOutcome);


        // When
        NotificationAttachmentDownloadMetadataResponse result =
                attachmentService.downloadAttachmentWithRedirect(IUN, new InternalAuthHeader(cxType, xPagopaPnCxId, X_PAGOPA_PN_UID, null), mandateId,
                        null, attachmentName, null, true);

        // Then
        assertNotNull(result);
        assertEquals(IUN + "__" + attachmentName + ".pdf", result.getFilename());
        assertNotNull(result.getUrl());

        verify(notificationViewedEventDispatcher, times(1))
                .sendNotificationViewed(eq("iun"), any(Instant.class), eq(0), any(NotificationViewDelegateInfo.class), isNull(), isNull(), any(CommunicationType.class),
                        eq(NotificationViewActorInfo.builder().cxId(xPagopaPnCxId).cxType(cxType).uid(X_PAGOPA_PN_UID).build()));
    }

    @Test
    void downloadAttachmentWithRedirectByIunRecUidAttachNameMandateIdWithMandateNotFound() {
        // Given
        String cxType = "PF";
        String internalIdDelegator = "PF-bcd-123-bcd-123";
        String mandateId = "123-abcd-123456";
        InternalAuthHeader internalAuthHeader = new InternalAuthHeader(cxType, X_PAGOPA_PN_CX_ID, X_PAGOPA_PN_UID, null);

        Optional<InternalNotification> optNotification =
                Optional.of(buildNotification(IUN, internalIdDelegator));

        AuthorizationOutcome authorizationOutcome = AuthorizationOutcome.fail();


        when(notificationDao.getNotificationByIun(anyString(), anyBoolean())).thenReturn(optNotification);
        when(pnSafeStorageClient.getFile(anyString(), anyBoolean(), anyBoolean()))
                .thenReturn(buildFileDownloadResponse());
        when(pnMandateClient.listMandatesByDelegate(anyString(), anyString(), any(), any()))
                .thenReturn(List.of());
        when(checkAuthComponent.canAccess(any(ReadAccessAuth.class),
                any(InternalNotification.class))).thenReturn(authorizationOutcome);


        // When
        assertThrows(PnNotFoundException.class,
                () -> attachmentService.downloadAttachmentWithRedirect(
                        IUN,
                        internalAuthHeader,
                        mandateId,
                        null,
                        PAGOPA,
                        null,
                        false)
        );

        verify(notificationViewedEventDispatcher, times(0))
                .sendNotificationViewed(anyString(), any(Instant.class), anyInt(), any(NotificationViewDelegateInfo.class), anyString(), anyString(), any(CommunicationType.class), any(NotificationViewActorInfo.class));

    }

    @Test
    void computeFileInfoBadRequestExc() {
        // Given
        InternalNotification notification = buildNotification(IUN, X_PAGOPA_PN_CX_ID);
        NotificationAttachmentService.FileDownloadIdentify fileDownloadIdentify =
                NotificationAttachmentService.FileDownloadIdentify.create(0, 0, PAGOPA, null);

        PnHttpResponseException exception = new PnHttpResponseException("error", 404);

        when(attachmentService.getFile("filekey")).thenThrow(exception);

        Executable todo = () -> attachmentService.computeFileInfo(fileDownloadIdentify, notification);

        Assertions.assertThrows(PnBadRequestException.class, todo);
    }

    @Test
    void computeFileInfoInternalExcNoPayment() {
        // Given
        InternalNotification notification = buildNotification(IUN, X_PAGOPA_PN_CX_ID);
        notification.setRecipients(Collections.singletonList(NotificationRecipient.builder().build()));
        NotificationAttachmentService.FileDownloadIdentify fileDownloadIdentify =
                NotificationAttachmentService.FileDownloadIdentify.create(null, 0, PAGOPA, null);

        Executable todo = () -> attachmentService.computeFileInfo(fileDownloadIdentify, notification);

        Assertions.assertThrows(NullPointerException.class, todo);
    }

    @Test
    void computeFileInfoInternalExcNoPaymentIsMvp() {
        // Given
        InternalNotification notification = buildNotification(IUN, X_PAGOPA_PN_CX_ID);
        notification.setRecipients(Collections.singletonList(NotificationRecipient.builder().build()));
        NotificationAttachmentService.FileDownloadIdentify fileDownloadIdentify =
                NotificationAttachmentService.FileDownloadIdentify.create(null, 0, PAGOPA, null);
        when(mvpParameterConsumer.isMvp(any())).thenReturn(Boolean.TRUE);
        Executable todo = () -> attachmentService.computeFileInfo(fileDownloadIdentify, notification);


        Assertions.assertThrows(NullPointerException.class, todo);
    }


    @Test
    void computeFileInfoInternalExcInvalidAttachmentName() {
        // Given
        InternalNotification notification = buildNotification(IUN, X_PAGOPA_PN_CX_ID);
        NotificationAttachmentService.FileDownloadIdentify fileDownloadIdentify =
                NotificationAttachmentService.FileDownloadIdentify.create(null, 0, "WrongAttachmentName", null);

        Executable todo = () -> attachmentService.computeFileInfo(fileDownloadIdentify, notification);

        Assertions.assertThrows(PnNotFoundException.class, todo);
    }

    @Test
    void computeFileInfoInternalExcNoTotalCost() {
        // Given
        InternalNotification notification = buildNotification(IUN, X_PAGOPA_PN_CX_ID);
        notification.setVersion("2.3");
        NotificationAttachmentService.FileDownloadIdentify fileDownloadIdentify =
                NotificationAttachmentService.FileDownloadIdentify.create(null, 0, "F24", null);

        NotificationProcessCostResponse cost = new NotificationProcessCostResponse();
        cost.setPartialCost(200);
        cost.setRefinementDate(OffsetDateTime.parse("2023-09-25T10:00:00Z"));
        cost.setNotificationViewDate(OffsetDateTime.parse("2023-09-25T11:00:00Z"));
        when(pnDeliveryPushClient.getNotificationProcessCost(anyString(), anyInt(), any(), anyBoolean(), any(), any())).thenReturn(cost);

        Executable todo = () -> attachmentService.computeFileInfo(fileDownloadIdentify, notification);

        Assertions.assertThrows(PnInternalException.class, todo);
    }

    @Test
    void computeFileInfoDefaultContentType() {
        // Given
        InternalNotification notification = buildNotification(IUN, X_PAGOPA_PN_CX_ID);
        NotificationAttachmentService.FileDownloadIdentify fileDownloadIdentify =
                NotificationAttachmentService.FileDownloadIdentify.create(0, 0, PAGOPA, null);

        FileDownloadResponse response = new FileDownloadResponse().contentType("WrongContntType");

        when(attachmentService.getFile("filekey")).thenReturn(response);

        NotificationAttachmentService.FileInfos fileInfos =
                attachmentService.computeFileInfo(fileDownloadIdentify, notification);

        Assertions.assertEquals("iun__titolo.pdf", fileInfos.getFileName());
    }

    @Test
    void computeFileInfoDefaultContentType1() {
        // Given
        InternalNotification notification = buildNotification(IUN, X_PAGOPA_PN_CX_ID);
        NotificationAttachmentService.FileDownloadIdentify fileDownloadIdentify =
                NotificationAttachmentService.FileDownloadIdentify.create(null, 0, "F24", null);

        FileDownloadResponse response = new FileDownloadResponse().contentType("WrongContntType");

        when(attachmentService.getFile("filekey")).thenReturn(response);
        NotificationProcessCostResponse cost = new NotificationProcessCostResponse();
        cost.setPartialCost(200);
        cost.setRefinementDate(OffsetDateTime.parse("2023-09-25T10:00:00Z"));
        cost.setNotificationViewDate(OffsetDateTime.parse("2023-09-25T11:00:00Z"));
        when(pnDeliveryPushClient.getNotificationProcessCost(anyString(), anyInt(), any(), anyBoolean(), any(), any())).thenReturn(cost);

        F24Response f24Response = new F24Response();
        f24Response.setRetryAfter(BigDecimal.valueOf(0));
        f24Response.setUrl("url");
        f24Response.setContentType("application/pdf");
        f24Response.setContentLength(new BigDecimal(100));
        f24Response.setSha256("123");
        f24Response.setNumberOfPages(10);
        when(cfg.getF24CxId()).thenReturn("pn-delivery");
        when(cfg.getDocumentNumberOfPagesTagKey()).thenReturn("document_number_of_pages");
        when(pnF24Client.generatePDF(anyString(), anyString(), any(), anyInt())).thenReturn(f24Response);
        NotificationAttachmentService.FileInfos fileInfos =
                attachmentService.computeFileInfo(fileDownloadIdentify, notification);

        Assertions.assertEquals("url", fileInfos.getFileDownloadResponse().getDownload().getUrl());
        Assertions.assertEquals("123", fileInfos.getFileDownloadResponse().getChecksum());
        Assertions.assertEquals(new BigDecimal(100), fileInfos.getFileDownloadResponse().getContentLength());
        Assertions.assertEquals("application/pdf", fileInfos.getFileDownloadResponse().getContentType());
        Assertions.assertFalse(CollectionUtils.isEmpty(fileInfos.getFileDownloadResponse().getTags()));
        Assertions.assertEquals("10", fileInfos.getFileDownloadResponse().getTags().get("document_number_of_pages").getFirst());
    }

    @Test
    void computeFileInfoF24NoPaFee() {
        // Given
        InternalNotification notification = buildNotification(IUN, X_PAGOPA_PN_CX_ID);
        notification.setPaFee(null);
        NotificationAttachmentService.FileDownloadIdentify fileDownloadIdentify =
                NotificationAttachmentService.FileDownloadIdentify.create(null, 0, "F24", null);

        FileDownloadResponse response = new FileDownloadResponse().contentType("WrongContntType");

        when(attachmentService.getFile("filekey")).thenReturn(response);
        NotificationProcessCostResponse cost = new NotificationProcessCostResponse();
        cost.setPartialCost(200);
        cost.setRefinementDate(OffsetDateTime.parse("2023-09-25T10:00:00Z"));
        cost.setNotificationViewDate(OffsetDateTime.parse("2023-09-25T11:00:00Z"));
        when(pnDeliveryPushClient.getNotificationProcessCost(anyString(), anyInt(), any(), anyBoolean(), any(), any())).thenReturn(cost);

        F24Response f24Response = new F24Response();
        f24Response.setRetryAfter(BigDecimal.valueOf(0));
        f24Response.setUrl("url");
        f24Response.setNumberOfPages(10);
        f24Response.setContentType("application/pdf");
        f24Response.setContentLength(new BigDecimal(100));
        f24Response.setSha256("123");
        when(cfg.getF24CxId()).thenReturn("pn-delivery");
        when(cfg.getDocumentNumberOfPagesTagKey()).thenReturn("document_number_of_pages");
        when(pnF24Client.generatePDF(anyString(), anyString(), any(), anyInt())).thenReturn(f24Response);
        NotificationAttachmentService.FileInfos fileInfos =
                attachmentService.computeFileInfo(fileDownloadIdentify, notification);

        Assertions.assertEquals("url", fileInfos.getFileDownloadResponse().getDownload().getUrl());
        Assertions.assertEquals("123", fileInfos.getFileDownloadResponse().getChecksum());
        Assertions.assertEquals(new BigDecimal(100), fileInfos.getFileDownloadResponse().getContentLength());
        Assertions.assertEquals("application/pdf", fileInfos.getFileDownloadResponse().getContentType());
        Assertions.assertFalse(CollectionUtils.isEmpty(fileInfos.getFileDownloadResponse().getTags()));
        Assertions.assertEquals("10", fileInfos.getFileDownloadResponse().getTags().get("document_number_of_pages").getFirst());
    }

    @Test
    void computeFileInfoGetUrlNull() {
        // Given
        InternalNotification notification = buildNotification(IUN, X_PAGOPA_PN_CX_ID);
        NotificationAttachmentService.FileDownloadIdentify fileDownloadIdentify =
                NotificationAttachmentService.FileDownloadIdentify.create(null, 0, "F24", null);

        FileDownloadResponse response = new FileDownloadResponse().contentType("WrongContntType");

        when(attachmentService.getFile("filekey")).thenReturn(response);
        NotificationProcessCostResponse cost = new NotificationProcessCostResponse();
        cost.setPartialCost(200);
        cost.setRefinementDate(OffsetDateTime.parse("2023-09-25T10:00:00Z"));
        cost.setNotificationViewDate(OffsetDateTime.parse("2023-09-25T11:00:00Z"));
        when(pnDeliveryPushClient.getNotificationProcessCost(anyString(), anyInt(), any(), anyBoolean(), any(), any())).thenReturn(cost);

        F24Response f24Response = new F24Response();
        f24Response.setRetryAfter(BigDecimal.valueOf(1));

        when(cfg.getF24CxId()).thenReturn("pn-delivery");
        when(pnF24Client.generatePDF(anyString(), anyString(), any(), anyInt())).thenReturn(f24Response);
        NotificationAttachmentService.FileInfos fileInfos =
                attachmentService.computeFileInfo(fileDownloadIdentify, notification);

        Assertions.assertNull(fileInfos.getFileDownloadResponse().getDownload().getUrl());
        Assertions.assertEquals(BigDecimal.valueOf(1), fileInfos.getFileDownloadResponse().getDownload().getRetryAfter());
    }

    @Test
    void computeFileInfoF24Null() {
        // Given
        InternalNotification notification = buildNotification(IUN, X_PAGOPA_PN_CX_ID);
        NotificationAttachmentService.FileDownloadIdentify fileDownloadIdentify =
                NotificationAttachmentService.FileDownloadIdentify.create(null, 0, "F24", null);

        FileDownloadResponse response = new FileDownloadResponse().contentType("WrongContntType");

        when(attachmentService.getFile("filekey")).thenReturn(response);
        NotificationProcessCostResponse cost = new NotificationProcessCostResponse();
        cost.setPartialCost(200);
        cost.setRefinementDate(OffsetDateTime.parse("2023-09-25T10:00:00Z"));
        cost.setNotificationViewDate(OffsetDateTime.parse("2023-09-25T11:00:00Z"));
        when(pnDeliveryPushClient.getNotificationProcessCost(anyString(), anyInt(), any(), anyBoolean(), anyInt(), any())).thenReturn(cost);

        F24Response f24Response = new F24Response();
        f24Response.setRetryAfter(BigDecimal.valueOf(0));
        f24Response.setUrl("url");
        f24Response.setNumberOfPages(10);
        when(cfg.getF24CxId()).thenReturn("pn-delivery");
        when(pnF24Client.generatePDF(anyString(), anyString(), any(), anyInt())).thenReturn(f24Response);

        NotificationRecipient notificationRecipient = new NotificationRecipient();
        notificationRecipient.setTaxId(X_PAGOPA_PN_CX_ID);
        NotificationPaymentInfo notificationPaymentInfo = new NotificationPaymentInfo();
        notificationPaymentInfo.setF24(null);
        notificationRecipient.setPayment(List.of(notificationPaymentInfo));
        notification.setRecipients(List.of(notificationRecipient));


        Assertions.assertThrows(PnNotFoundException.class, () -> attachmentService.computeFileInfo(fileDownloadIdentify, notification));

    }

    @Test
    void computeFileInfoF24Null2() {
        // Given
        InternalNotification notification = buildNotification(IUN, X_PAGOPA_PN_CX_ID);
        NotificationAttachmentService.FileDownloadIdentify fileDownloadIdentify =
                NotificationAttachmentService.FileDownloadIdentify.create(null, 2, "F24", null);

        FileDownloadResponse response = new FileDownloadResponse().contentType("WrongContntType");

        when(attachmentService.getFile("filekey")).thenReturn(response);
        NotificationProcessCostResponse cost = new NotificationProcessCostResponse();
        cost.setPartialCost(200);
        cost.setRefinementDate(OffsetDateTime.parse("2023-09-25T10:00:00Z"));
        cost.setNotificationViewDate(OffsetDateTime.parse("2023-09-25T11:00:00Z"));
        when(pnDeliveryPushClient.getNotificationProcessCost(anyString(), anyInt(), any(), anyBoolean(), anyInt(), any())).thenReturn(cost);

        F24Response f24Response = new F24Response();
        f24Response.setRetryAfter(BigDecimal.valueOf(0));
        f24Response.setUrl("url");
        f24Response.setNumberOfPages(10);
        when(cfg.getF24CxId()).thenReturn("pn-delivery");
        when(pnF24Client.generatePDF(anyString(), anyString(), any(), anyInt())).thenReturn(f24Response);

        NotificationRecipient notificationRecipient = new NotificationRecipient();
        notificationRecipient.setTaxId(X_PAGOPA_PN_CX_ID);
        NotificationPaymentInfo notificationPaymentInfo = new NotificationPaymentInfo();
        notificationPaymentInfo.setF24(null);
        notificationRecipient.setPayment(List.of(notificationPaymentInfo));
        notification.setRecipients(List.of(notificationRecipient));


        Assertions.assertThrows(PnInternalException.class, () -> attachmentService.computeFileInfo(fileDownloadIdentify, notification));

    }

    @Test
    void computeFileInfoDocumentIndexOutOfRange() {
        InternalNotification notification = buildNotification("iun", "taxid");
        NotificationAttachmentService.FileDownloadIdentify identify = NotificationAttachmentService.FileDownloadIdentify.create(1, 0, null, null);

        PnNotFoundException ex = assertThrows(PnNotFoundException.class,
                () -> attachmentService.computeFileInfo(identify, notification));

        assertEquals(ERROR_CODE_DELIVERY_DOCUMENTNOTFOUND, ex.getProblem().getErrors().getFirst().getCode());
    }

    @Test
    void computeFileInfoNegativeDocumentIndex() {
        InternalNotification notification = buildNotification("iun", "taxid");
        NotificationAttachmentService.FileDownloadIdentify identify = NotificationAttachmentService.FileDownloadIdentify.create(-1, 0, null, null);

        assertThrows(PnNotFoundException.class,
                () -> attachmentService.computeFileInfo(identify, notification));
    }

    @Test
    void computeFileInfoNullDocuments() {
        InternalNotification notification = buildNotification("iun", "taxid");
        notification.setDocuments(null);
        NotificationAttachmentService.FileDownloadIdentify identify = NotificationAttachmentService.FileDownloadIdentify.create(0, 0, null, null);

        assertThrows(PnNotFoundException.class,
                () -> attachmentService.computeFileInfo(identify, notification));
    }

    private InternalNotification buildNotification(String iun, String taxid) {
        return buildNotification(iun, taxid, PAGOPA);
    }

    private FileDownloadResponse buildFileDownloadResponse(Map<String, List<String>> documentTags) {
        FileDownloadResponse fileDownloadResponse = new FileDownloadResponse();
        fileDownloadResponse.setChecksum("checksum");
        fileDownloadResponse.setContentType("application/pdf");
        fileDownloadResponse.setDocumentType("PN_NOTIFICATION_ATTACHMENTS");
        fileDownloadResponse.setDocumentStatus("PRELOAD");
        fileDownloadResponse.setKey("filekey");
        fileDownloadResponse.setVersionId("v1");
        FileDownloadInfo fileDownloadInfo = new FileDownloadInfo();
        fileDownloadInfo.setUrl("https://url123");
        fileDownloadInfo.setRetryAfter(BigDecimal.valueOf(0));
        fileDownloadResponse.setDownload(fileDownloadInfo);
        fileDownloadResponse.setContentLength(BigDecimal.valueOf(0));
        fileDownloadResponse.setTags(documentTags);
        return fileDownloadResponse;
    }

    private FileDownloadResponse buildFileDownloadResponse() {
        return buildFileDownloadResponse(null);
    }

    private InternalNotification buildNotification(String iun, String taxid, String channel) {

        InternalNotification notification = new InternalNotification();
        notification.setPaFee(0);
        notification.setIun(iun);
        notification.setNotificationFeePolicy(NotificationFeePolicy.DELIVERY_MODE);
        NotificationRecipient notificationRecipient = new NotificationRecipient();
        notificationRecipient.setTaxId(taxid);
        NotificationPaymentInfo notificationPaymentInfo = new NotificationPaymentInfo();
        PagoPaPayment pagoPaPayment = new PagoPaPayment();
        F24Payment f24Payment = new F24Payment();

        it.pagopa.pn.delivery.models.internal.notification.NotificationAttachmentBodyRef notificationAttachmentBodyRef = new it.pagopa.pn.delivery.models.internal.notification.NotificationAttachmentBodyRef();

        notificationAttachmentBodyRef.setKey("filekey");
        pagoPaPayment.setAttachment(new it.pagopa.pn.delivery.models.internal.notification.MetadataAttachment());
        pagoPaPayment.getAttachment().setRef(notificationAttachmentBodyRef);

        f24Payment.setTitle("title");
        f24Payment.setMetadataAttachment(new MetadataAttachment());
        f24Payment.setApplyCost(false);

        if (channel.equals(PAGOPA)) {
            notificationPaymentInfo.setPagoPa(pagoPaPayment);
            notificationPaymentInfo.setF24(f24Payment);
        }

        notificationRecipient.setPayment(List.of(notificationPaymentInfo, NotificationPaymentInfo.builder()
                        .pagoPa( PagoPaPayment.builder()
                                .noticeCode("noticeCode")
                                .creditorTaxId("creditoTaxId")
                                .applyCost(false)
                                .build()
                        )
                .build()));
        notification.addRecipientsItem(notificationRecipient);

        it.pagopa.pn.delivery.models.internal.notification.NotificationDocument documentItem = new it.pagopa.pn.delivery.models.internal.notification.NotificationDocument();
        it.pagopa.pn.delivery.models.internal.notification.NotificationAttachmentBodyRef notificationAttachmentBodyRef1 =
                new it.pagopa.pn.delivery.models.internal.notification.NotificationAttachmentBodyRef();
        notificationAttachmentBodyRef1.setKey("filekey");
        documentItem.setRef(notificationAttachmentBodyRef1);
        documentItem.setTitle("titolo");
        notification.addDocumentsItem(documentItem);
        notification.setRecipientIds(List.of(taxid));
        notification.setCommunicationType(CommunicationType.LEGAL);
        return notification;
    }
}
