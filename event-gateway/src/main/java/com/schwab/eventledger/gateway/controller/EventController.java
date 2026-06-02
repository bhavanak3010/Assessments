package com.schwab.eventledger.gateway.controller;

import com.schwab.eventledger.gateway.dto.EventRequest;
import com.schwab.eventledger.gateway.dto.EventResponse;
import com.schwab.eventledger.gateway.dto.EventSubmissionResult;
import com.schwab.eventledger.gateway.service.EventService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping("/events")
    public ResponseEntity<EventResponse> submitEvent(@Valid @RequestBody EventRequest request) {
        EventSubmissionResult result = eventService.submitEvent(request);
        return ResponseEntity.status(result.duplicate() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(result.response());
    }

    @GetMapping("/events/{eventId}")
    public EventResponse getEvent(@PathVariable("eventId") String eventId) {
        return eventService.getEvent(eventId);
    }

    @GetMapping("/events")
    public List<EventResponse> listEvents(@RequestParam(name = "account", required = false) String accountId) {
        return eventService.listEvents(accountId);
    }
}
