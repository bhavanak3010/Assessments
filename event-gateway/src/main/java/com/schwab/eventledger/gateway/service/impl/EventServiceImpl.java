package com.schwab.eventledger.gateway.service.impl;

import com.schwab.eventledger.gateway.dto.AccountTransactionRequest;
import com.schwab.eventledger.gateway.dto.EventRequest;
import com.schwab.eventledger.gateway.dto.EventResponse;
import com.schwab.eventledger.gateway.dto.EventSubmissionResult;
import com.schwab.eventledger.gateway.exception.EventNotFoundException;
import com.schwab.eventledger.gateway.model.EventRecord;
import com.schwab.eventledger.gateway.repository.EventRecordRepository;
import com.schwab.eventledger.gateway.service.AccountClient;
import com.schwab.eventledger.gateway.service.EventService;
import com.schwab.eventledger.gateway.util.MetadataJsonMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class EventServiceImpl implements EventService {

    private static final Logger log = LoggerFactory.getLogger(EventServiceImpl.class);

    private final EventRecordRepository eventRecordRepository;
    private final AccountClient accountClient;
    private final MetadataJsonMapper metadataJsonMapper;
    private final Counter acceptedCounter;
    private final Counter duplicateCounter;

    public EventServiceImpl(EventRecordRepository eventRecordRepository,
                            AccountClient accountClient,
                            MetadataJsonMapper metadataJsonMapper,
                            MeterRegistry meterRegistry) {
        this.eventRecordRepository = eventRecordRepository;
        this.accountClient = accountClient;
        this.metadataJsonMapper = metadataJsonMapper;
        this.acceptedCounter = Counter.builder("gateway.events.accepted")
                .description("New event submissions accepted by the gateway")
                .register(meterRegistry);
        this.duplicateCounter = Counter.builder("gateway.events.duplicates")
                .description("Duplicate event submissions returned without reapplying")
                .register(meterRegistry);
    }

    @Override
    @Transactional
    public EventSubmissionResult submitEvent(EventRequest request) {
        return eventRecordRepository.findById(request.eventId())
                .map(existing -> {
                    duplicateCounter.increment();
                    return new EventSubmissionResult(toResponse(existing, true), true);
                })
                .orElseGet(() -> applyAndPersist(request));
    }

    private EventSubmissionResult applyAndPersist(EventRequest request) {
        accountClient.applyTransaction(
                request.accountId(),
                new AccountTransactionRequest(
                        request.eventId(),
                        request.type(),
                        request.amount(),
                        request.currency(),
                        request.eventTimestamp()
                )
        );

        EventRecord saved = eventRecordRepository.save(new EventRecord(
                request.eventId(),
                request.accountId(),
                request.type(),
                request.amount(),
                request.currency(),
                request.eventTimestamp(),
                metadataJsonMapper.toJson(request.metadata())
        ));
        acceptedCounter.increment();
        log.info("Accepted event eventId={} accountId={} type={} amount={}",
                request.eventId(), request.accountId(), request.type(), request.amount());
        return new EventSubmissionResult(toResponse(saved, false), false);
    }

    @Override
    @Transactional(readOnly = true)
    public EventResponse getEvent(String eventId) {
        return eventRecordRepository.findById(eventId)
                .map(record -> toResponse(record, false))
                .orElseThrow(() -> new EventNotFoundException(eventId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventResponse> listEvents(String accountId) {
        List<EventRecord> records = accountId == null || accountId.isBlank()
                ? eventRecordRepository.findAllByOrderByEventTimestampAsc()
                : eventRecordRepository.findByAccountIdOrderByEventTimestampAsc(accountId);
        return records.stream()
                .map(record -> toResponse(record, false))
                .toList();
    }

    private EventResponse toResponse(EventRecord record, boolean duplicate) {
        return new EventResponse(
                record.getEventId(),
                record.getAccountId(),
                record.getType(),
                record.getAmount(),
                record.getCurrency(),
                record.getEventTimestamp(),
                metadataJsonMapper.fromJson(record.getMetadataJson()),
                record.getStatus(),
                record.getCreatedAt(),
                duplicate
        );
    }
}
