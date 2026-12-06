package com.example.ecommerce.service;

import com.example.ecommerce.entity.Category;
import com.example.ecommerce.repository.CategoryRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class CategoryReportNameBackfillRunner implements ApplicationRunner {
    private final CategoryRepository categoryRepository;

    public CategoryReportNameBackfillRunner(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (Category category : categoryRepository.findAll()) {
            if (category.getReportName() == null || category.getReportName().isBlank()) {
                category.setReportName(category.getName());
            }
        }
    }
}
