package com.schwab.eventledger.gateway.repository;

import com.schwab.eventledger.gateway.model.EventRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventRecordRepository extends JpaRepository<EventRecord, String> {

    List<EventRecord> findByAccountIdOrderByEventTimestampAsc(String accountId);

    List<EventRecord> findAllByOrderByEventTimestampAsc();
}
