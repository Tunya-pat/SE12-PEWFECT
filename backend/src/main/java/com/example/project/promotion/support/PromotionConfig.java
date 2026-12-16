package com.example.project.promotion.support;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(PromotionReviewProperties.class)
class PromotionConfig {}
