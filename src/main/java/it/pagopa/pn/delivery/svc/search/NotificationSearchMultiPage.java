package it.pagopa.pn.delivery.svc.search;


import it.pagopa.pn.commons.exceptions.PnInternalException;
import it.pagopa.pn.delivery.PnDeliveryConfigs;
import it.pagopa.pn.delivery.models.NotificationSearchRow;
import it.pagopa.pn.delivery.middleware.NotificationDao;
import it.pagopa.pn.delivery.middleware.notificationdao.EntityToDtoNotificationMetadataMapper;
import it.pagopa.pn.delivery.middleware.notificationdao.entities.NotificationMetadataEntity;
import it.pagopa.pn.delivery.models.InputSearchNotificationDto;
import it.pagopa.pn.delivery.models.NotificationSearchCommunicationType;
import it.pagopa.pn.delivery.models.PageSearchTrunk;
import it.pagopa.pn.delivery.models.ResultPaginationDto;
import it.pagopa.pn.delivery.pnclient.datavault.PnDataVaultClientImpl;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import static it.pagopa.pn.delivery.svc.search.SearchTimeout.isSearchTimeExpired;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static it.pagopa.pn.delivery.exception.PnDeliveryExceptionCodes.ERROR_CODE_DELIVERY_UNSUPPORTED_NOTIFICATION_METADATA;

@Slf4j
public abstract class NotificationSearchMultiPage extends NotificationSearch {

    public static final int FILTER_EXPRESSION_APPLIED_MULTIPLIER = 4;
    public static final int MAX_DYNAMO_SIZE = 2000;

    protected final NotificationDao notificationDao;
    protected final PnLastEvaluatedKey lastEvaluatedKey;
    protected final InputSearchNotificationDto inputSearchNotificationDto;
    protected final PnDeliveryConfigs cfg;
    protected final IndexNameAndPartitions indexNameAndPartitions;

    protected NotificationSearchMultiPage(NotificationDao notificationDao,
                                       EntityToDtoNotificationMetadataMapper entityToDto,
                                       InputSearchNotificationDto inputSearchNotificationDto,
                                       PnLastEvaluatedKey lastEvaluatedKey,
                                       PnDeliveryConfigs cfg, PnDataVaultClientImpl dataVaultClient,
                                       IndexNameAndPartitions indexNameAndPartitions) {
        super(dataVaultClient, entityToDto);
        this.notificationDao = notificationDao;
        this.inputSearchNotificationDto = inputSearchNotificationDto;
        this.lastEvaluatedKey = lastEvaluatedKey;
        this.cfg = cfg;
        this.indexNameAndPartitions = indexNameAndPartitions;
    }

    abstract List<NotificationMetadataEntity> getDataRead( int requiredSize, int dynamoDbPageSize );

    public ResultPaginationDto<NotificationSearchRow, PnLastEvaluatedKey> searchNotificationMetadata() {

        log.info( "notification paged search indexName={}", indexNameAndPartitions.getIndexName() );

        // - le API private impostano il numero di pagine richiesto. Le API esposte il valore è definito in configurazione
        Integer maxPageNumber = inputSearchNotificationDto.getMaxPageNumber() != null? inputSearchNotificationDto.getMaxPageNumber() : cfg.getMaxPageSize();

        // numero di elementi totali da cercare, di fatto la size della pagina * il numero di pagine + 1, così so per certo se ci sono altri elementi dopo o no.
        int requiredSize = inputSearchNotificationDto.getSize() * maxPageNumber + 1;
        // numero di elementi da chiedere a dynamoDb
        int dynamoDbPageSize = requiredSize;
        // se ho dei filtri ulteriori, suppongo che i dati vengano ulteriormente filtrati, quindi aumento il numero di elementi da leggere
        if (!CollectionUtils.isEmpty(inputSearchNotificationDto.getStatuses())
            || !CollectionUtils.isEmpty(inputSearchNotificationDto.getInformalStatuses())
            || !CollectionUtils.isEmpty(inputSearchNotificationDto.getGroups())
            || (inputSearchNotificationDto.isBySender() && StringUtils.hasText(inputSearchNotificationDto.getFilterId()))
            || isCommunicationTypeFilterApplied(inputSearchNotificationDto.getCommunicationType())
            || isEsitoFilterApplied(inputSearchNotificationDto))
            dynamoDbPageSize = dynamoDbPageSize * FILTER_EXPRESSION_APPLIED_MULTIPLIER;

        List<NotificationMetadataEntity> dataRead = getDataRead( requiredSize, dynamoDbPageSize );

        return prepareGlobalResult(dataRead, requiredSize);
    }

