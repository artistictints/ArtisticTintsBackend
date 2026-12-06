package com.example.ecommerce.controller;

import com.example.ecommerce.dto.ApiErrorResponse;
import com.example.ecommerce.dto.FeedbackRequest;
import com.example.ecommerce.dto.FeedbackResponse;
import com.example.ecommerce.service.FeedbackException;
import com.example.ecommerce.service.FeedbackService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {
    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FeedbackResponse create(@RequestBody FeedbackRequest request) {
        return feedbackService.create(request);
    }

    @ExceptionHandler(FeedbackException.class)
    public ResponseEntity<ApiErrorResponse> handleFeedbackError(FeedbackException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(new ApiErrorResponse(exception.getMessage()));
    }
}
