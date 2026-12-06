package com.example.ecommerce.service;

import com.example.ecommerce.dto.FeedbackRequest;
import com.example.ecommerce.dto.FeedbackResponse;
import com.example.ecommerce.entity.Feedback;
import com.example.ecommerce.repository.FeedbackRepository;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FeedbackService {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final FeedbackRepository feedbackRepository;

    public FeedbackService(FeedbackRepository feedbackRepository) {
        this.feedbackRepository = feedbackRepository;
    }

    @Transactional(readOnly = true)
    public List<FeedbackResponse> list() {
        return feedbackRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .map(FeedbackResponse::from)
                .toList();
    }

    @Transactional
    public FeedbackResponse create(FeedbackRequest request) {
        ValidatedFeedback values = validate(request);
        Feedback saved = feedbackRepository.save(new Feedback(values.name(), values.email(), values.message()));
        return FeedbackResponse.from(saved);
    }

    private ValidatedFeedback validate(FeedbackRequest request) {
        if (request == null) {
            throw new FeedbackException(HttpStatus.BAD_REQUEST, "Feedback details are required.");
        }
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty() || name.length() > 100) {
            throw new FeedbackException(HttpStatus.BAD_REQUEST, "Enter your name (100 characters or fewer).");
        }
        String email = request.email() == null ? "" : request.email().trim();
        if (email.isEmpty() || email.length() > 160 || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new FeedbackException(HttpStatus.BAD_REQUEST, "Enter a valid email address.");
        }
        String message = request.message() == null ? "" : request.message().trim();
        if (message.isEmpty() || message.length() > 2000) {
            throw new FeedbackException(HttpStatus.BAD_REQUEST, "Enter your feedback (2000 characters or fewer).");
        }
        return new ValidatedFeedback(name, email, message);
    }

    private record ValidatedFeedback(String name, String email, String message) {
    }
}