    /**
     * Il filtro per tipologia di comunicazione applica una FilterExpression a valle (per {@code LEGAL}
     * o {@code INFORMAL}) che pu&ograve; scartare righe lette da DynamoDB. In quel caso conviene
     * incrementare {@code dynamoDbPageSize}. Con {@code ALL} (o assente) non viene applicato alcun
     * filtro, quindi il moltiplicatore non &egrave; necessario.
     */
    private boolean isCommunicationTypeFilterApplied(NotificationSearchCommunicationType communicationType) {
        return communicationType != null && communicationType != NotificationSearchCommunicationType.ALL;
    }

    /**
     * I filtri esito (viewed/delivered) sono applicati come FilterExpression a valle e possono
     * scartare righe lette da DynamoDB: in tal caso conviene incrementare {@code dynamoDbPageSize}.
     * Sono indipendenti, basta che almeno uno sia valorizzato.
     */
    private boolean isEsitoFilterApplied(InputSearchNotificationDto inputSearchNotificationDto) {
        return inputSearchNotificationDto.getViewed() != null || inputSearchNotificationDto.getDelivered() != null || inputSearchNotificationDto.getPaid() != null;
    }

    /**
     * Preparo i risultati da tornare al richiedente
     * @param cumulativeQueryResult risultati delle query
     * @param requiredSize dimensione totale richiesta
     * @return risultati ricerca
     */
    private ResultPaginationDto<NotificationSearchRow, PnLastEvaluatedKey> prepareGlobalResult(List<NotificationMetadataEntity> cumulativeQueryResult, int requiredSize) {

        ResultPaginationDto<NotificationSearchRow, PnLastEvaluatedKey> globalResult = new ResultPaginationDto<>();
        globalResult.setNextPagesKey(new ArrayList<>());

        // tronco i risultati alla dimensione della pagina
        globalResult.setResultsPage(cumulativeQueryResult.stream()
                .limit(inputSearchNotificationDto.getSize())
                .map(notificationMetadata ->{
                    try {
                        return entityToDto.entity2Dto(notificationMetadata);
                    } catch (Exception exc) {
                        String excMessage = String.format("Exception in mapping result for notificationMetadata iun###recipient_id=%s", notificationMetadata.getIunRecipientId());
                        throw new PnInternalException(excMessage, ERROR_CODE_DELIVERY_UNSUPPORTED_NOTIFICATION_METADATA, exc);
                    }
                })
                .toList());

        // dato che requiredSize era maggiore di 1, devo tornare che ci sono ancora elementi se la size è >= di required
        globalResult.setMoreResult(cumulativeQueryResult.size() >= requiredSize);

        // calcolo le varie pagine, a partire dai risultati
        for(int i = 1;i<=cfg.getMaxPageSize();i++)
        {
            int index = inputSearchNotificationDto.getSize()*i;
            if (cumulativeQueryResult.size() > index)
            {
                NotificationMetadataEntity keyelement = cumulativeQueryResult.get(index-1);
                PnLastEvaluatedKey pageLastEvaluatedKey = getPnLastEvaluatedKey(keyelement);

                globalResult.getNextPagesKey().add(pageLastEvaluatedKey);
            }
            else
                break;
        }

        // faccio richiesta a data-vault per restituire i CF non opachi al FE
        deanonimizeResults(globalResult);

        return globalResult;
    }

