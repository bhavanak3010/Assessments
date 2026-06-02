package com.schwab.eventledger.gateway.service;

import com.schwab.eventledger.gateway.dto.EventRequest;
import com.schwab.eventledger.gateway.dto.EventResponse;
import com.schwab.eventledger.gateway.dto.EventSubmissionResult;

import java.util.List;

public interface EventService {

    EventSubmissionResult submitEvent(EventRequest request);

    EventResponse getEvent(String eventId);

    List<EventResponse> listEvents(String accountId);
}