    @NotNull
    protected PnLastEvaluatedKey getPnLastEvaluatedKey(NotificationMetadataEntity keyelement) {
        PnLastEvaluatedKey pageLastEvaluatedKey = new PnLastEvaluatedKey();

        if (indexNameAndPartitions.getIndexName().equals(IndexNameAndPartitions.SearchIndexEnum.INDEX_BY_SENDER))
        {
            pageLastEvaluatedKey.setExternalLastEvaluatedKey(keyelement.getSenderIdCreationMonth());
            pageLastEvaluatedKey.setInternalLastEvaluatedKey(Map.of(
                    NotificationMetadataEntity.FIELD_SENDER_ID_CREATION_MONTH, AttributeValue.builder().s(keyelement.getSenderIdCreationMonth()).build(),
                    NotificationMetadataEntity.FIELD_SENT_AT, AttributeValue.builder().s(keyelement.getSentAt().toString()).build(),
                    NotificationMetadataEntity.FIELD_IUN_RECIPIENT_ID, AttributeValue.builder().s(keyelement.getIunRecipientId()).build()));
        }
        else if (indexNameAndPartitions.getIndexName().equals(IndexNameAndPartitions.SearchIndexEnum.INDEX_BY_RECEIVER))
        {
            pageLastEvaluatedKey.setExternalLastEvaluatedKey(keyelement.getRecipientIdCreationMonth());
            pageLastEvaluatedKey.setInternalLastEvaluatedKey(Map.of(
                    NotificationMetadataEntity.FIELD_RECIPIENT_ID_CREATION_MONTH, AttributeValue.builder().s(keyelement.getRecipientIdCreationMonth()).build(),
                    NotificationMetadataEntity.FIELD_SENT_AT, AttributeValue.builder().s(keyelement.getSentAt().toString()).build(),
                    NotificationMetadataEntity.FIELD_IUN_RECIPIENT_ID, AttributeValue.builder().s(keyelement.getIunRecipientId()).build()));
        }  else if (indexNameAndPartitions.getIndexName().equals(IndexNameAndPartitions.SearchIndexEnum.INDEX_WITH_BOTH_IDS))
        {
            pageLastEvaluatedKey.setExternalLastEvaluatedKey(keyelement.getSenderIdRecipientId());
            pageLastEvaluatedKey.setInternalLastEvaluatedKey(Map.of(
                    NotificationMetadataEntity.FIELD_SENDER_ID_RECIPIENT_ID, AttributeValue.builder().s(keyelement.getSenderIdRecipientId()).build(),
                    NotificationMetadataEntity.FIELD_SENT_AT, AttributeValue.builder().s(keyelement.getSentAt().toString()).build(),
                    NotificationMetadataEntity.FIELD_IUN_RECIPIENT_ID, AttributeValue.builder().s(keyelement.getIunRecipientId()).build()));
        }
        else if (indexNameAndPartitions.getIndexName().equals(IndexNameAndPartitions.SearchIndexEnum.INDEX_BY_CAMPAIGN))
        {
            pageLastEvaluatedKey.setExternalLastEvaluatedKey(keyelement.getCampaignIdCreationMonth());
            pageLastEvaluatedKey.setInternalLastEvaluatedKey(Map.of(
                    NotificationMetadataEntity.FIELD_CAMPAIGN_ID_CREATION_MONTH, AttributeValue.builder().s(keyelement.getCampaignIdCreationMonth()).build(),
                    NotificationMetadataEntity.FIELD_SENT_AT, AttributeValue.builder().s(keyelement.getSentAt().toString()).build(),
                    NotificationMetadataEntity.FIELD_IUN_RECIPIENT_ID, AttributeValue.builder().s(keyelement.getIunRecipientId()).build()));
        }
        else if (indexNameAndPartitions.getIndexName().equals(IndexNameAndPartitions.SearchIndexEnum.INDEX_BY_CAMPAIGN_RECIPIENT))
        {
            pageLastEvaluatedKey.setExternalLastEvaluatedKey(keyelement.getCampaignIdRecipientId());
            pageLastEvaluatedKey.setInternalLastEvaluatedKey(Map.of(
                    NotificationMetadataEntity.FIELD_CAMPAIGN_ID_RECIPIENT_ID, AttributeValue.builder().s(keyelement.getCampaignIdRecipientId()).build(),
                    NotificationMetadataEntity.FIELD_SENT_AT, AttributeValue.builder().s(keyelement.getSentAt().toString()).build(),
                    NotificationMetadataEntity.FIELD_IUN_RECIPIENT_ID, AttributeValue.builder().s(keyelement.getIunRecipientId()).build()));
        }
        return pageLastEvaluatedKey;
    }

    /**
     * Recupero tutti i dati da una partizione (ricorsivamente)
     * @param currentRequest indice inizio scansione partizione
     * @param partition partizione di ricerca
     * @param cumulativeQueryResult risultati cumulativi da aggiornare
     * @param lastEvaluatedKey ultimo elemento letto nella partizione
     * @param requiredSize dimensione totale richiesta
     * @param dynamoDbPageSize dimensione della pagina da leggere in dynamo
     * @return numero di query eseguite
     */
    protected int readDataFromPartition(int currentRequest, String partition, List<NotificationMetadataEntity> cumulativeQueryResult,
                                      PnLastEvaluatedKey lastEvaluatedKey,
                                      Integer requiredSize, int dynamoDbPageSize, Long searchStartTimeNanos) {


        //fix for search timeout
        if (searchStartTimeNanos != null && isSearchTimeExpired(cfg.getSearchTimeoutSeconds(),searchStartTimeNanos,indexNameAndPartitions.getIndexName())) {
            return currentRequest;
        }

        log.trace( "START compute partition read trunk indexName={}  partition={} currentRequest={} dynamoDbPageSize={}",  indexNameAndPartitions.getIndexName(), partition, currentRequest++, dynamoDbPageSize );

        PageSearchTrunk<NotificationMetadataEntity> oneQueryResult;
        oneQueryResult = notificationDao.searchForOneMonth(
                inputSearchNotificationDto,
                indexNameAndPartitions.getIndexName().getValue(),
                partition,
                dynamoDbPageSize,
                lastEvaluatedKey);
        log.trace( "END search for one month indexName={} partitionValue={} dynamoDbPageSize={} rowsRead={}", indexNameAndPartitions.getIndexName(), partition, dynamoDbPageSize, (oneQueryResult.getResults()==null?0:oneQueryResult.getResults().size()) );

        // inserisco i risultati della query ad una singola partizione nei risultati cumulativi di ricerca
        // viene eseguito il "distinct" per IUN
        if (!CollectionUtils.isEmpty(oneQueryResult.getResults()))
            cumulativeQueryResult.addAll(oneQueryResult.getResults());

        if (requiredSize != null && cumulativeQueryResult.size() >= requiredSize)
        {
            log.trace("ending search, requiredSize reached  partition={} currentRequest={}", partition, currentRequest);
            return currentRequest;
        }

        if (oneQueryResult.getLastEvaluatedKey() != null)
        {
            log.trace("thare are more data to read for partition={} currentRequest={} currentReadSize={}", partition, currentRequest, cumulativeQueryResult.size());
            PnLastEvaluatedKey nextEvaluationKeyForSearch = new PnLastEvaluatedKey();
            nextEvaluationKeyForSearch.setExternalLastEvaluatedKey(partition);
            nextEvaluationKeyForSearch.setInternalLastEvaluatedKey(oneQueryResult.getLastEvaluatedKey());

            // mi adatto in base a quanti dati ho letto, se non leggo niente, di fatto raddoppio la size fino al MAX configurato
            // se ho letto "abbastanza", di fatto leggo al più altrettanto

            float multiplier = 2;
            if ( requiredSize != null )
                multiplier = 2 - Math.min(((float)oneQueryResult.getResults().size() / (float)requiredSize), 1);
            dynamoDbPageSize = Math.round(dynamoDbPageSize * multiplier);
            dynamoDbPageSize = Math.min(dynamoDbPageSize, MAX_DYNAMO_SIZE);

            return readDataFromPartition(currentRequest, partition, cumulativeQueryResult, nextEvaluationKeyForSearch, requiredSize, dynamoDbPageSize, searchStartTimeNanos);
        }
        else
        {
            log.trace("no more data to read for partition={} currentRequest={} currentReadSize={}", partition, currentRequest, cumulativeQueryResult.size());
            return currentRequest;
        }
    }

}
